// Run with node --test frontend/tests/account.test.mjs on Node 22.7+.
// Only simulated responses are used. No accounts are created and no email is sent.
import {test, afterEach} from 'node:test';
import assert from 'node:assert/strict';
import {register, verify, resend, signIn, forgot, reset} from '../js/auth.js';
import {historyFor} from '../js/api.js';

const originalFetch = globalThis.fetch;
afterEach(() => {globalThis.fetch = originalFetch;});
const signal = new AbortController().signal;
const email = 'customer@example.invalid';
const sample = 'Simulated' + 123;
const code = '012345';
function simulate(answer, status = 200) {
  const calls = [];
  globalThis.fetch = async (url, options) => {
    assert.equal(url,'https://cognito-idp.eu-north-1.amazonaws.com/');
    assert.equal(options.method,'POST');
    assert.equal(options.redirect,'error');
    const body = JSON.parse(options.body);
    assert.ok(body.ClientId);
    assert.ok(!body.SecretHash);
    const operation = options.headers['X-Amz-Target'].split('.')[1];
    calls.push({operation, body});
    return Response.json(answer,{status});
  };
  return calls;
}
test('Registration and email confirmation preserve the address and leading zeroes',async () => {
  const calls = simulate({});
  await register(email,sample,signal);
  await resend(email,signal);
  await verify(email,code,signal);
  assert.deepEqual(calls.map(c=>c.operation),['SignUp','ResendConfirmationCode','ConfirmSignUp']);
  assert.ok(calls.every(c=>c.body.Username===email));
  assert.equal(calls[2].body.ConfirmationCode,code);
});
test('Login retains only the access token, address and session expiry',async () => {
  const calls = simulate({AuthenticationResult:{AccessToken:'access',IdToken:'id',RefreshToken:'refresh',ExpiresIn:3600}});
  const session = await signIn(email,sample,signal);
  assert.equal(calls[0].body.AuthFlow,'USER_PASSWORD_AUTH');
  assert.deepEqual(Object.keys(session).sort(),['email','token','until']);
  assert.equal(session.token,'access');
  assert.ok(session.until > Date.now());
});
test('Invalid credentials do not create a session',async () => {
  simulate({__type:'NotAuthorizedException'},400);
  await assert.rejects(signIn(email,sample,signal),{code:'NotAuthorizedException'});
});
test('An outstanding challenge cannot be treated as a successful login',async () => {
  simulate({ChallengeName:'SMS_MFA'});
  await assert.rejects(signIn(email,sample,signal),{code:'Challenge'});
});
test('Password recovery uses the reset code',async () => {
  const calls = simulate({});
  await forgot(email,signal);
  await reset(email,code,sample,signal);
  assert.deepEqual(calls.map(c=>c.operation),['ForgotPassword','ConfirmForgotPassword']);
  assert.equal(calls[1].body.ConfirmationCode,code);
});
test('The access token goes only to booking history and the room name is resolved',async () => {
  globalThis.fetch = async (path,options) => {
    if (path==='/api/bookings') {
      assert.equal(options.headers.Authorization,'Bearer access');
      return Response.json([{bookingId:1,roomId:4}]);
    }
    assert.equal(path,'/api/rooms');
    assert.equal(options.headers.Authorization,undefined);
    return Response.json([{roomId:4,location:{name:'Dundee'}}]);
  };
  assert.deepEqual(await historyFor('access',signal),[{bookingId:1,roomId:4,location:'Dundee'}]);
});
test('Empty history does not request room information',async () => {
  globalThis.fetch = async path => {
    assert.equal(path,'/api/bookings');
    return Response.json([]);
  };
  assert.deepEqual(await historyFor('access',signal),[]);
});
test('A rejected token expires the session',async () => {
  globalThis.fetch = async () => Response.json({}, {status:401});
  await assert.rejects(historyFor('expired',signal),{code:'SessionExpired'});
});
