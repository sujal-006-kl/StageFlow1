import React, { useEffect, useState } from "react";
import { Link, NavLink, useNavigate, useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { Menu, X, LogOut } from "lucide-react";
import { LogoMark, Wordmark } from "./StageFlowLogo";
import ThemeToggle from "./ThemeToggle";

const USER_LINKS = [
  { to: "/events", label: "Events" },
  { to: "/my-bookings", label: "My tickets" },
  { to: "/dashboard", label: "Dashboard" },
];
const GUEST_LINKS = [{ to: "/events", label: "Events" }];
const ADMIN_LINKS = [
  { to: "/admin", label: "Overview", end: true },
  { to: "/admin/events", label: "Events" },
  { to: "/admin/check-in", label: "Check-in" },
  { to: "/admin/users", label: "Members" },
];

const Navbar = () => {
  const { isAuthenticated, isAdmin, user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [open, setOpen] = useState(false);

  // Close the mobile menu whenever the page changes
  // eslint-disable-next-line react-hooks/set-state-in-effect
  useEffect(() => setOpen(false), [location.pathname]);

  const links = !isAuthenticated ? GUEST_LINKS : isAdmin ? ADMIN_LINKS : USER_LINKS;

  const handleLogout = () => {
    logout();
    navigate("/login");
  };

  const linkClass = ({ isActive }) =>
    `px-3 py-2 rounded-[var(--radius)] text-sm font-semibold transition-colors ${
      isActive ? "bg-surface-2 text-fg" : "text-muted hover:text-fg"
    }`;

  const initial = user?.name ? user.name.charAt(0).toUpperCase() : "U";

  return (
    <header className="sticky top-0 z-50 bg-bg/90 backdrop-blur border-b-[length:var(--border-w)] border-line">
      <nav className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center gap-4" aria-label="Main">
        <Link to={isAdmin ? "/admin" : "/"} className="flex items-center gap-2.5 shrink-0" aria-label="StageFlow home">
          <LogoMark className="w-9 h-9" />
          <Wordmark className="hidden sm:inline" />
        </Link>

        <div className="hidden md:flex items-center gap-1 ml-4">
          {links.map((l) => (
            <NavLink key={l.to} to={l.to} end={l.end} className={linkClass}>
              {l.label}
            </NavLink>
          ))}
        </div>

        <div className="ml-auto flex items-center gap-2 sm:gap-3">
          <ThemeToggle />

          {!isAuthenticated ? (
            <div className="hidden md:flex items-center gap-2">
              <Link to="/login" className="btn btn-ghost">Log in</Link>
              <Link to="/register" className="btn btn-primary">Sign up</Link>
            </div>
          ) : (
            <div className="hidden md:flex items-center gap-3 pl-3 border-l-[length:var(--border-w)] border-line">
              <div className="flex items-center gap-2.5">
                <span className="w-8 h-8 rounded-full bg-accent text-on-accent flex items-center justify-center text-sm font-bold" aria-hidden="true">
                  {initial}
                </span>
                <div className="leading-tight">
                  <div className="text-sm font-semibold max-w-[9rem] truncate">{user?.name || "Account"}</div>
                  <div className="text-[11px] text-muted">{isAdmin ? "Admin" : "Member"}</div>
                </div>
              </div>
              <button onClick={handleLogout} className="icon-btn" aria-label="Log out" title="Log out">
                <LogOut className="w-4 h-4" />
              </button>
            </div>
          )}

          <button
            onClick={() => setOpen((o) => !o)}
            className="icon-btn md:hidden"
            aria-expanded={open}
            aria-controls="mobile-menu"
            aria-label={open ? "Close menu" : "Open menu"}
          >
            {open ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
          </button>
        </div>
      </nav>

      {open && (
        <div id="mobile-menu" className="md:hidden border-t-[length:var(--border-w)] border-line bg-bg px-4 py-3 space-y-1">
          {links.map((l) => (
            <NavLink key={l.to} to={l.to} end={l.end} className={(s) => `block ${linkClass(s)}`}>
              {l.label}
            </NavLink>
          ))}
          <div className="pt-3 mt-2 border-t border-line-soft">
            {!isAuthenticated ? (
              <div className="grid grid-cols-2 gap-2">
                <Link to="/login" className="btn btn-secondary">Log in</Link>
                <Link to="/register" className="btn btn-primary">Sign up</Link>
              </div>
            ) : (
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2.5">
                  <span className="w-8 h-8 rounded-full bg-accent text-on-accent flex items-center justify-center text-sm font-bold">{initial}</span>
                  <div className="leading-tight">
                    <div className="text-sm font-semibold">{user?.name}</div>
                    <div className="text-[11px] text-muted">{isAdmin ? "Admin" : "Member"}</div>
                  </div>
                </div>
                <button onClick={handleLogout} className="btn btn-ghost btn-sm">
                  <LogOut className="w-4 h-4" /> Log out
                </button>
              </div>
            )}
          </div>
        </div>
      )}
    </header>
  );
};

export default Navbar;
