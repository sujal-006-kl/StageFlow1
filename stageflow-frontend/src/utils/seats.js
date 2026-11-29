// Seat labels look like "A1", "B10", "AA3": letters = row, number = position in the row.

export const parseSeat = (label = "") => {
  const match = /^([A-Z]+)(\d+)$/.exec(label);
  return match ? { row: match[1], col: Number(match[2]) } : { row: label.charAt(0) || "A", col: 0 };
};

// A..Z, then AA, AB, ...: shorter row names come first
export const compareRows = (a, b) => (a.length - b.length) || a.localeCompare(b);

// Groups seats by row, rows in order, seats in each row sorted by position.
export const groupSeatsByRow = (seats = []) => {
  const rows = {};
  seats.forEach((seat) => {
    const { row } = parseSeat(seat.seatNumber);
    (rows[row] = rows[row] || []).push(seat);
  });
  const rowKeys = Object.keys(rows).sort(compareRows);
  rowKeys.forEach((key) => rows[key].sort((x, y) => parseSeat(x.seatNumber).col - parseSeat(y.seatNumber).col));
  return { rows, rowKeys };
};

// Automatic seat pick: the free seat in the frontmost row, closest to that row's centre.
export const pickBestSeat = (seats = []) => {
  const { rows, rowKeys } = groupSeatsByRow(seats);
  for (const key of rowKeys) {
    const rowSeats = rows[key];
    const free = rowSeats.filter((s) => s.status === "AVAILABLE");
    if (free.length === 0) continue;
    const cols = rowSeats.map((s) => parseSeat(s.seatNumber).col);
    const centre = (Math.min(...cols) + Math.max(...cols)) / 2;
    return free.reduce((best, s) =>
      Math.abs(parseSeat(s.seatNumber).col - centre) < Math.abs(parseSeat(best.seatNumber).col - centre) ? s : best
    );
  }
  return null;
};
