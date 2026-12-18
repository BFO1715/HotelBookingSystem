// Submit the approved server quote once. Identity comes from the access token.
export async function reserveRoom(token, quote) {
  if (!token) return {state: 'expired'};
  if (!Number.isSafeInteger(quote?.roomId) || quote.roomId < 1 ||
      !/^\d{4}-\d{2}-\d{2}$/.test(quote.bookingDate) ||
      !Number.isFinite(quote.finalPrice) || quote.finalPrice <= 0) {
    return {state: 'invalid'};
  }

  try {
    const response = await fetch('/api/bookings', {
      method: 'POST', cache: 'no-store', redirect: 'error',
      signal: AbortSignal.timeout(25000),
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
        Authorization: 'Bearer ' + token
      },
      body: JSON.stringify({
        roomId: quote.roomId,
        bookingDate: quote.bookingDate,
        quotedPrice: quote.finalPrice
      })
    });
    if (response.status === 401) return {state: 'expired'};
    if (response.status === 403) return {state: 'forbidden'};
    if (response.status === 409) {
      const error = await response.json().catch(() => ({}));
      return {state: error?.message === 'Room is already booked for the selected date'
        ? 'unavailable' : 'refresh'};
    }
    if ([400, 404, 422].includes(response.status)) return {state: 'invalid'};
    if (response.status !== 201) return {state: 'unknown'};

    const saved = await response.json();
    if (!Number.isSafeInteger(saved?.bookingId) || saved.bookingId < 1 ||
        saved.roomId !== quote.roomId || saved.bookingDate !== quote.bookingDate ||
        saved.finalPrice !== quote.finalPrice) return {state: 'unknown'};
    return {state: 'confirmed', bookingId: saved.bookingId};
  } catch {
    // A response can be lost after a successful insert. Never retry a POST automatically.
    return {state: 'unknown'};
  }
}
