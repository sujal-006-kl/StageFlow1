import React, { useState } from "react";
import { AlertCircle } from "lucide-react";

const STATUSES = ["UPCOMING", "ONGOING", "COMPLETED", "CANCELLED"];
const SEATS_PER_ROW = 10;

const rowName = (i) => {
  let s = "";
  for (let r = i; r >= 0; r = Math.floor(r / 26) - 1) s = String.fromCharCode(65 + (r % 26)) + s;
  return s;
};

// Shows how the automatic seat allocation will lay out the given capacity.
const SeatPreview = ({ capacity }) => {
  const n = Math.max(0, Math.min(Number(capacity) || 0, 10000));
  const rows = Math.ceil(n / SEATS_PER_ROW);
  const shown = Math.min(rows, 6);
  return (
    <div className="rounded-[var(--radius)] bg-surface-2 p-4 space-y-3">
      <p className="text-sm">
        <span className="font-semibold">{n} seats</span>
        <span className="text-muted"> · {rows} {rows === 1 ? "row" : "rows"} ({rowName(0)}{rows > 1 ? `–${rowName(rows - 1)}` : ""}), {SEATS_PER_ROW} per row</span>
      </p>
      {n > 0 && (
        <div className="space-y-1 w-max mx-auto" aria-hidden="true">
          <div className="h-1.5 w-2/3 mx-auto rounded-full bg-highlight mb-2" />
          {Array.from({ length: shown }).map((_, r) => {
            const inRow = Math.min(SEATS_PER_ROW, n - r * SEATS_PER_ROW);
            return (
              <div key={r} className="flex items-center gap-1">
                <span className="w-5 text-[10px] text-faint text-right">{rowName(r)}</span>
                {Array.from({ length: inRow }).map((__, c) => (
                  <span key={c} className="w-3.5 h-3.5 rounded-[3px] bg-surface border-[length:var(--border-w)] border-line-soft" />
                ))}
                <span className="w-5" />
              </div>
            );
          })}
          {rows > shown && <p className="text-center text-xs text-faint pt-1">+ {rows - shown} more rows</p>}
        </div>
      )}
    </div>
  );
};

/**
 * Create / edit form. `initial` holds the starting values; `onSubmit(values)` returns a promise.
 * `minCapacity` stops an edit from going below seats already sold.
 */
