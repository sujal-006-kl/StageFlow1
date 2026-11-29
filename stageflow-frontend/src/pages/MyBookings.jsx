import React, { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { getUserBookings, cancelBooking } from "../services/bookingService";
import { getErrorMessage } from "../services/api";
import BookingCard from "../components/BookingCard";
import ErrorMessage from "../components/ErrorMessage";
import { EmptyState, PageHeader } from "../components/ui";
import { Ticket, Search, CheckCircle2 } from "lucide-react";

const TABS = [
  { key: "active", label: "Active", match: (b) => b.status === "CONFIRMED" || b.status === "PENDING" },
  { key: "past", label: "Cancelled and expired", match: (b) => b.status === "CANCELLED" || b.status === "EXPIRED" },
  { key: "all", label: "All", match: () => true },
];

const MyBookings = () => {
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [tab, setTab] = useState("active");
  const [notice, setNotice] = useState("");

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await getUserBookings();
      setBookings(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(getErrorMessage(err, "We couldn't load your tickets."));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleCancel = async (bookingId) => {
    if (!window.confirm("Cancel this booking? Your seat will be released.")) return;
    try {
      await cancelBooking(bookingId);
      setNotice(`Booking #${bookingId} cancelled. The seat is free for others now.`);
      load();
    } catch (err) {
      alert(getErrorMessage(err, "Couldn't cancel the booking. Try again."));
    }
  };

  const sorted = useMemo(() => [...bookings].sort((a, b) => new Date(b.createdAt || 0) - new Date(a.createdAt || 0)), [bookings]);
  const current = TABS.find((t) => t.key === tab);
  const visible = sorted.filter(current.match);

  return (
    <div className="page">
      <PageHeader
        eyebrow="Your account"
        title="My tickets"
        description="Open a confirmed booking to show its QR code at the entrance."
        actions={<Link to="/events" className="btn btn-primary"><Search className="w-4 h-4" /> Find events</Link>}
      />

      {notice && (
        <div className="alert alert-success mb-6" role="status">
          <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" /> {notice}
        </div>
      )}

      <div role="tablist" aria-label="Filter tickets" className="flex gap-1 p-1 mb-6 rounded-[var(--radius)] bg-surface-2 w-fit max-w-full overflow-x-auto">
        {TABS.map((t) => {
          const count = sorted.filter(t.match).length;
          return (
            <button
              key={t.key}
              role="tab"
              aria-selected={tab === t.key}
              onClick={() => setTab(t.key)}
              className={`px-3 py-1.5 rounded-[calc(var(--radius)-3px)] text-sm font-semibold whitespace-nowrap border-[length:var(--border-w)] ${
                tab === t.key ? "bg-surface text-fg border-line" : "text-muted hover:text-fg border-transparent"
              }`}
            >
              {t.label} <span className="text-faint tabular-nums">{count}</span>
            </button>
          );
        })}
      </div>

      {loading ? (
        <div className="grid gap-5 md:grid-cols-2" aria-hidden="true">
          {[0, 1, 2, 3].map((i) => <div key={i} className="card h-40 animate-pulse" />)}
        </div>
      ) : error ? (
        <ErrorMessage message={error} onRetry={load} />
      ) : visible.length > 0 ? (
        <div className="grid gap-5 md:grid-cols-2">
          {visible.map((b) => <BookingCard key={b.id} booking={b} onCancel={handleCancel} />)}
        </div>
      ) : (
        <EmptyState
          icon={Ticket}
          title={tab === "active" ? "No active tickets" : "Nothing here"}
          body={tab === "active" ? "When you book a seat, your ticket shows up here." : "Cancelled and expired bookings will be listed here."}
          action={<Link to="/events" className="btn btn-primary">Browse events</Link>}
        />
      )}
    </div>
  );
};

export default MyBookings;
