import React, { useState } from "react";
import { CreditCard, Smartphone, Lock, AlertCircle, FlaskConical } from "lucide-react";
import { payBooking } from "../services/bookingService";
import { getErrorMessage } from "../services/api";
import { fmtPrice } from "../utils/format";

// Test values the simulated gateway understands (see PaymentService on the backend)
const TEST_CARDS = [
  { label: "Success", number: "4242 4242 4242 4242" },
  { label: "Declined", number: "4000 0000 0000 0002" },
  { label: "No funds", number: "4000 0000 0000 9995" },
];
const TEST_UPI = [
  { label: "Success", id: "success@upi" },
  { label: "Fails", id: "failure@upi" },
];

const groupCard = (v) => v.replace(/\D/g, "").slice(0, 19).replace(/(\d{4})(?=\d)/g, "$1 ");
const formatExpiry = (v) => {
  const d = v.replace(/\D/g, "").slice(0, 4);
  return d.length > 2 ? `${d.slice(0, 2)}/${d.slice(2)}` : d;
};
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const nextYear = String((new Date().getFullYear() + 2) % 100).padStart(2, "0");

/**
 * Test-mode checkout. Calls POST /api/bookings/{id}/pay and reports the result.
 * onPaid(result) runs after a successful payment; declines are shown inline and can be retried.
 */
