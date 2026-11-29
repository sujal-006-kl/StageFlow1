import React, { useState, useEffect } from "react";
import { useParams, Link, useNavigate, useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { getEvent } from "../services/eventService";
import { holdSeat, confirmBooking, cancelBooking, getEventSeats } from "../services/bookingService";
import { pickBestSeat } from "../utils/seats";
import { getErrorMessage } from "../services/api";
import SeatSelector from "../components/SeatSelector";
import Loader from "../components/Loader";
import ErrorMessage from "../components/ErrorMessage";
import Checkout from "../components/Checkout";
import { CalendarDays, CalendarX, MapPin, Wallet, ArrowLeft, ArrowRight, Clock, AlertCircle, Shield, LogIn, Wand2, Check, Pencil, Ticket } from "lucide-react";
import { EmptyState, EventStatusBadge } from "../components/ui";
import { fmtDay, fmtTime } from "../utils/format";
import { availability, fmtPrice, isPaid } from "../utils/format";

const EventDetails = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const { isAuthenticated, isAdmin } = useAuth();

  const [event, setEvent] = useState(null);
  const [seats, setSeats] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [selectedSeat, setSelectedSeat] = useState(null);
  const [bookingStep, setBookingStep] = useState("SELECT"); // SELECT | HOLD
  const [currentBooking, setCurrentBooking] = useState(null);
  const [holdSecondsLeft, setHoldSecondsLeft] = useState(300);
  const [actionLoading, setActionLoading] = useState(false);
  const [actionError, setActionError] = useState(null);

  const fetchEventAndSeats = async (silent = false) => {
    if (!silent) {
      setLoading(true);
      setError(null);
    }
    try {
      const eventData = await getEvent(id);
      setEvent(eventData);

      try {
        const seatsData = await getEventSeats(id);
        setSeats(Array.isArray(seatsData) ? seatsData : []);
      } catch (seatErr) {
        console.warn("Failed to fetch seats for event", seatErr);
      }
    } catch (err) {
      console.error("Failed to load event details", err);
      if (!silent) {
        setError(getErrorMessage(err, "Unable to load event details. Please check your connection."));
      }
    } finally {
      if (!silent) {
        setLoading(false);
      }
    }
  };

  useEffect(() => {
    fetchEventAndSeats(false);
  }, [id]);

  // Hold expiration countdown timer
  useEffect(() => {
    if (bookingStep !== "HOLD" || !currentBooking) return;

    const timer = setInterval(() => {
      setHoldSecondsLeft((prev) => {
        if (prev <= 1) {
          clearInterval(timer);
          setBookingStep("SELECT");
          setCurrentBooking(null);
          setSelectedSeat(null);
          setActionError("Your 5-minute hold ran out. Pick a seat again.");
          fetchEventAndSeats(true);
          return 0;
        }
        return prev - 1;
      });
    }, 1000);

    return () => clearInterval(timer);
  }, [bookingStep, currentBooking]);

  // Automatic seat allocation for the user: best free seat (front rows, near the centre)
  const handlePickBestSeat = () => {
    const best = pickBestSeat(seats);
    if (best) {
      setSelectedSeat(best.id);
      setActionError(null);
    } else {
      setActionError("There are no free seats left.");
    }
  };

  const handleHoldSeat = async () => {
    if (!isAuthenticated) {
      navigate("/login", { state: { from: location } });
      return;
    }

    if (!selectedSeat || actionLoading) return;
    setActionLoading(true);
    setActionError(null);

    try {
      const res = await holdSeat(id, selectedSeat);
      setCurrentBooking(res);
      setHoldSecondsLeft(300); // 5-minute standard hold window
      setBookingStep("HOLD");
      // Silently refresh without full-page loader flicker
      fetchEventAndSeats(true);
    } catch (err) {
      console.error("Hold seat error", err);
      setActionError(getErrorMessage(err, "Someone just took that seat. Pick another one."));
      // Immediately refresh seats so the grid updates state in case another user took it
      fetchEventAndSeats(true);
    } finally {
      setActionLoading(false);
    }
  };

  const handleConfirmBooking = async () => {
    if (!currentBooking || actionLoading) return;

    setActionLoading(true);
    setActionError(null);

    try {
      // The confirmed booking carries the signed QR ticket; the ticket page shows it
      await confirmBooking(currentBooking.id);
      navigate(`/booking/${currentBooking.id}`);
    } catch (err) {
      console.error("Confirm booking error", err);
      const errorMsg = getErrorMessage(err, "Failed to confirm booking.");
      setActionError(errorMsg);

      // If hold expired, automatically reset hold state so user can select another seat
      if (
        errorMsg.toLowerCase().includes("expired") ||
        (err.response?.data?.message && err.response.data.message.toLowerCase().includes("expired"))
      ) {
        setBookingStep("SELECT");
        setCurrentBooking(null);
        setSelectedSeat(null);
        fetchEventAndSeats(true);
      }
    } finally {
      setActionLoading(false);
    }
  };

  const handleCancelHold = async () => {
    if (currentBooking) {
      try {
        await cancelBooking(currentBooking.id);
      } catch (err) {
        console.warn("Cancel hold error", err);
      }
    }
    setBookingStep("SELECT");
    setCurrentBooking(null);
    setSelectedSeat(null);
    fetchEventAndSeats(true);
  };

  if (loading) return <Loader message="Loading event and seat map…" />;
  if (error || !event) return <ErrorMessage message={error || "This event doesn't exist."} onRetry={() => fetchEventAndSeats(false)} />;

  const isSoldOut = event.availableSeats === 0;
  const hasEnded = event.status === "COMPLETED" || (event.eventDate && new Date(event.eventDate) < new Date());
  const isBookingDisabled = event.status !== "UPCOMING" || isSoldOut || hasEnded;
  const selectedSeatObj = seats.find((s) => s.id === selectedSeat);
  const seatLabel = selectedSeatObj ? selectedSeatObj.seatNumber : null;
  const avail = availability(event.availableSeats ?? 0, event.capacity ?? 0);
  const mins = Math.floor(holdSecondsLeft / 60);
  const secs = (holdSecondsLeft % 60).toString().padStart(2, "0");
  const step = bookingStep === "HOLD" ? 2 : selectedSeat ? 1 : 0;
  const paid = isPaid(event.ticketPrice);

  return (
    <div className="page">
      <Link to="/events" className="inline-flex items-center gap-1.5 text-sm text-muted hover:text-fg mb-6">
        <ArrowLeft className="w-4 h-4" /> All events
      </Link>

      {/* Event header */}
      <header className="grid gap-6 lg:grid-cols-[1fr_auto] lg:items-end pb-8 mb-8 border-b-[length:var(--border-w)] border-line">
        <div className="space-y-4 min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <EventStatusBadge status={event.status} eventDate={event.eventDate} />
            {event.status === "UPCOMING" && <span className={`badge ${avail.cls}`}>{avail.text}</span>}
          </div>
          <h1 className="display text-4xl sm:text-5xl break-words">{event.name}</h1>
          {event.description && <p className="text-muted max-w-3xl">{event.description}</p>}
        </div>
        <dl className="grid grid-cols-2 lg:grid-cols-1 gap-4 lg:min-w-[16rem]">
          <div className="flex gap-3">
            <CalendarDays className="w-5 h-5 text-accent shrink-0 mt-0.5" aria-hidden="true" />
            <div>
              <dt className="eyebrow">When</dt>
              <dd className="font-semibold">{fmtDay(event.eventDate)}</dd>
              <dd className="text-sm text-muted">{fmtTime(event.eventDate)}</dd>
            </div>
          </div>
          <div className="flex gap-3">
            <MapPin className="w-5 h-5 text-accent shrink-0 mt-0.5" aria-hidden="true" />
            <div className="min-w-0">
              <dt className="eyebrow">Where</dt>
              <dd className="font-semibold break-words">{event.venue || "Venue TBA"}</dd>
              <dd className="text-sm text-muted tabular-nums">{event.capacity} seats</dd>
            </div>
          </div>
          <div className="flex gap-3">
            <Wallet className="w-5 h-5 text-accent shrink-0 mt-0.5" aria-hidden="true" />
            <div>
              <dt className="eyebrow">Ticket</dt>
              <dd className="font-semibold tabular-nums">{fmtPrice(event.ticketPrice)}</dd>
              <dd className="text-sm text-muted">{paid ? "Per seat" : "No payment needed"}</dd>
            </div>
          </div>
        </dl>
      </header>

      {isAdmin && (
        <div className="alert bg-surface-2 text-fg mb-6 items-center justify-between flex-wrap">
          <span className="flex items-center gap-2 text-sm">
            <Shield className="w-4 h-4 text-accent shrink-0" />
            Seats are laid out automatically from the capacity ({seats.length} seats). Change the capacity and the map updates.
          </span>
          <Link to={`/admin/events/edit/${event.id}`} className="btn btn-secondary btn-sm">
            <Pencil className="w-4 h-4" /> Edit event
          </Link>
        </div>
      )}

      {isBookingDisabled ? (
        <EmptyState
          icon={isSoldOut ? Ticket : CalendarX}
          title={event.status === "CANCELLED" ? "This event was cancelled" : hasEnded ? "This event has ended" : isSoldOut ? "This event is sold out" : "Booking is closed"}
          body={
            event.status === "CANCELLED"
              ? "It won't go ahead, so tickets can't be booked."
              : hasEnded
              ? "Tickets are no longer on sale."
              : isSoldOut
              ? "Every seat has been taken. Seats sometimes free up when holds expire, so check back later."
              : `This event is ${event.status.toLowerCase()}.`
          }
          action={<Link to="/events" className="btn btn-secondary">Find another event</Link>}
        />
      ) : (
        <div className="grid gap-6 lg:grid-cols-[1fr_22rem] items-start">
          {/* Seat map */}
          <section aria-labelledby="seat-map-title" className="min-w-0">
            <div className="flex items-center justify-between gap-3 mb-3">
              <h2 id="seat-map-title" className="text-xl font-bold">Choose a seat</h2>
              {bookingStep === "SELECT" && (
                <button onClick={handlePickBestSeat} className="btn btn-secondary btn-sm">
                  <Wand2 className="w-4 h-4" /> Best available
                </button>
              )}
            </div>
            <SeatSelector selectedSeat={selectedSeat} onSelectSeat={setSelectedSeat} seats={seats} disabled={bookingStep !== "SELECT"} />
          </section>

          {/* Booking panel */}
          <aside className="card p-5 space-y-5 lg:sticky lg:top-24" aria-label="Your booking">
            <ol className="flex items-center gap-2 text-xs font-semibold" aria-label="Booking steps">
              {["Seat", "Hold", paid ? "Pay" : "Confirm"].map((label, i) => (
                <li key={label} className="flex items-center gap-2 flex-1">
                  <span
                    className={`w-6 h-6 rounded-full flex items-center justify-center text-[11px] border-[length:var(--border-w)] ${
                      i < step ? "bg-accent text-on-accent border-accent" : i === step ? "bg-highlight text-on-highlight border-line" : "border-line-soft text-faint"
                    }`}
                    aria-current={i === step ? "step" : undefined}
                  >
                    {i < step ? <Check className="w-3.5 h-3.5" /> : i + 1}
                  </span>
                  <span className={i === step ? "text-fg" : "text-muted"}>{label}</span>
                  {i < 2 && <span className="flex-1 h-px bg-line-soft" aria-hidden="true" />}
                </li>
              ))}
            </ol>

            <div className="flex items-center justify-between rounded-[var(--radius)] bg-surface-2 p-4">
              <div>
                <p className="eyebrow">Your seat</p>
                <p className="display text-4xl tabular-nums mt-1">{seatLabel || "—"}</p>
              </div>
              {seatLabel && bookingStep === "SELECT" && (
                <button onClick={() => setSelectedSeat(null)} className="btn btn-ghost btn-sm">Change</button>
              )}
            </div>

            {actionError && (
              <div className="alert alert-danger" role="alert">
                <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" /> <span>{actionError}</span>
              </div>
            )}

            {bookingStep === "SELECT" && (
              <div className="space-y-3">
                {!isAuthenticated ? (
                  <>
                    <button onClick={() => navigate("/login", { state: { from: location } })} className="btn btn-primary btn-lg w-full">
                      <LogIn className="w-4 h-4" /> Log in to book
                    </button>
                    <p className="hint text-center">You can look around first. You'll need an account to hold a seat.</p>
                  </>
                ) : (
                  <>
                    <button onClick={handleHoldSeat} disabled={!selectedSeat || actionLoading} className="btn btn-primary btn-lg w-full">
                      {actionLoading ? "Holding…" : seatLabel ? `Hold seat ${seatLabel}` : "Select a seat first"}
                    </button>
                    <p className="hint text-center">
                      We'll keep it for 5 minutes while you {paid ? `pay (${fmtPrice(event.ticketPrice)})` : "confirm"}.
                    </p>
                  </>
                )}
              </div>
            )}

            {bookingStep === "HOLD" && (
              <div className="space-y-4">
                <div className={`alert ${holdSecondsLeft <= 60 ? "alert-danger" : "alert-warning"} items-center justify-between`} role="timer" aria-live="off">
                  <span className="flex items-center gap-2"><Clock className="w-4 h-4" /> Held for you</span>
                  <span className="font-bold text-lg tabular-nums">{mins}:{secs}</span>
                </div>
                {paid ? (
                  <Checkout
                    bookingId={currentBooking.id}
                    amount={event.ticketPrice}
                    seatLabel={seatLabel}
                    disabled={actionLoading}
                    onPaid={() => navigate(`/booking/${currentBooking.id}`, { state: { justPaid: true } })}
                  />
                ) : (
                  <button onClick={handleConfirmBooking} disabled={actionLoading} className="btn btn-primary btn-lg w-full">
                    {actionLoading ? "Confirming…" : <>Confirm and get ticket <ArrowRight className="w-4 h-4" /></>}
                  </button>
                )}
                <button onClick={handleCancelHold} disabled={actionLoading} className="btn btn-ghost w-full">
                  Release seat
                </button>
              </div>
            )}
          </aside>
        </div>
      )}
    </div>
  );
};

export default EventDetails;
