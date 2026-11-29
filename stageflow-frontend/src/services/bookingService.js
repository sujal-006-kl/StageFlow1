import api from "./api";

// The backend identifies the user from the JWT (Authorization header), so no
// userId is sent. Callers may still pass one; it is ignored.

export const holdSeat = async (eventId, seatId) => {
  const response = await api.post("/api/bookings/hold", null, { params: { eventId, seatId } });
  return response.data;
};

export const confirmBooking = async (bookingId) => {
  const response = await api.post(`/api/bookings/${bookingId}/confirm`);
  return response.data;
};

// TEST-MODE payment for a paid event. Body: { method: "CARD", cardNumber, expiry, cvc, cardholder } or { method: "UPI", upiId }.
// Resolves with { success, message, reference, amount, method, booking }. A decline comes back as HTTP 402 with the same shape.
export const payBooking = async (bookingId, payment) => {
  try {
    const response = await api.post(`/api/bookings/${bookingId}/pay`, payment);
    return response.data;
  } catch (err) {
    if (err.response?.status === 402 && err.response.data) return err.response.data;
    throw err;
  }
};

export const cancelBooking = async (bookingId) => {
  const response = await api.post(`/api/bookings/${bookingId}/cancel`);
  return response.data;
};

// Bookings of the logged-in user
export const getUserBookings = async () => {
  const response = await api.get("/api/bookings/my");
  return response.data;
};

export const getMyBookings = getUserBookings;

// Admin: every booking in the system
export const getAllBookings = async () => {
  const response = await api.get("/api/bookings");
  return response.data;
};

export const getBookingById = async (bookingId) => {
  const response = await api.get(`/api/bookings/${bookingId}`);
  return response.data;
};

// Admin: scan a ticket QR at the entrance. Returns { result, admit, message, booking }
export const checkInTicket = async (ticket) => {
  const response = await api.post("/api/bookings/check-in", { ticket });
  return response.data;
};

// Seats are created automatically from the event capacity when first requested
export const getEventSeats = async (eventId) => {
  const response = await api.get(`/api/bookings/seats/event/${eventId}`);
  return response.data;
};

export const generateEventSeats = async (eventId) => {
  const response = await api.post(`/api/bookings/seats/generate/${eventId}`);
  return response.data;
};
