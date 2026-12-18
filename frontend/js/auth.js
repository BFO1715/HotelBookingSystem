// Public Cognito app client. No client secret or AWS account credentials.
const endpoint = 'https://cognito-idp.eu-north-1.amazonaws.com/';
const clientId = 'a7qn2spq6h6eh0r9ack05m5rt';

async function request(operation, payload, signal) {
  const response = await fetch(endpoint, {
    method: 'POST', credentials: 'omit', redirect: 'error', cache: 'no-store',
    referrerPolicy: 'no-referrer',
    signal: AbortSignal.any([signal, AbortSignal.timeout(20000)]),
    headers: {
      'Content-Type': 'application/x-amz-json-1.1',
      'X-Amz-Target': 'AWSCognitoIdentityProviderService.' + operation
    },
    body: JSON.stringify({ClientId: clientId, ...payload})
  });
  const data = await response.json();
  if (!response.ok) {
    const error = new Error('Account request failed');
    error.code = String(data.__type || data.code || '').split('#').pop().split(':')[0];
    throw error;
  }
  return data;
}

export const register = (email, password, signal) => request('SignUp', {
  Username: email, Password: password, UserAttributes: [{Name: 'email', Value: email}]
}, signal);
export const verify = (email, code, signal) => request('ConfirmSignUp',
  {Username: email, ConfirmationCode: code}, signal);
export const resend = (email, signal) => request('ResendConfirmationCode', {Username: email}, signal);
export const forgot = (email, signal) => request('ForgotPassword', {Username: email}, signal);
export const reset = (email, code, password, signal) => request('ConfirmForgotPassword',
  {Username: email, ConfirmationCode: code, Password: password}, signal);

export async function signIn(email, password, signal) {
  const data = await request('InitiateAuth', {
    AuthFlow: 'USER_PASSWORD_AUTH',
    AuthParameters: {USERNAME: email, PASSWORD: password}
  }, signal);
  const result = data.AuthenticationResult;
  if (!result?.AccessToken || !(result.ExpiresIn > 0) || data.ChallengeName) {
    const error = new Error('Further authentication required');
    error.code = 'Challenge';
    throw error;
  }
  // Keep only the access token in the active page. Discard the ID and refresh tokens.
  return {email, token: result.AccessToken, until: Date.now() + result.ExpiresIn * 1000};
}
