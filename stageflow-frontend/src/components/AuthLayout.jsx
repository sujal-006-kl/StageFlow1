import React from "react";
import { LogoMark, Wordmark } from "./StageFlowLogo";

// Split layout for log in / sign up: brand panel (large screens) + form.
const AuthLayout = ({ title, subtitle, children, footer }) => (
  <div className="min-h-[calc(100vh-4rem)] grid lg:grid-cols-2">
    <aside className="hidden lg:flex flex-col justify-between bg-highlight text-on-highlight p-12 border-r-[length:var(--border-w)] border-line">
      <div className="flex items-center gap-3">
        <LogoMark className="w-10 h-10 !bg-on-highlight !text-highlight" />
        <Wordmark className="text-2xl" />
      </div>
      <div className="space-y-6 max-w-md">
        <p className="display text-5xl leading-[1.02]">Good seats go fast.</p>
        <p className="text-lg opacity-80">Hold the seat you want for 5 minutes, confirm, and walk in with a QR ticket.</p>
        {/* Mini ticket illustration */}
        <div className="flex rounded-2xl overflow-hidden border-2 border-on-highlight/80 bg-bg text-fg max-w-sm" aria-hidden="true">
          <div className="flex-1 p-4 space-y-1">
            <p className="text-[10px] font-bold uppercase tracking-wider text-muted">Sat · 7:00 PM</p>
            <p className="display text-xl">College Fest Night</p>
            <p className="text-xs text-muted">Main Auditorium</p>
          </div>
          <div className="ticket-perf w-20 flex flex-col items-center justify-center bg-surface-2">
            <span className="text-[10px] font-bold uppercase text-muted">Seat</span>
            <span className="display text-2xl">A5</span>
          </div>
        </div>
      </div>
      <p className="text-sm opacity-70">Secure sign-in with signed JWT tokens.</p>
    </aside>

    <main className="flex items-center justify-center px-4 py-12 sm:px-8">
      <div className="w-full max-w-md space-y-8">
        <div className="space-y-2">
          <h1 className="display text-4xl">{title}</h1>
          {subtitle && <p className="text-muted">{subtitle}</p>}
        </div>
        {children}
        {footer && <div className="text-sm text-muted">{footer}</div>}
      </div>
    </main>
  </div>
);

export default AuthLayout;
