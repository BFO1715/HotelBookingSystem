import { reserveRoom } from './booking.js';
import * as cognito from './auth.js';
import { historyFor } from './api.js';

const get = id => document.getElementById(id);
const formats = {
  date: new Intl.DateTimeFormat('en-GB', {dateStyle: 'long', timeZone: 'UTC'}),
  booked: new Intl.DateTimeFormat('en-GB', {dateStyle: 'medium', timeZone: 'Europe/London'}),
  price: new Intl.NumberFormat('en-GB', {style: 'currency', currency: 'GBP'})
};

// Use the saved reservation, even if a new quote would be different.
export function bookingItem(booking) {
  const {bookingId, bookingDate, location, basePrice, finalPrice, forecastTemperature, createdAt} = booking;
  const item = document.createElement('li');
  if (!Number.isSafeInteger(bookingId) || bookingId < 1 ||
      !/^\d{4}-\d{2}-\d{2}$/.test(bookingDate) ||
      !Number.isFinite(Date.parse(bookingDate)) ||
      new Date(bookingDate).toISOString().slice(0, 10) !== bookingDate ||
      !Number.isFinite(finalPrice) || finalPrice <= 0) {
    item.textContent = 'A booking could not be displayed. Please check again later.';
    return item;
  }
  const title = document.createElement('strong');
  title.textContent = location + ' · ' + formats.date.format(new Date(bookingDate));
  item.append(title, 'Booking #' + bookingId + ' · Full day · ' + formats.price.format(finalPrice));
  if (!Number.isFinite(basePrice) || basePrice < 0.01 || basePrice > finalPrice) return item;

  const details = document.createElement('details');
  const summary = document.createElement('summary');
  summary.textContent = 'Price breakdown';
  summary.setAttribute('aria-label', 'Price breakdown for booking #' + bookingId);
  const breakdown = document.createElement('dl');
  function row(label, value) {
    const pair = document.createElement('div');
    const term = document.createElement('dt');
    const amount = document.createElement('dd');
    term.textContent = label;
    amount.textContent = value;
    pair.append(term, amount);
    breakdown.append(pair);
  }
  if (typeof createdAt === 'string' && Number.isFinite(Date.parse(createdAt))) {
    row('Booked on', formats.booked.format(new Date(createdAt)));
  }
  if (Number.isFinite(forecastTemperature)) row('Forecast at booking', forecastTemperature + '°C');
  const basePence = Math.round(basePrice * 100);
  const extraPence = Math.round(finalPrice * 100) - basePence;
  const rate = Math.round(100 * extraPence / basePence);
  const percentage = Math.round(basePence * rate / 100) === extraPence ? ' (' + rate + '%)' : '';
  row('Full-day room hire', formats.price.format(basePrice));
  row('Temperature surcharge' + percentage, formats.price.format(extraPence / 100));
  row('Total for the day', formats.price.format(finalPrice));
  details.append(summary, breakdown);
  item.append(details);
  return item;
}

const messages = {
  NotAuthorizedException: 'Check your email address and password and try again.',
  UserNotFoundException: 'Check your email address and password and try again.',
  UsernameExistsException: 'Try signing in or use Forgot password to recover your account.',
  InvalidPasswordException: 'Choose a stronger password that meets the requirements.',
  CodeMismatchException: 'That code does not match. Check your latest email.',
  ExpiredCodeException: 'That code has expired. Request a new code.',
  LimitExceededException: 'Please wait before trying again.',
  TooManyRequestsException: 'Please wait before trying again.',
  InvalidParameterException: 'Check the details you entered and try again.',
  Challenge: 'This sign-in requires an additional verification step that this preview cannot complete.'
};