const EventForm = ({ initial, onSubmit, submitLabel, submittingLabel, showStatus = false, minCapacity = 1, cancelTo }) => {
  const [form, setForm] = useState(initial);
  const [errors, setErrors] = useState({});
  const [submitError, setSubmitError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const set = (e) => {
    const { name, value } = e.target;
    setForm((f) => ({ ...f, [name]: name === "capacity" ? (value === "" ? "" : Number(value)) : value }));
    setErrors((er) => ({ ...er, [name]: undefined }));
  };

  const validate = () => {
    const er = {};
    if (!form.name.trim()) er.name = "Give the event a name.";
    if (!form.venue.trim()) er.venue = "Add where it happens.";
    if (!form.eventDate) er.eventDate = "Pick a date and time.";
    if (!form.capacity || form.capacity < 1) er.capacity = "Capacity must be at least 1.";
    else if (form.capacity < minCapacity) er.capacity = `At least ${minCapacity}: that many seats are already booked or held.`;
    else if (form.capacity > 10000) er.capacity = "Keep it to 10,000 seats or fewer.";
    const price = form.ticketPrice === "" || form.ticketPrice == null ? 0 : Number(form.ticketPrice);
    if (Number.isNaN(price) || price < 0) er.ticketPrice = "Enter 0 for free, or a positive amount.";
    else if (price > 100000) er.ticketPrice = "Keep it to ₹1,00,000 or less.";
    else if (Math.round(price * 100) !== price * 100) er.ticketPrice = "Use at most 2 decimals.";
    setErrors(er);
    return Object.keys(er).length === 0;
  };

  const submit = async (e) => {
    e.preventDefault();
    if (!validate()) return;
    setSubmitting(true);
    setSubmitError("");
    try {
      // Send the time exactly as entered (venue local time)
      const eventDate = form.eventDate.length === 16 ? `${form.eventDate}:00` : form.eventDate;
      const ticketPrice = form.ticketPrice === "" || form.ticketPrice == null ? 0 : Number(form.ticketPrice);
      await onSubmit({ ...form, name: form.name.trim(), venue: form.venue.trim(), eventDate, ticketPrice });
    } catch (err) {
      setSubmitError(err?.message || "Couldn't save the event.");
      setSubmitting(false);
    }
  };

  const Field = ({ name, label, hint, children }) => (
    <div>
      <label htmlFor={`ev-${name}`} className="label">{label}</label>
      {children}
      {errors[name] ? (
        <p id={`ev-${name}-err`} className="text-xs text-danger mt-1.5">{errors[name]}</p>
      ) : hint ? (
        <p className="hint">{hint}</p>
      ) : null}
    </div>
  );
  const aria = (name) => ({ id: `ev-${name}`, name, "aria-invalid": Boolean(errors[name]), "aria-describedby": errors[name] ? `ev-${name}-err` : undefined });

  return (
    <form onSubmit={submit} noValidate className="grid gap-6 lg:grid-cols-[1.4fr_1fr] items-start">
      <div className="card p-6 space-y-5">
        {submitError && (
          <div className="alert alert-danger" role="alert"><AlertCircle className="w-4 h-4 shrink-0 mt-0.5" /> {submitError}</div>
        )}
        {Field({ name: "name", label: "Event name", children: <input className="input" {...aria("name")} value={form.name} onChange={set} placeholder="College Fest Night 2027" /> })}
        {Field({
          name: "description",
          label: "Description",
          hint: "Optional. One or two lines on what to expect.",
          children: <textarea className="input min-h-[6rem]" {...aria("description")} value={form.description} onChange={set} placeholder="Live bands, food stalls and a DJ set to close the night." />,
        })}
        {Field({ name: "venue", label: "Venue", children: <input className="input" {...aria("venue")} value={form.venue} onChange={set} placeholder="Main Auditorium" /> })}
        <div className="grid gap-5 sm:grid-cols-2">
          {Field({ name: "eventDate", label: "Date and time", children: <input type="datetime-local" className="input" {...aria("eventDate")} value={form.eventDate} onChange={set} /> })}
          {showStatus
            ? Field({
                name: "status",
                label: "Status",
                hint: "Only upcoming events can be booked.",
                children: (
                  <select className="input" {...aria("status")} value={form.status} onChange={set}>
                    {STATUSES.map((s) => <option key={s} value={s}>{s.charAt(0) + s.slice(1).toLowerCase()}</option>)}
                  </select>
                ),
              })
            : null}
        </div>
      </div>

      <div className="space-y-6 lg:sticky lg:top-24">
        <div className="card p-6 space-y-4">
          {Field({
            name: "capacity",
            label: "Capacity",
            hint: minCapacity > 1 ? `${minCapacity} seats are already booked or held.` : "Seats are created automatically from this number.",
            children: <input type="number" min={minCapacity} max={10000} className="input" {...aria("capacity")} value={form.capacity} onChange={set} />,
          })}
          <SeatPreview capacity={form.capacity} />
          {Field({
            name: "ticketPrice",
            label: "Ticket price (₹)",
            hint: Number(form.ticketPrice) > 0
              ? "Users pay this (test mode) after holding a seat."
              : "0 = free. Users confirm without paying.",
            children: (
              <div className="relative">
                <span className="absolute left-3.5 top-1/2 -translate-y-1/2 text-muted" aria-hidden="true">₹</span>
                <input type="number" min={0} max={100000} step="1" inputMode="decimal" className="input pl-8" {...aria("ticketPrice")}
                  value={form.ticketPrice ?? ""} onChange={set} placeholder="0" />
              </div>
            ),
          })}
        </div>
        <div className="flex gap-3">
          <button type="submit" disabled={submitting} className="btn btn-primary btn-lg flex-1">{submitting ? submittingLabel : submitLabel}</button>
          {cancelTo}
        </div>
      </div>
    </form>
  );
};

export default EventForm;
