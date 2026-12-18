// These tests replace fetch locally. They never create a reservation on AWS.
import {test, afterEach} from 'node:test';
import assert from 'node:assert/strict';
import {reserveRoom} from '../js/booking.js';

const original = globalThis.fetch;
const quote = Object.freeze({
  roomId: 4, location: 'Dundee', capacity: 25, bookingDate: '2027-01-16',
  basePrice: 175, forecastTemperature: 8, surchargePercentage: 30, finalPrice: 227.50
});
const saved = {roomId: 4, bookingDate: '2027-01-16', finalPrice: 227.5, bookingId: 73};
const send = () => reserveRoom('sample', quote);
afterEach(() => { globalThis.fetch = original; });

test('A matching HTTP 201 confirms the booking and displays the returned reference', async () => {
  let call;
  globalThis.fetch = async (url, options) => {
    call = {url,options};
    return Response.json(saved,{status:201});
  };
  assert.deepEqual(await send(), {state:'confirmed', bookingId:73});
  assert.equal(call.url,'/api/bookings');
  assert.equal(call.options.method,'POST');
  assert.equal(call.options.headers.Authorization,'Bearer sample');
  assert.equal(call.options.headers['Content-Type'],'application/json');
  assert.equal(call.options.redirect,'error');
  assert.deepEqual(JSON.parse(call.options.body), {roomId:4,bookingDate:'2027-01-16',quotedPrice:227.5});
});
test('No submission without an access token or valid quote', async () => {
  let calls = 0;
  globalThis.fetch = async () => { calls++; };
  assert.equal((await reserveRoom('',quote)).state,'expired');
  for (const bad of [undefined,{}, {...quote,roomId:0}, {...quote,finalPrice:NaN}]) {
    assert.equal((await reserveRoom('sample',bad)).state,'invalid');
  }
  assert.equal(calls,0);
});
test('An expired token requires a new login', async () => {
  globalThis.fetch = async () => Response.json({}, {status:401});
  assert.equal((await send()).state,'expired');
});
test('A booking conflict blocks further confirmation', async () => {
  globalThis.fetch = async () => Response.json({message:'Room is already booked for the selected date'}, {status:409});
  assert.equal((await send()).state,'unavailable');
});
test('A changed price requires a new quote', async () => {
  globalThis.fetch = async () => Response.json({message:'Price changed'}, {status:409});
  assert.equal((await send()).state,'refresh');
});
test('Missing reference or inconsistent receipt cannot confirm a booking', async () => {
  for (const change of [{bookingId:null},{roomId:5},{bookingDate:'2027-01-17'},{finalPrice:175}]) {
    globalThis.fetch = async () => Response.json({...saved,...change}, {status:201});
    assert.equal((await send()).state,'unknown');
  }
});
test('An unexpected success status or service error cannot confirm a booking', async () => {
  for (const status of [200,202,500,502,503]) {
    globalThis.fetch = async () => Response.json(saved, {status});
    assert.equal((await send()).state,'unknown');
  }
});
test('A lost response prompts a history check without retrying', async () => {
  let calls = 0;
  globalThis.fetch = async () => { calls++; throw new Error('Timeout'); };
  assert.equal((await send()).state,'unknown');
  assert.equal(calls,1);
});