export function setupAccount({ currentQuote, retireQuote }) {
  const dialog = get('account');
  const form = get('credentials');
  const email = get('email');
  const password = get('password');
  const code = get('code');
  const feedback = get('account-feedback');
  const list = get('reservations');
  let session, expiryTimer, pending, mode, intent, reviewed;
  let submitting = false;

  function report(text = '', error = false) {
    feedback.classList.toggle('error', error);
    feedback.textContent = text;
  }
  function busy(value) {
    for (const id of ['authenticate','register','login','forgot','resend']) get(id).disabled = value;
    for (const field of [email, password, code]) field.readOnly = value;
    form.setAttribute('aria-busy', String(value));
  }
  function cancel() {
    pending?.abort();
    pending = undefined;
    busy(false);
    password.value = code.value = '';
  }
  function close() {
    if (submitting) return;
    reviewed = undefined;
    get('reference').textContent = '';
    cancel();
    email.value = '';
    list.replaceChildren();
    get('account-note').textContent = '';
    get('selected-quote').textContent = '';
    report();
    dialog.close();
  }
  dialog.addEventListener('cancel', event => { event.preventDefault(); close(); });
  for (const button of dialog.querySelectorAll('form[method="dialog"]:not(#credentials) button')) {
    button.addEventListener('click', event => { event.preventDefault(); close(); });
  }
  function syncSession() {
    get('session-label').textContent = session ? 'Sign out' : 'Sign in';
    get('book-label').textContent = session ? 'Review booking' : 'Sign in to book';
  }
  function signOut(expired = false) {
    if (submitting) return;
    clearTimeout(expiryTimer);
    session = undefined;
    close();
    syncSession();
    get('account-status').textContent = expired
      ? 'Your session has expired. Please sign in again.' : 'You have signed out of this tab.';
  }
  function checkExpiry() {
    if (!session || Date.now() < session.until) return;
    if (submitting) {
      clearTimeout(expiryTimer);
      expiryTimer = setTimeout(checkExpiry, 1000);
    } else signOut(true);
  }
  window.addEventListener('focus', checkExpiry);
  window.addEventListener('pagehide', () => {
    if (submitting) {
      retireQuote(reviewed, 'unknown');
      lockReservation(false);
    }
    if (session || dialog.open) signOut();
  });

  function screen(next, text = '') {
    if (next === 'review' && (!reviewed || reviewed !== currentQuote())) next = 'refresh';
    mode = next;
    const signed = !['login','register','verify','forgot','reset'].includes(next);
    const needsCode = next === 'verify' || next === 'reset';
    const needsPassword = ['login','register','reset'].includes(next);
    const newPassword = next === 'register' || next === 'reset';
    const titles = {
      login: intent === 'book' ? 'Sign in to book' : 'Sign in',
      register: 'Create an account', verify: 'Verify your email',
      forgot: 'Forgot your password?', reset: 'Reset password',
      review: 'Review your booking', history: 'My bookings',
      confirmed: 'Booking confirmed', unavailable: 'Room already booked',
      refresh: 'Check the latest quote', invalid: 'Please check your dates',
      forbidden: 'Booking declined', unknown: 'Check your bookings'
    };
    const notes = {
      login: intent === 'history' ? 'Sign in to see your reservations.' : 'Use your ConFab email and password.',
      register: 'We’ll send a verification code to your email address.',
      verify: 'Enter your email code or request a new one below.',
      forgot: 'Enter your account email to request a reset code.',
      reset: 'Enter the code from your email and choose a new password.',
      review: 'Full day · Up to ' + reviewed?.capacity + ' delegates · Forecast ' +
        reviewed?.forecastTemperature + '°C. Confirm to reserve this room for ' + session?.email + '.',
      confirmed: 'Your full-day reservation has been saved to My bookings.',
      unavailable: 'This room is already reserved for that date. Check My bookings or choose another day.',
      refresh: 'The price or availability may have changed. Check availability again and review the new quote.',
      invalid: 'The booking service rejected the request. Check availability again before booking.',
      forbidden: 'This account cannot complete the booking. Please sign out and check your account.',
      unknown: 'We could not verify the result. The reservation may have been saved. Check My bookings before trying again.',
      history: session?.email
    };
    get('account-title').textContent = titles[next];
    get('account-note').textContent = notes[next];
    const summary = get('selected-quote');
    summary.hidden = intent !== 'book' || !reviewed;
    summary.textContent = summary.hidden ? '' : reviewed.location + ' · ' +
      formats.date.format(new Date(reviewed.bookingDate)) + (signed ? '' : ' · ' + formats.price.format(reviewed.finalPrice));
    bookingControls(next);
    list.replaceChildren();
    list.hidden = next !== 'history';
    form.hidden = signed;
    get('return').hidden = !signed;
    get('return-label').textContent = next === 'review' ? 'Back to search' : 'Close';
    password.value = code.value = '';
    get('password-row').hidden = password.disabled = !needsPassword;
    get('code-row').hidden = code.disabled = !needsCode;
    get('password-label').textContent = next === 'reset' ? 'New password' : 'Password';
    get('hint').hidden = !newPassword;
    password.autocomplete = newPassword ? 'new-password' : 'current-password';
    password.minLength = newPassword ? 8 : 1;
    get('register').hidden = get('forgot').hidden = next !== 'login';
    get('login').hidden = signed || next === 'login';
    get('resend').hidden = !needsCode;
    get('authenticate').textContent = ({
      login: 'Sign in', register: 'Create account', verify: 'Verify email',
      forgot: 'Send reset code', reset: 'Save new password'
    })[next] || '';
    report(text);
    if (!dialog.open) dialog.showModal();
    if (signed) {
      get('account-title').setAttribute('tabindex', '-1');
      get('account-title').focus();
      dialog.scrollTop = 0;
    }
    else (needsCode ? code : email.value && needsPassword ? password : email).focus();
  }

  async function history() {
    screen('history', 'Loading bookings…');
    const request = pending = new AbortController();
    try {
      const bookings = await historyFor(session.token, request.signal);
      if (pending !== request) return;
      report(bookings.length ? '' : 'You have no bookings yet.');
      for (const booking of bookings) list.append(bookingItem(booking));
    } catch (error) {
      if (pending !== request) return;
      if (error.code === 'SessionExpired') signOut(true);
      else report('Your bookings could not be loaded. Close and try again.', true);
    } finally {
      if (pending === request) pending = undefined;
    }
  }

  function openAccount(action) {
    checkExpiry();
    if (submitting) return;
    reviewed = action === 'book' ? currentQuote() : undefined;
    if (action === 'book' && (!reviewed || get('cost').hidden)) return;
    intent = action;
    if (!session) screen('login');
    else if (action === 'history') return history();
    else if (action === 'book') screen('review');
    else signOut();
  }
  get('session').addEventListener('click', () => openAccount('session'));
  get('book').addEventListener('click', () => openAccount('book'));
  get('history').addEventListener('click', () => openAccount('history'));
  for (const view of ['register','forgot','login']) {
    get(view).addEventListener('click', () => screen(view));
  }

  // Only the explicit confirmation button can reach reserveRoom.
  function bookingControls(next) {
    const reviewing = next === 'review';
    const confirmed = next === 'confirmed';
    const seeHistory = confirmed || next === 'unknown' || next === 'unavailable';
    get('reservation').hidden = !reviewing && !confirmed;
    get('receipt').hidden = !confirmed;
    get('confirm-booking').hidden = !reviewing;
    get('view-bookings').hidden = !seeHistory;
    get('return-label').classList.toggle('secondary', reviewing || seeHistory);
    if (reviewing || confirmed) {
      get('review-base').textContent = formats.price.format(reviewed.basePrice);
      get('review-rate').textContent = 'Temperature surcharge (' + reviewed.surchargePercentage + '%)';
      get('review-extra').textContent = formats.price.format(reviewed.finalPrice - reviewed.basePrice);
      get('review-total').textContent = formats.price.format(reviewed.finalPrice);
    }
  }

  function lockReservation(value) {
    submitting = value;
    dialog.setAttribute('aria-busy', String(value));
    get('dismiss-account').disabled = get('return-label').disabled = value;
    get('confirm-booking').disabled = value;
    get('confirm-booking').textContent = value ? 'Confirming…' : 'Confirm booking';
  }

  async function confirmBooking() {
    if (submitting || mode !== 'review' || !dialog.open || !reviewed) return;
    if (!session || Date.now() >= session.until) return signOut(true);
    if (reviewed !== currentQuote()) return screen('refresh');
    const quote = reviewed;
    const customer = session;
    lockReservation(true);
    let outcome;
    try {
      outcome = await reserveRoom(customer.token, quote);
    } finally {
      lockReservation(false);
    }
    retireQuote(quote, outcome.state);
    if (session !== customer || !dialog.open) return;
    if (outcome.state === 'expired') return signOut(true);
    if (outcome.state === 'confirmed') {
      get('reference').textContent = 'Booking #' + outcome.bookingId;
    }
    screen(outcome.state);
  }
  get('confirm-booking').addEventListener('click', confirmBooking);
  get('view-bookings').addEventListener('click', () => openAccount('history'));

  async function perform(resending) {
    if (pending || form.hidden || !email.reportValidity()) return;
    const address = email.value.trim();
    const secret = password.value;
    const digits = code.value.trim();
    if (!resending && ['register','reset'].includes(mode) &&
        (!/[A-Z]/.test(secret) || !/[a-z]/.test(secret) || !/[0-9]/.test(secret))) {
      report('Include an uppercase letter, a lowercase letter and a number.', true);
      password.focus();
      return;
    }
    const controller = pending = new AbortController();
    const signal = controller.signal;
    busy(true);
    report('Please wait…');
    try {
      if (resending) {
        if (mode === 'verify') await cognito.resend(address, signal);
        else await cognito.forgot(address, signal);
        if (!signal.aborted) screen(mode, 'Check your email for the latest code.');
      } else if (mode === 'register') {
        const response = await cognito.register(address, secret, signal);
        if (!signal.aborted) screen(response.UserConfirmed ? 'login' : 'verify',
          response.UserConfirmed ? 'Account created. Please sign in.' : 'Check your email for a verification code.');
      } else if (mode === 'verify') {
        await cognito.verify(address, digits, signal);
        if (!signal.aborted) screen('login', 'Email verified. You can now sign in.');
      } else if (mode === 'forgot') {
        await cognito.forgot(address, signal);
        if (!signal.aborted) screen('reset', 'If the account is eligible, you’ll receive an email.');
      } else if (mode === 'reset') {
        await cognito.reset(address, digits, secret, signal);
        if (!signal.aborted) screen('login', 'Password updated. Please sign in.');
      } else if (mode === 'login') {
        const user = await cognito.signIn(address, secret, signal);
        if (signal.aborted) return;
        session = user;
        expiryTimer = setTimeout(checkExpiry, Math.max(0, user.until - Date.now()) + 100);
        syncSession();
        get('account-status').textContent = 'You’re signed in.';
        password.value = code.value = email.value = '';
        busy(false);
        pending = undefined;
        if (intent === 'history') return history();
        if (intent === 'book') screen('review');
        else close();
      }
    } catch (error) {
      if (signal.aborted) return;
      if (error.code === 'UserNotConfirmedException') screen('verify');
      else if (error.code === 'PasswordResetRequiredException') screen('forgot');
      else report(messages[error.code] || 'Unable to complete the request. Please try again.', true);
    } finally {
      if (pending === controller) {
        busy(false);
        pending = undefined;
      }
    }
  }
  get('resend').addEventListener('click', () => perform(true));
  form.addEventListener('submit', event => { event.preventDefault(); return perform(false); });
  syncSession();
}
