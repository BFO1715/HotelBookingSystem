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
