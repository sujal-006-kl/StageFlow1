import React, { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { getUserBookings } from "../services/bookingService";
import { getEvents } from "../services/eventService";
import { updateMe } from "../services/userService";
import { getErrorMessage } from "../services/api";
import EventCard from "../components/EventCard";
import { Stat, EmptyState } from "../components/ui";
import { fmtDateTime } from "../utils/format";
import { ArrowRight, QrCode, CalendarDays, CheckCircle2 } from "lucide-react";

const UserDashboard = () => {
  const { user, updateUser } = useAuth();
  const [bookings, setBookings] = useState([]);
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    Promise.all([getUserBookings().catch(() => []), getEvents().catch(() => [])])
      .then(([b, e]) => {
        setBookings(Array.isArray(b) ? b : []);
        setEvents(Array.isArray(e) ? e : []);
      })
      .finally(() => setLoading(false));
  }, []);

  const eventsById = useMemo(() => Object.fromEntries(events.map((e) => [e.id, e])), [events]);
  const confirmed = bookings.filter((b) => b.status === "CONFIRMED");
  const pending = bookings.filter((b) => b.status === "PENDING");

  // The user's next confirmed ticket, by event date
  const nextTicket = confirmed
    .map((b) => ({ ...b, event: eventsById[b.eventId] }))
    .filter((b) => b.event?.eventDate && new Date(b.event.eventDate) >= new Date())
    .sort((a, b) => new Date(a.event.eventDate) - new Date(b.event.eventDate))[0];

  const bookedEventIds = new Set(bookings.filter((b) => b.status !== "CANCELLED" && b.status !== "EXPIRED").map((b) => b.eventId));
  const suggestions = events
    .filter((e) => e.status === "UPCOMING" && e.availableSeats > 0 && !bookedEventIds.has(e.id) && (!e.eventDate || new Date(e.eventDate) >= new Date()))
    .sort((a, b) => new Date(a.eventDate || 0) - new Date(b.eventDate || 0))
    .slice(0, 3);

  const firstName = (user?.name || "there").split(" ")[0];

  return (
    <div className="page space-y-10">
      <div>
        <p className="eyebrow">Dashboard</p>
        <h1 className="display text-4xl sm:text-5xl mt-1">Hey, {firstName}</h1>
      </div>

      <div className="grid gap-6 lg:grid-cols-[1.4fr_1fr]">
        {/* Next ticket */}
        {loading ? (
          <div className="card h-52 animate-pulse" aria-hidden="true" />
        ) : nextTicket ? (
          <Link to={`/booking/${nextTicket.id}`} className="card card-hover flex overflow-hidden group">
            <div className="flex-1 p-6 space-y-3 min-w-0">
              <span className="badge badge-success"><CheckCircle2 className="w-3.5 h-3.5" /> Your next event</span>
              <h2 className="display text-3xl leading-tight break-words group-hover:text-accent transition-colors">{nextTicket.event.name}</h2>
              <p className="text-sm text-muted flex items-center gap-2"><CalendarDays className="w-4 h-4" /> {fmtDateTime(nextTicket.event.eventDate)}</p>
              <span className="btn btn-primary btn-sm"><QrCode className="w-4 h-4" /> Show ticket</span>
            </div>
            <div className="ticket-perf w-28 shrink-0 bg-highlight text-on-highlight flex flex-col items-center justify-center">
              <span className="text-[10px] font-bold uppercase tracking-wider">Seat</span>
              <span className="display text-4xl tabular-nums">{nextTicket.seatNumber}</span>
            </div>
          </Link>
        ) : (
          <EmptyState
            icon={QrCode}
            title="No upcoming tickets"
            body="Book a seat and your next ticket will show up right here."
            action={<Link to="/events" className="btn btn-primary">Find events</Link>}
          />
        )}

        <div className="grid grid-cols-2 gap-4 content-start">
          <Stat label="Confirmed" value={loading ? "–" : confirmed.length} hint="Tickets ready to scan" />
          <Stat label="On hold" value={loading ? "–" : pending.length} hint={pending.length ? "Confirm before they expire" : "Nothing waiting"} />
          <Link to="/my-bookings" className="col-span-2 btn btn-secondary justify-between">
            All my tickets <ArrowRight className="w-4 h-4" />
          </Link>
        </div>
      </div>

      {suggestions.length > 0 && (
        <section>
          <div className="flex items-end justify-between gap-4 mb-4">
            <h2 className="text-2xl font-bold">You might like</h2>
            <Link to="/events" className="link text-sm">All events</Link>
          </div>
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {suggestions.map((e) => <EventCard key={e.id} event={e} />)}
          </div>
        </section>
      )}

      <ProfileCard user={user} onSaved={updateUser} />
    </div>
  );
};

// Edit name / password (PUT /api/users/me)
const ProfileCard = ({ user, onSaved }) => {
  const [name, setName] = useState(user?.name || "");
  const [password, setPassword] = useState("");
  const [saving, setSaving] = useState(false);
  const [msg, setMsg] = useState(null);

  const submit = async (e) => {
    e.preventDefault();
    if (password && password.length < 6) {
      setMsg({ type: "danger", text: "Use at least 6 characters for the new password." });
      return;
    }
    setSaving(true);
    setMsg(null);
    try {
      const updated = await updateMe({ name: name.trim() || undefined, password: password || undefined });
      onSaved({ name: updated.name });
      setPassword("");
      setMsg({ type: "success", text: "Profile saved." });
    } catch (err) {
      setMsg({ type: "danger", text: getErrorMessage(err, "Couldn't save your profile.") });
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="card p-6 grid gap-6 md:grid-cols-[1fr_2fr]" aria-labelledby="profile-title">
      <div>
        <h2 id="profile-title" className="text-xl font-bold">Your profile</h2>
        <p className="text-sm text-muted mt-1">{user?.email}</p>
      </div>
      <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2" noValidate>
        <div>
          <label htmlFor="profile-name" className="label">Name</label>
          <input id="profile-name" className="input" value={name} onChange={(e) => setName(e.target.value)} autoComplete="name" />
        </div>
        <div>
          <label htmlFor="profile-password" className="label">New password</label>
          <input
            id="profile-password"
            type="password"
            className="input"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            placeholder="Leave blank to keep current"
            autoComplete="new-password"
          />
        </div>
        <div className="sm:col-span-2 flex flex-wrap items-center gap-3">
          <button type="submit" disabled={saving} className="btn btn-primary">{saving ? "Saving…" : "Save changes"}</button>
          {msg && <span className={`text-sm ${msg.type === "success" ? "text-success" : "text-danger"}`} role="status">{msg.text}</span>}
        </div>
      </form>
    </section>
  );
};

export default UserDashboard;
