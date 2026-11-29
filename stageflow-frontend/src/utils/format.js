// Shared, non-component helpers.

// Event times are stored as local wall-clock time
export const fmtDay = (d) =>
  d ? new Date(d).toLocaleDateString(undefined, { weekday: "short", day: "numeric", month: "short" }) : "Date TBA";
export const fmtTime = (d) =>
  d ? new Date(d).toLocaleTimeString(undefined, { hour: "numeric", minute: "2-digit" }) : "";
export const fmtDateTime = (d) =>
  d
    ? new Date(d).toLocaleString(undefined, { weekday: "short", day: "numeric", month: "short", year: "numeric", hour: "numeric", minute: "2-digit" })
    : "Date TBA";

// Availability message shown on event cards and the event page
export const availability = (available, capacity) => {
  if (available <= 0) return { text: "Sold out", cls: "badge-danger" };
  if (capacity > 0 && available / capacity <= 0.2) return { text: `Only ${available} left`, cls: "badge-warning" };
  return { text: `${available} seats left`, cls: "badge-success" };
};

// Where to go after logging in; regular users never land on admin pages
export const redirectAfterLogin = (role, fromPath) => {
  const isAdmin = (role || "").replace(/^ROLE_/, "").toUpperCase() === "ADMIN";
  if (isAdmin) return fromPath || "/admin";
  return fromPath && !fromPath.startsWith("/admin") ? fromPath : "/dashboard";
};

// Prices are in INR. 0 / missing = free.
const INR = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 2, minimumFractionDigits: 0 });
export const isPaid = (price) => Number(price) > 0;
export const fmtPrice = (price) => (isPaid(price) ? INR.format(Number(price)) : "Free");
