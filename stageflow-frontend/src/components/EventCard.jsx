import React from "react";
import { Link } from "react-router-dom";
import { MapPin, Clock, ArrowUpRight } from "lucide-react";
import { fmtTime, availability, fmtPrice } from "../utils/format";

const EventCard = ({ event }) => {
  const { id, name, description, venue, eventDate, capacity = 0, availableSeats = 0, status = "UPCOMING" } = event;
  const d = eventDate ? new Date(eventDate) : null;
  const avail = availability(availableSeats, capacity);
  const ended = status === "COMPLETED" || (d && d < new Date());
  const closed = status === "CANCELLED" || ended;
  const closedLabel = status === "CANCELLED" ? "Cancelled" : "Ended";

  return (
    <Link
      to={`/events/${id}`}
      className={`card card-hover group flex flex-col overflow-hidden focus-visible:outline-offset-4 ${closed ? "opacity-70" : ""}`}
    >
      <div className="flex items-stretch gap-4 p-5">
        {/* Calendar block */}
        <div className="shrink-0 w-16 rounded-[var(--radius)] bg-chip text-on-chip flex flex-col items-center justify-center py-2">
          <span className="text-[11px] font-bold uppercase tracking-wider">
            {d ? d.toLocaleDateString(undefined, { month: "short" }) : "TBA"}
          </span>
          <span className="display text-3xl leading-none tabular-nums">{d ? d.getDate() : "–"}</span>
          <span className="text-[10px] font-semibold uppercase">
            {d ? d.toLocaleDateString(undefined, { weekday: "short" }) : ""}
          </span>
        </div>

        <div className="min-w-0 flex-1 space-y-1.5">
          <div className="flex items-start justify-between gap-2">
            <h3 className="font-bold text-lg leading-snug line-clamp-2 group-hover:text-accent transition-colors">{name}</h3>
            <ArrowUpRight className="w-5 h-5 shrink-0 text-faint group-hover:text-accent transition-colors" aria-hidden="true" />
          </div>
          <p className="text-sm text-muted flex items-center gap-1.5 min-w-0">
            <MapPin className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
            <span className="truncate">{venue || "Venue TBA"}</span>
          </p>
          {d && (
            <p className="text-sm text-muted flex items-center gap-1.5">
              <Clock className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
              {fmtTime(eventDate)}
            </p>
          )}
        </div>
      </div>

      {description && <p className="px-5 -mt-1 pb-4 text-sm text-muted line-clamp-2">{description}</p>}

      <div className="mt-auto flex items-center justify-between gap-2 px-5 py-3 border-t border-line-soft">
        {closed ? (
          <span className={`badge ${status === "CANCELLED" ? "badge-danger" : ""}`}>{closedLabel}</span>
        ) : (
          <span className={`badge ${avail.cls}`}>{avail.text}</span>
        )}
        <span className="text-sm font-semibold tabular-nums">{fmtPrice(event.ticketPrice)}</span>
      </div>
    </Link>
  );
};

export default EventCard;
