import React, { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { getEvents } from "../services/eventService";
import { getAdminAllUsers } from "../services/userService";
import { getAllBookings } from "../services/bookingService";
import { PageHeader, Stat, StatusBadge, EmptyState } from "../components/ui";
import { fmtDay, fmtPrice } from "../utils/format";
import { Plus, ScanLine, ArrowRight, CalendarDays } from "lucide-react";

const AdminDashboard = () => {
  const [events, setEvents] = useState([]);
  const [users, setUsers] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([getEvents().catch(() => []), getAdminAllUsers().catch(() => []), getAllBookings().catch(() => [])])
      .then(([e, u, b]) => {
        setEvents(Array.isArray(e) ? e : []);
        setUsers(Array.isArray(u) ? u : []);
        setBookings(Array.isArray(b) ? b : []);
      })
      .finally(() => setLoading(false));
  }, []);

  const upcoming = useMemo(
    () => events.filter((e) => e.status === "UPCOMING" && (!e.eventDate || new Date(e.eventDate) >= new Date())).sort((a, b) => new Date(a.eventDate || 0) - new Date(b.eventDate || 0)),
    [events]
  );
  const confirmed = bookings.filter((b) => b.status === "CONFIRMED");
  const checkedIn = confirmed.filter((b) => b.checkedInAt).length;
  // Test-mode revenue: successful payments that weren't refunded
  const paidBookings = bookings.filter((b) => b.paymentStatus === "SUCCESS");
  const revenue = paidBookings.reduce((sum, b) => sum + Number(b.amountPaid || 0), 0);
  const paidCount = paidBookings.length;
  const capacity = upcoming.reduce((s, e) => s + (e.capacity || 0), 0);
  const taken = upcoming.reduce((s, e) => s + ((e.capacity || 0) - (e.availableSeats ?? 0)), 0);
  const fill = capacity ? Math.round((taken / capacity) * 100) : 0;
  const recent = [...bookings].sort((a, b) => new Date(b.createdAt || 0) - new Date(a.createdAt || 0)).slice(0, 6);
  const v = (x) => (loading ? "–" : x);

  return (
    <div className="page">
      <PageHeader
        eyebrow="Admin"
        title="Overview"
        description="How your events are selling, at a glance."
        actions={
          <>
            <Link to="/admin/check-in" className="btn btn-secondary"><ScanLine className="w-4 h-4" /> Check-in</Link>
            <Link to="/admin/events/create" className="btn btn-primary"><Plus className="w-4 h-4" /> New event</Link>
          </>
        }
      />

      <div className="grid gap-4 grid-cols-2 lg:grid-cols-5 mb-10">
        <Stat label="Upcoming events" value={v(upcoming.length)} hint={loading ? " " : `${events.length} in total`} />
        <Stat label="Tickets sold" value={v(confirmed.length)} hint={loading ? " " : `${checkedIn} checked in`} />
        <Stat label="Revenue" value={v(fmtPrice(revenue) === "Free" ? "₹0" : fmtPrice(revenue))} hint={loading ? " " : `${paidCount} paid · test mode`} />
        <Stat label="Seats filled" value={v(`${fill}%`)} hint={loading ? " " : `${taken} of ${capacity} upcoming seats`} />
        <Stat label="Members" value={v(users.length)} hint={loading ? " " : `${users.filter((u) => u.role === "ADMIN").length} admins`} />
      </div>

      <div className="grid gap-6 lg:grid-cols-[1.3fr_1fr]">
        {/* Fill rate per upcoming event */}
        <section className="card p-6" aria-labelledby="sales-title">
          <div className="flex items-center justify-between mb-5">
            <h2 id="sales-title" className="text-lg font-bold">Upcoming events</h2>
            <Link to="/admin/events" className="link text-sm inline-flex items-center gap-1">Manage <ArrowRight className="w-4 h-4" /></Link>
          </div>
          {loading ? (
            <div className="space-y-4" aria-hidden="true">{[0, 1, 2, 3].map((i) => <div key={i} className="h-10 rounded bg-surface-2 animate-pulse" />)}</div>
          ) : upcoming.length === 0 ? (
            <EmptyState icon={CalendarDays} title="No upcoming events" action={<Link to="/admin/events/create" className="btn btn-primary">Create one</Link>} />
          ) : (
            <ul className="space-y-4">
              {upcoming.slice(0, 7).map((e) => {
                const sold = (e.capacity || 0) - (e.availableSeats ?? 0);
                const pct = e.capacity ? Math.round((sold / e.capacity) * 100) : 0;
                return (
                  <li key={e.id}>
                    <Link to={`/admin/events/edit/${e.id}`} className="block group">
                      <div className="flex items-baseline justify-between gap-3 text-sm">
                        <span className="font-semibold truncate group-hover:text-accent">{e.name}</span>
                        <span className="text-muted tabular-nums shrink-0">{sold}/{e.capacity} · {fmtDay(e.eventDate)}</span>
                      </div>
                      <div className="mt-1.5 h-2.5 rounded-full bg-surface-2 overflow-hidden" role="progressbar" aria-valuenow={pct} aria-valuemin={0} aria-valuemax={100} aria-label={`${e.name} ${pct}% sold`}>
                        <div className="h-full rounded-full bg-accent" style={{ width: `${Math.max(pct, 2)}%` }} />
                      </div>
                    </Link>
                  </li>
                );
              })}
            </ul>
          )}
        </section>

        {/* Recent bookings */}
        <section className="card p-6" aria-labelledby="recent-title">
          <h2 id="recent-title" className="text-lg font-bold mb-4">Latest bookings</h2>
          {loading ? (
            <div className="space-y-3" aria-hidden="true">{[0, 1, 2, 3].map((i) => <div key={i} className="h-10 rounded bg-surface-2 animate-pulse" />)}</div>
          ) : recent.length === 0 ? (
            <p className="text-sm text-muted">No bookings yet.</p>
          ) : (
            <ul className="divide-y divide-line-soft">
              {recent.map((b) => (
                <li key={b.id} className="py-3 flex items-center gap-3">
                  <span className="seat seat-picked !w-10 !h-10 shrink-0">{b.seatNumber}</span>
                  <div className="min-w-0 flex-1">
                    <p className="text-sm font-semibold truncate">{b.eventName}</p>
                    <p className="text-xs text-muted">User #{b.userId} · {new Date(b.createdAt).toLocaleDateString(undefined, { day: "numeric", month: "short" })}</p>
                  </div>
                  <StatusBadge status={b.status} />
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
    </div>
  );
};

export default AdminDashboard;
