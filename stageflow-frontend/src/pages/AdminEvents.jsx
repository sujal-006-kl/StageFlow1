import React, { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { getEvents, deleteEvent } from "../services/eventService";
import { getErrorMessage } from "../services/api";
import ErrorMessage from "../components/ErrorMessage";
import { PageHeader, EmptyState, EventStatusBadge } from "../components/ui";
import { fmtDay, fmtTime } from "../utils/format";
import { Plus, Pencil, Trash2, ExternalLink, Search, CalendarDays, CheckCircle2 } from "lucide-react";

const FILTERS = ["ALL", "UPCOMING", "ONGOING", "COMPLETED", "CANCELLED"];

const FillBar = ({ e }) => {
  const sold = (e.capacity || 0) - (e.availableSeats ?? 0);
  const pct = e.capacity ? Math.round((sold / e.capacity) * 100) : 0;
  return (
    <div className="min-w-[7rem]">
      <div className="text-xs text-muted tabular-nums mb-1">{sold}/{e.capacity} sold</div>
      <div className="h-2 rounded-full bg-surface-2 overflow-hidden">
        <div className="h-full bg-accent rounded-full" style={{ width: `${pct}%` }} />
      </div>
    </div>
  );
};

const Actions = ({ e, onDelete }) => (
  <div className="flex items-center gap-1 justify-end">
    <Link to={`/events/${e.id}`} className="icon-btn" aria-label={`View ${e.name}`} title="View public page"><ExternalLink className="w-4 h-4" /></Link>
    <Link to={`/admin/events/edit/${e.id}`} className="icon-btn" aria-label={`Edit ${e.name}`} title="Edit"><Pencil className="w-4 h-4" /></Link>
    <button onClick={() => onDelete(e)} className="icon-btn hover:!text-danger" aria-label={`Delete ${e.name}`} title="Delete"><Trash2 className="w-4 h-4" /></button>
  </div>
);

const AdminEvents = () => {
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState("ALL");
  const [notice, setNotice] = useState("");

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await getEvents();
      setEvents(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(getErrorMessage(err, "We couldn't load your events."));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleDelete = async (e) => {
    const sold = (e.capacity || 0) - (e.availableSeats ?? 0);
    const warn = sold > 0 ? `\n\n${sold} seat(s) are booked or on hold for this event.` : "";
    if (!window.confirm(`Delete "${e.name}"? This can't be undone.${warn}`)) return;
    try {
      await deleteEvent(e.id);
      setNotice(`"${e.name}" was deleted.`);
      load();
    } catch (err) {
      alert(getErrorMessage(err, "Couldn't delete the event."));
    }
  };

  const visible = useMemo(() => {
    const q = query.trim().toLowerCase();
    return events
      .filter((e) => (filter === "ALL" || e.status === filter) && (!q || [e.name, e.venue].some((f) => f?.toLowerCase().includes(q))))
      .sort((a, b) => new Date(a.eventDate || 0) - new Date(b.eventDate || 0));
  }, [events, query, filter]);

  return (
    <div className="page">
      <PageHeader
        eyebrow="Admin"
        title="Events"
        description="Create, edit and remove events. Seats are generated from each event's capacity."
        actions={<Link to="/admin/events/create" className="btn btn-primary"><Plus className="w-4 h-4" /> New event</Link>}
      />

      {notice && <div className="alert alert-success mb-5" role="status"><CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" /> {notice}</div>}

      <div className="flex flex-col md:flex-row gap-3 mb-5">
        <div className="relative flex-1 max-w-md">
          <Search className="w-4 h-4 text-faint absolute left-3.5 top-1/2 -translate-y-1/2" aria-hidden="true" />
          <label htmlFor="admin-event-search" className="sr-only">Search events</label>
          <input id="admin-event-search" type="search" className="input pl-10" value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search by name or venue" />
        </div>
        <label htmlFor="admin-event-status" className="sr-only">Status</label>
        <select id="admin-event-status" className="input md:w-48" value={filter} onChange={(e) => setFilter(e.target.value)}>
          {FILTERS.map((f) => <option key={f} value={f}>{f === "ALL" ? "All statuses" : f.charAt(0) + f.slice(1).toLowerCase()}</option>)}
        </select>
      </div>

      {loading ? (
        <div className="card h-72 animate-pulse" aria-hidden="true" />
      ) : error ? (
        <ErrorMessage message={error} onRetry={load} />
      ) : visible.length === 0 ? (
        <EmptyState
          icon={CalendarDays}
          title={events.length ? "No events match" : "No events yet"}
          body={events.length ? "Try a different search or status." : "Create your first event and its seat map is generated automatically."}
          action={<Link to="/admin/events/create" className="btn btn-primary"><Plus className="w-4 h-4" /> New event</Link>}
        />
      ) : (
        <>
          {/* Table on larger screens */}
          <div className="card overflow-hidden hidden md:block">
            <table className="table">
              <thead>
                <tr><th>Event</th><th>When</th><th>Status</th><th>Sales</th><th className="text-right"><span className="sr-only">Actions</span></th></tr>
              </thead>
              <tbody>
                {visible.map((e) => (
                  <tr key={e.id}>
                    <td className="max-w-xs">
                      <div className="font-semibold truncate">{e.name}</div>
                      <div className="text-xs text-muted truncate">{e.venue}</div>
                    </td>
                    <td className="whitespace-nowrap">
                      <div>{fmtDay(e.eventDate)}</div>
                      <div className="text-xs text-muted">{fmtTime(e.eventDate)}</div>
                    </td>
                    <td><EventStatusBadge status={e.status} eventDate={e.eventDate} /></td>
                    <td><FillBar e={e} /></td>
                    <td><Actions e={e} onDelete={handleDelete} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Cards on phones */}
          <ul className="md:hidden space-y-3">
            {visible.map((e) => (
              <li key={e.id} className="card-flat p-4 space-y-3">
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0">
                    <div className="font-semibold">{e.name}</div>
                    <div className="text-xs text-muted">{fmtDay(e.eventDate)} · {fmtTime(e.eventDate)} · {e.venue}</div>
                  </div>
                  <EventStatusBadge status={e.status} eventDate={e.eventDate} />
                </div>
                <div className="flex items-end justify-between gap-3">
                  <FillBar e={e} />
                  <Actions e={e} onDelete={handleDelete} />
                </div>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
};

export default AdminEvents;
