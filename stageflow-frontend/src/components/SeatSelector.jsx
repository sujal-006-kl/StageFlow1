import React from "react";
import { Armchair } from "lucide-react";
import { groupSeatsByRow } from "../utils/seats";

const LEGEND = [
  { cls: "", label: "Free" },
  { cls: "seat-picked", label: "Your pick" },
  { cls: "seat-held", label: "On hold" },
  { cls: "seat-taken", label: "Taken" },
];

const SeatSelector = ({ selectedSeat, onSelectSeat, seats = [], disabled = false }) => {
  if (!seats || seats.length === 0) {
    return (
      <div className="card-flat p-10 text-center space-y-2">
        <Armchair className="w-10 h-10 text-faint mx-auto" />
        <p className="font-semibold">Seat map coming soon</p>
        <p className="text-sm text-muted">Seats appear automatically once the event has a capacity.</p>
      </div>
    );
  }

  const { rows, rowKeys } = groupSeatsByRow(seats);

  const seatClass = (seat) => {
    if (seat.id === selectedSeat) return "seat seat-picked";
    if (seat.status === "BOOKED") return "seat seat-taken";
    if (seat.status === "HELD") return "seat seat-held";
    return "seat";
  };

  const statusText = (seat) =>
    seat.id === selectedSeat ? "selected" : seat.status === "AVAILABLE" ? "free" : seat.status === "HELD" ? "on hold" : "taken";

  const handleClick = (seat) => {
    if (disabled || seat.status !== "AVAILABLE") return;
    onSelectSeat(selectedSeat === seat.id ? null : seat.id);
  };

  return (
    <div className="card p-4 sm:p-6">
      {/* Stage */}
      <div className="mx-auto max-w-md mb-6 text-center">
        <div className="h-2 rounded-full bg-highlight" aria-hidden="true" />
        <p className="eyebrow mt-2">Stage</p>
      </div>

      {/* Grid: scrolls sideways on narrow screens instead of squashing seats */}
      <div className="overflow-x-auto -mx-2 px-2 pb-2">
        <div className="w-max mx-auto space-y-1.5 sm:space-y-2" role="grid" aria-label="Seat map">
          {rowKeys.map((row) => (
            <div key={row} className="flex items-center gap-2 sm:gap-3" role="row">
              <span className="w-6 text-right text-xs font-bold text-faint shrink-0" aria-hidden="true">{row}</span>
              <div className="flex gap-1.5 sm:gap-2">
                {rows[row].map((seat) => (
                  <button
                    key={seat.id}
                    type="button"
                    role="gridcell"
                    className={seatClass(seat)}
                    disabled={disabled || seat.status !== "AVAILABLE"}
                    aria-pressed={seat.id === selectedSeat}
                    aria-label={`Seat ${seat.seatNumber}, ${statusText(seat)}`}
                    onClick={() => handleClick(seat)}
                  >
                    {seat.seatNumber.replace(/^[A-Z]+/, "")}
                  </button>
                ))}
              </div>
              <span className="w-6 text-xs font-bold text-faint shrink-0" aria-hidden="true">{row}</span>
            </div>
          ))}
        </div>
      </div>

      {/* Legend */}
      <ul className="mt-5 pt-4 border-t border-line-soft flex flex-wrap justify-center gap-x-5 gap-y-2 text-xs text-muted">
        {LEGEND.map((l) => (
          <li key={l.label} className="flex items-center gap-2">
            <span className={`seat ${l.cls} !w-4 !h-4 !rounded-[4px]`} aria-hidden="true" />
            {l.label}
          </li>
        ))}
      </ul>
    </div>
  );
};

export default SeatSelector;
