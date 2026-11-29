import React, { useEffect, useMemo, useState } from "react";
import { getEvents } from "../services/eventService";
import EventCard from "../components/EventCard";
import ErrorMessage from "../components/ErrorMessage";
import { EmptyState, PageHeader } from "../components/ui";
import { Search, SearchX, X } from "lucide-react";

const VIEWS = [
  { key: "upcoming", label: "Upcoming" },
  { key: "available", label: "Seats left" },
  { key: "past", label: "Past" },
  { key: "all", label: "All" },
];
const SORTS = {
  soonest: { label: "Soonest first", fn: (a, b) => new Date(a.eventDate || 0) - new Date(b.eventDate || 0) },
  latest: { label: "Latest first", fn: (a, b) => new Date(b.eventDate || 0) - new Date(a.eventDate || 0) },
  seats: { label: "Most seats left", fn: (a, b) => (b.availableSeats || 0) - (a.availableSeats || 0) },
};

const isPast = (e) => e.status === "COMPLETED" || (e.eventDate && new Date(e.eventDate) < new Date());

const Events = () => {
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [query, setQuery] = useState("");
  const [view, setView] = useState("upcoming");
  const [sort, setSort] = useState("soonest");

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await getEvents();
      setEvents(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error("Failed to fetch events", err);
      setError("We couldn't reach the events service.");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const visible = useMemo(() => {
    const q = query.trim().toLowerCase();
    return events
      .filter((e) => {
        if (q && ![e.name, e.venue, e.description].some((f) => f?.toLowerCase().includes(q))) return false;
        if (view === "upcoming") return e.status !== "CANCELLED" && !isPast(e);
        if (view === "available") return e.status === "UPCOMING" && !isPast(e) && e.availableSeats > 0;
        if (view === "past") return isPast(e);
        return true;
      })
      .sort(SORTS[sort].fn);
  }, [events, query, view, sort]);

  const reset = () => {
    setQuery("");
    setView("all");
  };

  return (
    <div className="page">
      <PageHeader eyebrow="Discover" title="Events" description="Find something to go to, then pick your seat." />

      {/* Toolbar */}
      <div className="card-flat p-3 sm:p-4 mb-6 flex flex-col lg:flex-row gap-3 lg:items-center">
        <div className="relative flex-1">
          <Search className="w-4 h-4 text-faint absolute left-3.5 top-1/2 -translate-y-1/2" aria-hidden="true" />
          <label htmlFor="event-search" className="sr-only">Search events</label>
          <input
            id="event-search"
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search by event, venue or keyword"
            className="input pl-10 pr-10"
          />
          {query && (
            <button onClick={() => setQuery("")} className="absolute right-2 top-1/2 -translate-y-1/2 icon-btn w-7 h-7" aria-label="Clear search">
              <X className="w-4 h-4" />
            </button>
          )}
        </div>

        <div className="flex flex-col sm:flex-row gap-3">
          <div role="tablist" aria-label="Filter events" className="flex gap-1 p-1 rounded-[var(--radius)] bg-surface-2 overflow-x-auto">
            {VIEWS.map((v) => (
              <button
                key={v.key}
                role="tab"
                aria-selected={view === v.key}
                onClick={() => setView(v.key)}
                className={`px-3 py-1.5 rounded-[calc(var(--radius)-3px)] text-sm font-semibold whitespace-nowrap transition-colors ${
                  view === v.key ? "bg-surface text-fg border-[length:var(--border-w)] border-line" : "text-muted hover:text-fg border-[length:var(--border-w)] border-transparent"
                }`}
              >
                {v.label}
              </button>
            ))}
          </div>
          <label htmlFor="event-sort" className="sr-only">Sort events</label>
          <select id="event-sort" value={sort} onChange={(e) => setSort(e.target.value)} className="input sm:w-48">
            {Object.entries(SORTS).map(([k, s]) => <option key={k} value={k}>{s.label}</option>)}
          </select>
        </div>
      </div>

      {loading ? (
        <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3" aria-hidden="true">
          {[0, 1, 2, 3, 4, 5].map((i) => <div key={i} className="card h-48 animate-pulse" />)}
        </div>
      ) : error ? (
        <ErrorMessage message={error} onRetry={load} />
      ) : visible.length > 0 ? (
        <>
          <p className="text-sm text-muted mb-4" aria-live="polite">
            {visible.length} {visible.length === 1 ? "event" : "events"}
          </p>
          <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {visible.map((e) => <EventCard key={e.id} event={e} />)}
          </div>
        </>
      ) : (
        <EmptyState
          icon={SearchX}
          title="No events match"
          body={query ? `Nothing found for "${query}". Try another word or show all events.` : "There are no events in this view."}
          action={<button onClick={reset} className="btn btn-secondary">Show all events</button>}
        />
      )}
    </div>
  );
};

export default Events;
