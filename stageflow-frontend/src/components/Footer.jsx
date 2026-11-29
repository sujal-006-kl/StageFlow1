import React from "react";
import { Link } from "react-router-dom";
import { LogoMark, Wordmark } from "./StageFlowLogo";

const Footer = () => (
  <footer className="mt-auto border-t-[length:var(--border-w)] border-line">
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-10 grid gap-8 md:grid-cols-[1.5fr_1fr_1fr]">
      <div className="space-y-3">
        <div className="flex items-center gap-2.5">
          <LogoMark className="w-8 h-8" />
          <Wordmark className="text-lg" />
        </div>
        <p className="text-sm text-muted max-w-sm">
          Find events, choose your exact seat, and walk in with a QR ticket.
        </p>
      </div>
      <div>
        <h2 className="eyebrow mb-3">Explore</h2>
        <ul className="space-y-2 text-sm">
          <li><Link to="/events" className="text-muted hover:text-fg">All events</Link></li>
          <li><Link to="/my-bookings" className="text-muted hover:text-fg">My tickets</Link></li>
          <li><Link to="/register" className="text-muted hover:text-fg">Create an account</Link></li>
        </ul>
      </div>
      <div>
        <h2 className="eyebrow mb-3">Help</h2>
        <ul className="space-y-2 text-sm text-muted">
          <li>Seats are held for 5 minutes</li>
          <li>One QR ticket per seat</li>
          <li>Cancel any time before the show</li>
        </ul>
      </div>
    </div>
    <div className="border-t border-line-soft">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-5 flex flex-col sm:flex-row gap-2 justify-between text-xs text-faint">
        <span>© {new Date().getFullYear()} StageFlow</span>
        <span>Spring Boot microservices · React</span>
      </div>
    </div>
  </footer>
);

export default Footer;
