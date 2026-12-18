// Only public GETs. The preview server routes these paths to the two ECS services.
async function read(path, signal) {
  const response = await fetch(path, {
    headers: {Accept: 'application/json'}, signal, cache: 'no-store'
  });
  if (signal?.aborted) throw new Error("Search cancelled");
  if (!response.ok) throw new Error('HTTP ' + response.status);
  return response.json();
}

export async function checkRoom(name, date, signal) {
  const rooms = await read('/api/rooms', signal);
  const room = rooms.find(r => r.location?.name === name);
  if (!Number.isInteger(room?.roomId)) throw new Error('Unknown location');
  const query = '?' + new URLSearchParams({roomId: room.roomId, date});
  const matches = data => data.roomId === room.roomId && data.bookingDate === date;
  const availability = await read('/api/bookings/availability' + query, signal);
  if (!matches(availability) || typeof availability.available !== 'boolean') {
    throw new Error('Unexpected availability response');
  }
  if (!availability.available) return null;
  const quote = await read('/api/bookings/quote' + query, signal);
  if (!matches(quote) || quote.location !== name ||
      ![quote.capacity, quote.basePrice, quote.forecastTemperature,
        quote.surchargePercentage, quote.finalPrice].every(Number.isFinite)) {
    throw new Error('Unexpected quote response');
  }
  return quote;
}

// The server identifies the customer from the token. No client-side user ID filter.
export async function historyFor(token, signal) {
  const response = await fetch('/api/bookings', {
    headers: {Accept: 'application/json', Authorization: 'Bearer ' + token},
    cache: 'no-store', redirect: 'error', signal
  });
  if (response.status === 401) {
    const error = new Error('Session rejected');
    error.code = 'SessionExpired';
    throw error;
  }
  if (!response.ok) throw new Error('Booking history unavailable');
  const bookings = await response.json();
  if (!Array.isArray(bookings)) throw new Error('Unexpected history');
  if (!bookings.length) return [];
  // Keep records readable by room number if the locations service is unavailable.
  const rooms = await read('/api/rooms', signal).catch(() => []);
  const names = new Map(Array.isArray(rooms) ? rooms.map(r => [r.roomId, r.location?.name]) : []);
  return bookings.map(b => ({...b, location: names.get(b.roomId) || 'Room ' + b.roomId}));
}