const Checkout = ({ bookingId, amount, seatLabel, disabled, onPaid }) => {
  const [method, setMethod] = useState("CARD");
  const [card, setCard] = useState({ number: "", expiry: "", cvc: "", name: "" });
  const [upi, setUpi] = useState("");
  const [errors, setErrors] = useState({});
  const [declined, setDeclined] = useState(null);
  const [processing, setProcessing] = useState(false);

  const setField = (field, value) => {
    setCard((c) => ({ ...c, [field]: value }));
    setErrors((e) => ({ ...e, [field]: undefined }));
    setDeclined(null);
  };

  const validate = () => {
    const e = {};
    if (method === "CARD") {
      const digits = card.number.replace(/\s/g, "");
      if (digits.length < 13) e.number = "Enter the full card number.";
      if (!/^(0[1-9]|1[0-2])\/\d{2}$/.test(card.expiry)) e.expiry = "Use MM/YY.";
      if (!/^\d{3,4}$/.test(card.cvc)) e.cvc = "3 or 4 digits.";
      if (!card.name.trim()) e.name = "Name on the card.";
    } else if (!/^[\w.-]{2,}@[a-zA-Z]{2,}$/.test(upi.trim())) {
      e.upi = "Enter a UPI ID like name@bank.";
    }
    setErrors(e);
    return Object.keys(e).length === 0;
  };

  const submit = async (ev) => {
    ev.preventDefault();
    if (processing || !validate()) return;
    setProcessing(true);
    setDeclined(null);
    const body =
      method === "CARD"
        ? { method, cardNumber: card.number, expiry: card.expiry, cvc: card.cvc, cardholder: card.name.trim() }
        : { method, upiId: upi.trim() };
    try {
      // A short pause so it feels like a gateway round trip
      const [result] = await Promise.all([payBooking(bookingId, body), sleep(1200)]);
      if (result.success) {
        onPaid(result);
        return;
      }
      setDeclined(result.message || "The payment was declined.");
    } catch (err) {
      setDeclined(getErrorMessage(err, "The payment didn't go through. Try again."));
    }
    setProcessing(false);
  };

  const fill = (t) => {
    if (method === "CARD") {
      setCard({ number: t.number, expiry: `12/${nextYear}`, cvc: "123", name: card.name || "Test User" });
    } else {
      setUpi(t.id);
    }
    setErrors({});
    setDeclined(null);
  };

  const err = (k) => errors[k] && <p className="text-xs text-danger mt-1">{errors[k]}</p>;

  return (
    <form onSubmit={submit} className="space-y-4" noValidate aria-label="Payment">
      {/* Order summary */}
      <dl className="rounded-[var(--radius)] bg-surface-2 p-4 text-sm space-y-1.5">
        <div className="flex justify-between"><dt className="text-muted">Ticket · seat {seatLabel}</dt><dd className="tabular-nums">{fmtPrice(amount)}</dd></div>
        <div className="flex justify-between"><dt className="text-muted">Booking fee</dt><dd className="tabular-nums">₹0</dd></div>
        <div className="flex justify-between pt-2 mt-1 border-t border-line-soft font-bold">
          <dt>Total</dt><dd className="tabular-nums">{fmtPrice(amount)}</dd>
        </div>
      </dl>

      <div className="alert alert-warning text-xs items-center">
        <FlaskConical className="w-4 h-4 shrink-0" /> Test mode. No real money is charged.
      </div>

      {/* Method tabs */}
      <div role="tablist" aria-label="Payment method" className="grid grid-cols-2 gap-1 p-1 rounded-[var(--radius)] bg-surface-2">
        {[
          { key: "CARD", label: "Card", Icon: CreditCard },
          { key: "UPI", label: "UPI", Icon: Smartphone },
        ].map(({ key, label, Icon }) => (
          <button
            key={key}
            type="button"
            role="tab"
            aria-selected={method === key}
            onClick={() => {
              setMethod(key);
              setErrors({});
              setDeclined(null);
            }}
            className={`flex items-center justify-center gap-2 py-2 rounded-[calc(var(--radius)-3px)] text-sm font-semibold border-[length:var(--border-w)] ${
              method === key ? "bg-surface text-fg border-line" : "text-muted border-transparent hover:text-fg"
            }`}
          >
            <Icon className="w-4 h-4" /> {label}
          </button>
        ))}
      </div>

      {method === "CARD" ? (
        <div className="space-y-3">
          <div>
            <label htmlFor="pay-number" className="label">Card number</label>
            <input id="pay-number" className="input font-mono tracking-wider" inputMode="numeric" autoComplete="off"
              placeholder="4242 4242 4242 4242" value={card.number}
              onChange={(e) => setField("number", groupCard(e.target.value))} aria-invalid={Boolean(errors.number)} />
            {err("number")}
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label htmlFor="pay-expiry" className="label">Expiry</label>
              <input id="pay-expiry" className="input font-mono" inputMode="numeric" autoComplete="off" placeholder="MM/YY"
                value={card.expiry} onChange={(e) => setField("expiry", formatExpiry(e.target.value))} aria-invalid={Boolean(errors.expiry)} />
              {err("expiry")}
            </div>
            <div>
              <label htmlFor="pay-cvc" className="label">CVC</label>
              <input id="pay-cvc" className="input font-mono" inputMode="numeric" autoComplete="off" placeholder="123" type="password"
                value={card.cvc} onChange={(e) => setField("cvc", e.target.value.replace(/\D/g, "").slice(0, 4))} aria-invalid={Boolean(errors.cvc)} />
              {err("cvc")}
            </div>
          </div>
          <div>
            <label htmlFor="pay-name" className="label">Name on card</label>
            <input id="pay-name" className="input" autoComplete="off" placeholder="Priya Sharma" value={card.name}
              onChange={(e) => setField("name", e.target.value)} aria-invalid={Boolean(errors.name)} />
            {err("name")}
          </div>
        </div>
      ) : (
        <div>
          <label htmlFor="pay-upi" className="label">UPI ID</label>
          <input id="pay-upi" className="input" autoComplete="off" placeholder="name@okbank" value={upi}
            onChange={(e) => {
              setUpi(e.target.value);
              setErrors({});
              setDeclined(null);
            }}
            aria-invalid={Boolean(errors.upi)} />
          {err("upi")}
        </div>
      )}

      {/* One-click test values */}
      <div className="flex flex-wrap items-center gap-1.5 text-xs">
        <span className="text-muted">Test values:</span>
        {(method === "CARD" ? TEST_CARDS : TEST_UPI).map((t) => (
          <button key={t.label} type="button" onClick={() => fill(t)} className="badge hover:text-fg cursor-pointer">
            {t.label}
          </button>
        ))}
      </div>

      {declined && (
        <div className="alert alert-danger" role="alert">
          <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
          <span>{declined} Your seat is still held, so you can try again.</span>
        </div>
      )}

      <button type="submit" disabled={disabled || processing} className="btn btn-primary btn-lg w-full">
        {processing ? (
          <>
            <span className="w-4 h-4 rounded-full border-2 border-current border-t-transparent animate-spin" aria-hidden="true" />
            Processing payment…
          </>
        ) : (
          <>
            <Lock className="w-4 h-4" /> Pay {fmtPrice(amount)}
          </>
        )}
      </button>
    </form>
  );
};

export default Checkout;
