import React from "react";

// Brand mark: a ticket with a notch, in the theme's highlight color.
export const LogoMark = ({ className = "w-8 h-8" }) => (
  <span
    className={`${className} inline-flex items-center justify-center rounded-[10px] bg-highlight text-on-highlight`}
    aria-hidden="true"
  >
    <svg viewBox="0 0 24 24" className="w-[60%] h-[60%]" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M4 7a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v2a2 2 0 0 0 0 4v2a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-2a2 2 0 0 0 0-4z" />
      <path d="M14 5v12" strokeDasharray="2 2.2" />
    </svg>
  </span>
);

export const Wordmark = ({ className = "" }) => (
  <span className={`display text-xl ${className}`}>
    StageFlow
  </span>
);

const StageFlowLogo = ({ size = "lg" }) => (
  <div className="flex items-center gap-3">
    <LogoMark className={size === "lg" ? "w-11 h-11" : "w-9 h-9"} />
    <Wordmark className={size === "lg" ? "text-2xl" : "text-xl"} />
  </div>
);

export { StageFlowLogo };
export default StageFlowLogo;
