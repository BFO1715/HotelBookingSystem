// Simulated booking history only. No live bookings, accounts or quotes.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bookingItem } from '../js/account.js';
import { historyFor } from '../js/api.js';

// Minimal element model for testing the same markup the account dialog creates.
class Element {
  constructor(tag) { this.tag = tag; }
  children = [];
  append(...children) { this.children.push(...children); }
  setAttribute(name, value) { this[name] = value; }
}
globalThis.document = {createElement: tag => new Element(tag)};
const sample = {
  bookingId: 2, location: 'Dundee', roomId: 4, bookingDate: '2027-01-16',
  basePrice: 175, forecastTemperature: 8, finalPrice: 227.50,
  createdAt: '2026-12-18T16:12:00.03526Z'
};
function rows(item) {
  const details = item.children[2];
  assert.equal(details.tag, 'details');
  return details.children[1].children.map(pair => pair.children.map(child => child.textContent));
}

test('Saved Dundee prices and forecast appear inside a labelled disclosure', () => {
  const item = bookingItem(sample);
  assert.equal(item.children[0].textContent, 'Dundee · 16 January 2027');
  assert.equal(item.children[1], 'Booking #2 · Full day · £227.50');
  const summary = item.children[2].children[0];
  assert.equal(summary.tag, 'summary');
  assert.equal(summary['aria-label'], 'Price breakdown for booking #2');
  assert.deepEqual(rows(item), [
    ['Booked on', '18 Dec 2026'], ['Forecast at booking', '8°C'],
    ['Full-day room hire', '£175.00'], ['Temperature surcharge (30%)', '£52.50'],
    ['Total for the day', '£227.50']
  ]);
});

test('A sub-zero forecast retains the original 50% surcharge', () => {
  const item = bookingItem({...sample, bookingId: 1, bookingDate: '2027-01-15',
    forecastTemperature: -5, finalPrice: 262.50});
  assert.deepEqual(rows(item)[1], ['Forecast at booking', '-5°C']);
  assert.deepEqual(rows(item)[3], ['Temperature surcharge (50%)', '£87.50']);
  assert.deepEqual(rows(item)[4], ['Total for the day', '£262.50']);
});

test('A zero surcharge and zero-degree forecast remain visible', () => {
  const item = bookingItem({...sample, forecastTemperature: 20, finalPrice: 175});
  assert.deepEqual(rows(item)[3], ['Temperature surcharge (0%)', '£0.00']);
  const cold = bookingItem({...sample, forecastTemperature: 0, finalPrice: 262.5});
  assert.deepEqual(rows(cold)[1], ['Forecast at booking', '0°C']);
});

test('Date of purchase follows UK summer time while the reserved day is unchanged', () => {
  const item = bookingItem({...sample, createdAt: '2026-06-30T23:30:00Z', bookingDate: '2026-07-02'});
  assert.deepEqual(rows(item)[0], ['Booked on', '1 Jul 2026']);
  assert.equal(item.children[0].textContent, 'Dundee · 2 July 2026');
});

test('Incomplete records do not invent prices, temperatures or dates', () => {
  for (const basePrice of [undefined, null, 0, 300]) {
    const item = bookingItem({...sample, basePrice});
    assert.equal(item.children.length, 2);
    assert.match(item.children[1], /£227\.50/);
  }
  const partial = bookingItem({...sample, forecastTemperature: null, createdAt: null, finalPrice: 195.01});
  assert.deepEqual(rows(partial)[1], ['Temperature surcharge', '£20.01']);
  assert.equal(rows(partial).length, 3);
  const invalid = bookingItem({...sample, bookingDate: '2027-02-30'});
  assert.match(invalid.textContent, /could not be displayed/);
});

test('History uses only saved prices even when room lookup fails', async t => {
  const calls = [];
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    calls.push(url);
    if (url === '/api/bookings') {
      assert.equal(options.headers.Authorization, 'Bearer simulated');
      return Response.json([{...sample, location: undefined}]);
    }
    return new Response(null, {status: 503});
  });
  const [record] = await historyFor('simulated', new AbortController().signal);
  const item = bookingItem(record);
  assert.equal(item.children[0].textContent, 'Room 4 · 16 January 2027');
  assert.deepEqual(rows(item).at(-1), ['Total for the day', '£227.50']);
  assert.deepEqual(calls, ['/api/bookings', '/api/rooms']);
});
