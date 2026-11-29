import React from "react";
import { Link } from "react-router-dom";
import { ArrowRight, QrCode } from "lucide-react";
import { StatusBadge } from "./ui";
import { fmtDateTime, fmtPrice } from "../utils/format";

// Ticket-shaped card: details on the left, seat on a perforated stub on the right.
const BookingCard = ({ booking, onCancel }) => {
  const { id, eventId, eventName = `Event #${eventId}`, seatId, seatNumber, status = "PENDING", createdAt } = booking;
  const canCancel = status === "CONFIRMED" || status === "PENDING";
  const seat = seatNumber || (seatId ? `#${seatId}` : "—");
  const inactive = status === "CANCELLED" || status === "EXPIRED";

  return (
    <article className={`card flex overflow-hidden ${inactive ? "opacity-70" : ""}`}>
      <div className="flex-1 min-w-0 p-5 space-y-3">
        <div className="flex items-center justify-between gap-2">
          <StatusBadge status={status} />
          <span className="text-xs text-faint tabular-nums">#{id}</span>
        </div>
        <h3 className="font-bold text-lg leading-snug truncate" title={eventName}>{eventName}</h3>
        <p className="text-xs text-muted">
          Booked {fmtDateTime(createdAt)}
          {booking.amountPaid != null && (
            <> · {booking.paymentStatus === "REFUNDED" ? "Refunded" : "Paid"} {fmtPrice(booking.amountPaid)}</>
          )}
        </p>
        <div className="flex flex-wrap items-center gap-2 pt-1">
          <Link to={`/booking/${id}`} className="btn btn-secondary btn-sm">
            {status === "CONFIRMED" ? <><QrCode className="w-4 h-4" /> Show ticket</> : <>Details <ArrowRight className="w-4 h-4" /></>}
          </Link>
          {canCancel && onCancel && (
            <button onClick={() => onCancel(id)} className="btn btn-ghost btn-sm text-danger">
              Cancel
            </button>
          )}
        </div>
      </div>
      <div className="ticket-perf w-24 sm:w-28 shrink-0 bg-surface-2 flex flex-col items-center justify-center gap-1 p-3">
        <span className="eyebrow text-[10px]">Seat</span>
        <span className="display text-2xl sm:text-3xl tabular-nums">{seat}</span>
      </div>
    </article>
  );
};

export default BookingCard;
