import React, { useEffect, useState } from "react";
import { useParams, useNavigate, Link } from "react-router-dom";
import { getEvent, updateEvent } from "../services/eventService";
import { getErrorMessage } from "../services/api";
import Loader from "../components/Loader";
import ErrorMessage from "../components/ErrorMessage";
import EventForm from "../components/EventForm";
import { PageHeader } from "../components/ui";
import { ArrowLeft, ExternalLink } from "lucide-react";

const EditEvent = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const [event, setEvent] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const load = async () => {
    setLoading(true);
    setError("");
    try {
      setEvent(await getEvent(id));
    } catch (err) {
      setError(getErrorMessage(err, "We couldn't load this event."));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  const handleSubmit = async (values) => {
    try {
      await updateEvent(id, values);
      navigate("/admin/events");
    } catch (err) {
      throw new Error(getErrorMessage(err, "Couldn't save your changes."));
    }
  };

  if (loading) return <Loader message="Loading event…" />;
  if (error || !event) return <ErrorMessage message={error || "Event not found."} onRetry={load} />;

  const occupied = Math.max(0, (event.capacity || 0) - (event.availableSeats ?? 0));

  return (
    <div className="page">
      <Link to="/admin/events" className="inline-flex items-center gap-1.5 text-sm text-muted hover:text-fg mb-6">
        <ArrowLeft className="w-4 h-4" /> Events
      </Link>
      <PageHeader
        eyebrow={`Admin · Event #${event.id}`}
        title="Edit event"
        description={occupied > 0 ? `${occupied} ${occupied === 1 ? "seat is" : "seats are"} booked or held. Raising the capacity adds seats; lowering it removes free seats from the back.` : "Changes to capacity update the seat map automatically."}
        actions={<Link to={`/events/${event.id}`} className="btn btn-secondary"><ExternalLink className="w-4 h-4" /> View page</Link>}
      />
      <EventForm
        initial={{
          name: event.name || "",
          description: event.description || "",
          venue: event.venue || "",
          eventDate: event.eventDate ? event.eventDate.slice(0, 16) : "",
          capacity: event.capacity || 1,
          ticketPrice: event.ticketPrice ?? 0,
          status: event.status || "UPCOMING",
        }}
        showStatus
        minCapacity={Math.max(1, occupied)}
        onSubmit={handleSubmit}
        submitLabel="Save changes"
        submittingLabel="Saving…"
        cancelTo={<Link to="/admin/events" className="btn btn-secondary btn-lg">Cancel</Link>}
      />
    </div>
  );
};

export default EditEvent;
