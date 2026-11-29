import React from "react";

// Skeleton-style loading state; keeps layout calm instead of a flashing spinner.
const Loader = ({ message = "Loading…" }) => (
  <div className="flex flex-col items-center justify-center min-h-[240px] py-12 gap-4" role="status" aria-live="polite">
    <div className="flex gap-1.5" aria-hidden="true">
      {[0, 1, 2].map((i) => (
        <span
          key={i}
          className="w-2.5 h-2.5 rounded-full bg-highlight animate-bounce"
          style={{ animationDelay: `${i * 0.12}s` }}
        />
      ))}
    </div>
    <p className="text-sm text-muted">{message}</p>
  </div>
);

export default Loader;
