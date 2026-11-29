import React, { useState, useEffect, useRef } from "react";
import { QRCodeCanvas } from "qrcode.react";
import { useParams, Link, useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { getBookingById, cancelBooking } from "../services/bookingService";
import { getEvent } from "../services/eventService";
import { getErrorMessage } from "../services/api";
import Loader from "../components/Loader";
import ErrorMessage from "../components/ErrorMessage";
import { ArrowLeft, QrCode, Download, CalendarPlus, CheckCircle2, Receipt } from "lucide-react";
import { StatusBadge } from "../components/ui";
import { fmtDay, fmtTime, fmtPrice } from "../utils/format";

const BookingDetails = () => {
  const { id } = useParams();
  const { user } = useAuth();

  const [booking, setBooking] = useState(null);
  const [event, setEvent] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [actionLoading, setActionLoading] = useState(false);
  const qrRef = useRef(null);
  const justPaid = useLocation().state?.justPaid;

  const fetchBooking = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await getBookingById(id);
      setBooking(data);

      if (data?.eventId) {
        try {
          const eventData = await getEvent(data.eventId);
          setEvent(eventData);
        } catch (evtErr) {
          console.warn("Could not fetch associated event details", evtErr);
        }
      }
    } catch (err) {
      console.error("Failed to fetch booking details", err);
      setError(getErrorMessage(err, "We couldn't load this ticket."));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchBooking();
  }, [id]);

  const handleDownloadTicket = () => {
    const canvas = qrRef.current;
    if (!canvas) return;
    const link = document.createElement("a");
    link.href = canvas.toDataURL("image/png");
    link.download = `stageflow-ticket-${booking.id}.png`;
    link.click();
  };

  const handleCancel = async () => {
    const refundNote = booking?.paymentStatus === "SUCCESS" ? ` Your ${fmtPrice(booking.amountPaid)} test payment will be refunded.` : "";
    if (!window.confirm(`Cancel this booking? Your seat will be released.${refundNote}`)) return;
    setActionLoading(true);
    try {
      await cancelBooking(id);
      fetchBooking();
    } catch (err) {
      alert(getErrorMessage(err, "Couldn't cancel the booking. Try again."));
    } finally {
      setActionLoading(false);
    }
  };

  if (loading) return <Loader message="Getting your ticket…" />;
  if (error || !booking) return <ErrorMessage message={error || "We couldn't find this booking."} onRetry={fetchBooking} />;

  const canCancel = booking.status === "CONFIRMED" || booking.status === "PENDING";
  const seat = booking.seatNumber || (booking.seatId ? `#${booking.seatId}` : "—");
  const title = event?.name || booking.eventName || `Event #${booking.eventId}`;
  const hasTicket = booking.status === "CONFIRMED" && booking.ticketCode;
  const used = Boolean(booking.checkedInAt);

  return (
    <div className="page max-w-4xl">
      <Link to="/my-bookings" className="inline-flex items-center gap-1.5 text-sm text-muted hover:text-fg mb-6">
        <ArrowLeft className="w-4 h-4" /> My tickets
      </Link>

      {justPaid && booking.paymentStatus === "SUCCESS" && (
        <div className="alert alert-success mb-6 items-center" role="status">
          <CheckCircle2 className="w-5 h-5 shrink-0" />
          <span>
            Payment of <strong>{fmtPrice(booking.amountPaid)}</strong> received ({booking.paymentReference}). Your seat is confirmed and your ticket is ready.
          </span>
        </div>
      )}

      <article className="card overflow-hidden grid md:grid-cols-[1fr_auto]" aria-label={`Ticket for ${title}`}>
        {/* Left: event details */}
        <div className="p-6 sm:p-8 space-y-6 min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <StatusBadge status={booking.status} />
            {hasTicket && (used ? <span className="badge badge-warning">Used at entry</span> : <span className="badge badge-accent">Ready to scan</span>)}
            <span className="text-xs text-faint tabular-nums ml-auto">Booking #{booking.id}</span>
          </div>

          <div>
            <p className="eyebrow">StageFlow ticket</p>
            <h1 className="display text-3xl sm:text-4xl mt-1 break-words">{title}</h1>
          </div>

          <dl className="grid grid-cols-2 gap-5">
            <div>
              <dt className="eyebrow">Date</dt>
              <dd className="font-semibold mt-1">{fmtDay(event?.eventDate)}</dd>
            </div>
            <div>
              <dt className="eyebrow">Time</dt>
              <dd className="font-semibold mt-1">{fmtTime(event?.eventDate) || "—"}</dd>
            </div>
            <div className="col-span-2">
              <dt className="eyebrow">Venue</dt>
              <dd className="font-semibold mt-1 break-words">{event?.venue || "—"}</dd>
            </div>
            <div>
              <dt className="eyebrow">Ticket holder</dt>
              <dd className="font-semibold mt-1 truncate">{user?.name || `User #${booking.userId}`}</dd>
            </div>
            <div>
              <dt className="eyebrow">Seat</dt>
              <dd className="display text-3xl mt-1 tabular-nums">{seat}</dd>
            </div>
          </dl>

          <div className="flex flex-wrap gap-2 pt-2">
            {hasTicket && (
              <>
                <button onClick={handleDownloadTicket} className="btn btn-primary">
                  <Download className="w-4 h-4" /> Save QR
                </button>
                {event?.eventDate && (
                  <a href={calendarLink(title, event)} target="_blank" rel="noreferrer" className="btn btn-secondary">
                    <CalendarPlus className="w-4 h-4" /> Add to calendar
                  </a>
                )}
              </>
            )}
            {booking.status === "PENDING" && (
              <Link to={`/events/${booking.eventId}`} className="btn btn-primary">Finish booking</Link>
            )}
            {canCancel && (
              <button onClick={handleCancel} disabled={actionLoading} className="btn btn-ghost text-danger">
                {actionLoading ? "Cancelling…" : "Cancel booking"}
              </button>
            )}
          </div>
        </div>

        {/* Right: perforated stub with the QR */}
        <div className="ticket-perf md:w-72 bg-surface-2 p-6 sm:p-8 flex flex-col items-center justify-center text-center gap-4 border-t-2 border-dashed border-line md:border-t-0">
          {hasTicket ? (
            <>
              <div className={`p-3 bg-white rounded-xl border-[length:var(--border-w)] border-line ${used ? "opacity-50" : ""}`}>
                <QRCodeCanvas
                  ref={qrRef}
                  value={booking.ticketCode}
                  size={200}
                  level="M"
                  marginSize={1}
                  title={`QR ticket for booking ${booking.id}`}
                />
              </div>
              <p className="text-sm text-muted max-w-[14rem]">
                {used
                  ? `Scanned ${new Date(booking.checkedInAt).toLocaleString(undefined, { day: "numeric", month: "short", hour: "numeric", minute: "2-digit" })}. This ticket has been used.`
                  : "Show this at the entrance. It can be scanned once."}
              </p>
            </>
          ) : (
            <>
              <span className="w-20 h-20 rounded-xl bg-surface flex items-center justify-center text-faint border-[length:var(--border-w)] border-line-soft">
                <QrCode className="w-10 h-10" />
              </span>
              <p className="text-sm text-muted max-w-[14rem]">
                {booking.status === "PENDING"
                  ? "Confirm your seat to get your QR ticket."
                  : `No ticket. This booking was ${booking.status.toLowerCase()}.`}
              </p>
            </>
          )}
        </div>
      </article>

      {booking.amountPaid != null && (
        <section className="card-flat mt-6 p-6" aria-labelledby="receipt-title">
          <div className="flex items-center justify-between gap-3 mb-4">
            <h2 id="receipt-title" className="text-lg font-bold flex items-center gap-2">
              <Receipt className="w-5 h-5 text-accent" /> Payment receipt
            </h2>
            <span className={`badge ${booking.paymentStatus === "REFUNDED" ? "badge-warning" : "badge-success"}`}>
              {booking.paymentStatus === "REFUNDED" ? "Refunded" : "Paid"}
            </span>
          </div>
          <dl className="grid gap-4 sm:grid-cols-4 text-sm">
            <div><dt className="eyebrow">Amount</dt><dd className="font-semibold mt-1 tabular-nums">{fmtPrice(booking.amountPaid)}</dd></div>
            <div><dt className="eyebrow">Method</dt><dd className="font-semibold mt-1">{booking.paymentMethod}</dd></div>
            <div><dt className="eyebrow">Reference</dt><dd className="font-mono mt-1 break-all">{booking.paymentReference}</dd></div>
            <div>
              <dt className="eyebrow">{booking.paymentStatus === "REFUNDED" ? "Refunded" : "Paid on"}</dt>
              <dd className="font-semibold mt-1">
                {new Date(booking.paymentStatus === "REFUNDED" ? booking.refundedAt : booking.paidAt).toLocaleString(undefined, { day: "numeric", month: "short", year: "numeric", hour: "numeric", minute: "2-digit" })}
              </dd>
            </div>
          </dl>
          <p className="hint mt-4">Test-mode payment. No real money was charged{booking.paymentStatus === "REFUNDED" ? " or refunded" : ""}.</p>
        </section>
      )}
    </div>
  );
};

// Google Calendar link for the event (2-hour slot, local time)
const calendarLink = (title, event) => {
  const pad = (n) => String(n).padStart(2, "0");
  const fmt = (d) => `${d.getFullYear()}${pad(d.getMonth() + 1)}${pad(d.getDate())}T${pad(d.getHours())}${pad(d.getMinutes())}00`;
  const start = new Date(event.eventDate);
  const end = new Date(start.getTime() + 2 * 60 * 60 * 1000);
  const params = new URLSearchParams({ action: "TEMPLATE", text: title, dates: `${fmt(start)}/${fmt(end)}`, location: event.venue || "" });
  return `https://calendar.google.com/calendar/render?${params}`;
};

export default BookingDetails;
