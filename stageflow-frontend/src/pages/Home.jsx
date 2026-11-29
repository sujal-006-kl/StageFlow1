import React, { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { getEvents } from "../services/eventService";
import EventCard from "../components/EventCard";
import { EmptyState } from "../components/ui";
import { fmtDateTime } from "../utils/format";
import { ArrowRight, Search, Armchair, QrCode, CalendarDays, MapPin } from "lucide-react";

const byDateAsc = (a, b) => new Date(a.eventDate || 0) - new Date(b.eventDate || 0);

const Home = () => {
  const { isAuthenticated, isAdmin } = useAuth();
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    getEvents()
      .then((data) => setEvents(Array.isArray(data) ? data : []))
      .catch((err) => console.error("Failed to load events", err))
      .finally(() => setLoading(false));
  }, []);

  // Upcoming, bookable events, soonest first
  const upcoming = useMemo(
    () => events.filter((e) => e.status === "UPCOMING" && (!e.eventDate || new Date(e.eventDate) >= new Date())).sort(byDateAsc),
    [events]
  );
  const next = upcoming.find((e) => e.availableSeats > 0) || upcoming[0];
  const seatsOpen = upcoming.reduce((sum, e) => sum + (e.availableSeats || 0), 0);

  return (
    <div>
      {/* Hero */}
      <section className="border-b-[length:var(--border-w)] border-line">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-14 md:py-20 grid gap-10 lg:grid-cols-[1.2fr_1fr] items-center">
          <div className="space-y-6">
            <span className="badge badge-highlight">Live seat maps · Instant QR tickets</span>
            <h1 className="display text-5xl sm:text-6xl lg:text-7xl">
              Your seat.<br />
              Your night.<br />
              <span className="text-accent">One tap away.</span>
            </h1>
            <p className="text-lg text-muted max-w-xl">
              Browse fests, concerts and talks, pick the exact seat you want, and get a ticket you can scan at the door.
            </p>
            <div className="flex flex-col sm:flex-row gap-3">
              <Link to="/events" className="btn btn-primary btn-lg">
                <Search className="w-5 h-5" /> Find events
              </Link>
              {isAuthenticated ? (
                <Link to={isAdmin ? "/admin" : "/my-bookings"} className="btn btn-secondary btn-lg">
                  {isAdmin ? "Open admin" : "My tickets"}
                </Link>
              ) : (
                <Link to="/register" className="btn btn-secondary btn-lg">Create free account</Link>
              )}
            </div>
            {!loading && upcoming.length > 0 && (
              <dl className="flex gap-8 pt-2">
                <div>
                  <dt className="eyebrow">Upcoming</dt>
                  <dd className="display text-3xl tabular-nums">{upcoming.length}</dd>
                </div>
                <div>
                  <dt className="eyebrow">Seats open</dt>
                  <dd className="display text-3xl tabular-nums">{seatsOpen.toLocaleString()}</dd>
                </div>
              </dl>
            )}
          </div>

          {/* "Next up" ticket */}
          <div className="relative">
            {loading ? (
              <div className="card h-64 animate-pulse" aria-hidden="true" />
            ) : next ? (
              <Link to={`/events/${next.id}`} className="card card-hover flex overflow-hidden group" aria-label={`Next up: ${next.name}`}>
                <div className="flex-1 p-6 space-y-4 min-w-0">
                  <span className="eyebrow">Next up</span>
                  <h2 className="display text-3xl leading-tight group-hover:text-accent transition-colors">{next.name}</h2>
                  <div className="space-y-1.5 text-sm text-muted">
                    <p className="flex items-center gap-2"><CalendarDays className="w-4 h-4 shrink-0" />{fmtDateTime(next.eventDate)}</p>
                    <p className="flex items-center gap-2 min-w-0"><MapPin className="w-4 h-4 shrink-0" /><span className="truncate">{next.venue}</span></p>
                  </div>
                  <span className="btn btn-primary btn-sm">Pick a seat <ArrowRight className="w-4 h-4" /></span>
                </div>
                <div className="ticket-perf w-28 shrink-0 bg-highlight text-on-highlight flex flex-col items-center justify-center p-3 text-center">
                  <span className="text-[10px] font-bold uppercase tracking-wider">Left</span>
                  <span className="display text-4xl tabular-nums">{next.availableSeats}</span>
                  <span className="text-[10px] font-bold uppercase tracking-wider">of {next.capacity}</span>
                </div>
              </Link>
            ) : (
              <EmptyState icon={CalendarDays} title="No events scheduled" body="New events will show up here as soon as they're announced." />
            )}
          </div>
        </div>
      </section>

      {/* Upcoming events */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-14">
        <div className="flex items-end justify-between gap-4 mb-6">
          <div>
            <p className="eyebrow">This season</p>
            <h2 className="display text-3xl sm:text-4xl mt-1">Coming up</h2>
          </div>
          <Link to="/events" className="link text-sm inline-flex items-center gap-1">
            See all <ArrowRight className="w-4 h-4" />
          </Link>
        </div>
        {loading ? (
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3" aria-hidden="true">
            {[0, 1, 2].map((i) => <div key={i} className="card h-48 animate-pulse" />)}
          </div>
        ) : upcoming.length > 0 ? (
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {upcoming.slice(0, 6).map((e) => <EventCard key={e.id} event={e} />)}
          </div>
        ) : (
          <EmptyState icon={CalendarDays} title="Nothing on the calendar yet" body="Check back soon." />
        )}
      </section>

      {/* How it works */}
      <section className="border-t-[length:var(--border-w)] border-line bg-surface-2">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-14">
          <h2 className="display text-3xl sm:text-4xl mb-8">How it works</h2>
          <ol className="grid gap-5 md:grid-cols-3">
            {[
              { Icon: Search, title: "Pick an event", body: "Search by name or venue and see how many seats are left before you click." },
              { Icon: Armchair, title: "Choose your seat", body: "Tap a seat on the live map, or let us pick the best one. It's held for you for 5 minutes." },
              { Icon: QrCode, title: "Show your QR", body: "Confirm and get a signed QR ticket. Staff scan it once at the entrance." },
            ].map(({ Icon, title, body }, i) => (
              <li key={title} className="card p-6 space-y-3">
                <div className="flex items-center justify-between">
                  <span className="w-11 h-11 rounded-[var(--radius)] bg-accent text-on-accent flex items-center justify-center">
                    <Icon className="w-5 h-5" />
                  </span>
                  <span className="display text-4xl text-faint tabular-nums">0{i + 1}</span>
                </div>
                <h3 className="text-lg font-bold">{title}</h3>
                <p className="text-sm text-muted">{body}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>
    </div>
  );
};

export default Home;
