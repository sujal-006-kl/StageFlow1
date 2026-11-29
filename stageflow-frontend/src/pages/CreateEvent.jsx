import React from "react";
import { useNavigate, Link } from "react-router-dom";
import { createEvent } from "../services/eventService";
import { getErrorMessage } from "../services/api";
import EventForm from "../components/EventForm";
import { PageHeader } from "../components/ui";
import { ArrowLeft } from "lucide-react";

const CreateEvent = () => {
  const navigate = useNavigate();

  const handleSubmit = async (values) => {
    try {
      const created = await createEvent({
        name: values.name,
        description: values.description,
        venue: values.venue,
        eventDate: values.eventDate,
        capacity: values.capacity,
        ticketPrice: values.ticketPrice,
      });
      navigate(created?.id ? `/events/${created.id}` : "/admin/events");
    } catch (err) {
      throw new Error(getErrorMessage(err, "Couldn't create the event."));
    }
  };

  return (
    <div className="page">
      <Link to="/admin/events" className="inline-flex items-center gap-1.5 text-sm text-muted hover:text-fg mb-6">
        <ArrowLeft className="w-4 h-4" /> Events
      </Link>
      <PageHeader eyebrow="Admin" title="New event" description="Fill in the details. The seat map is created for you from the capacity." />
      <EventForm
        initial={{ name: "", description: "", venue: "", eventDate: "", capacity: 100, ticketPrice: 0 }}
        onSubmit={handleSubmit}
        submitLabel="Create event"
        submittingLabel="Creating…"
        cancelTo={<Link to="/admin/events" className="btn btn-secondary btn-lg">Cancel</Link>}
      />
    </div>
  );
};

export default CreateEvent;
