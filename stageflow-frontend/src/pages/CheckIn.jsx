import React, { useEffect, useRef, useState } from "react";
import { checkInTicket } from "../services/bookingService";
import { getErrorMessage } from "../services/api";
import { PageHeader } from "../components/ui";
import { ScanLine, CheckCircle2, XCircle, AlertTriangle, Camera, CameraOff, RotateCcw } from "lucide-react";

// Entrance check-in. A ticket QR contains text like "STAGEFLOW-TICKET:12:Xy...";
// the server verifies its signature and marks it used.
const RESULT = {
  ADMITTED: { tone: "bg-success-soft text-success", Icon: CheckCircle2, title: "Admit" },
  ALREADY_CHECKED_IN: { tone: "bg-warning-soft text-warning", Icon: AlertTriangle, title: "Already used" },
  NOT_CONFIRMED: { tone: "bg-danger-soft text-danger", Icon: XCircle, title: "Do not admit" },
  INVALID: { tone: "bg-danger-soft text-danger", Icon: XCircle, title: "Invalid ticket" },
};

const cameraSupported = typeof window !== "undefined" && "BarcodeDetector" in window && !!navigator.mediaDevices?.getUserMedia;

const CheckIn = () => {
  const [ticket, setTicket] = useState("");
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);
  const [scanning, setScanning] = useState(false);
  const [log, setLog] = useState([]);
  const videoRef = useRef(null);
  const streamRef = useRef(null);
  const inputRef = useRef(null);

  const submit = async (value) => {
    const text = (value ?? ticket).trim();
    if (!text) {
      setError("Scan a QR or paste the ticket text first.");
      return;
    }
    if (loading) return;
    setLoading(true);
    setError(null);
    setResult(null);
    try {
      const r = await checkInTicket(text);
      setResult(r);
      setLog((l) => [{ at: new Date(), r }, ...l].slice(0, 8));
    } catch (err) {
      setError(getErrorMessage(err, "Couldn't check the ticket."));
    } finally {
      setLoading(false);
    }
  };

  const next = () => {
    setTicket("");
    setResult(null);
    setError(null);
    inputRef.current?.focus();
  };

  const stopCamera = () => {
    streamRef.current?.getTracks().forEach((t) => t.stop());
    streamRef.current = null;
    setScanning(false);
  };

  const startCamera = async () => {
    setError(null);
    try {
      streamRef.current = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } });
      setScanning(true);
    } catch {
      setError("Camera not available. Paste the ticket text instead.");
    }
  };

  useEffect(() => {
    if (!scanning || !videoRef.current || !streamRef.current) return;
    const video = videoRef.current;
    video.srcObject = streamRef.current;
    video.play();
    const detector = new window.BarcodeDetector({ formats: ["qr_code"] });
    const timer = setInterval(async () => {
      try {
        const codes = await detector.detect(video);
        if (codes.length > 0) {
          const value = codes[0].rawValue;
          stopCamera();
          setTicket(value);
          submit(value);
        }
      } catch {
        /* frame not ready */
      }
    }, 300);
    return () => clearInterval(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [scanning]);

  useEffect(() => stopCamera, []);

  const style = result ? RESULT[result.result] || RESULT.INVALID : null;
  const b = result?.booking;

  return (
    <div className="page max-w-5xl">
      <PageHeader eyebrow="Admin" title="Check-in" description="Scan tickets at the entrance. Each ticket lets one person in, once." />

      <div className="grid gap-6 lg:grid-cols-[1.3fr_1fr] items-start">
        <div className="space-y-6">
          <form
            onSubmit={(e) => {
              e.preventDefault();
              submit();
            }}
            className="card p-6 space-y-4"
            noValidate
          >
            {scanning && (
              <div className="rounded-[var(--radius)] overflow-hidden border-[length:var(--border-w)] border-line bg-black">
                <video ref={videoRef} className="w-full max-h-80 object-cover" muted playsInline />
              </div>
            )}
            <div>
              <label htmlFor="ticket" className="label">Ticket code</label>
              <input
                id="ticket"
                ref={inputRef}
                value={ticket}
                onChange={(e) => {
                  setTicket(e.target.value);
                  setError(null);
                }}
                placeholder="STAGEFLOW-TICKET:12:…"
                autoComplete="off"
                autoFocus
                className="input font-mono"
                aria-invalid={Boolean(error)}
              />
              <p className="hint">A USB or phone scanner can type the code straight into this box.</p>
            </div>
            {error && <p className="text-sm text-danger" role="alert">{error}</p>}
            <div className="flex flex-col sm:flex-row gap-3">
              <button type="submit" disabled={loading} className="btn btn-primary btn-lg flex-1">
                <ScanLine className="w-5 h-5" /> {loading ? "Checking…" : "Check ticket"}
              </button>
              {cameraSupported && (
                <button type="button" onClick={scanning ? stopCamera : startCamera} className="btn btn-secondary btn-lg">
                  {scanning ? <CameraOff className="w-5 h-5" /> : <Camera className="w-5 h-5" />}
                  {scanning ? "Stop camera" : "Use camera"}
                </button>
              )}
            </div>
          </form>

          {style && (
            <div role="status" className={`rounded-[var(--radius-lg)] p-6 sm:p-8 ${style.tone}`}>
              <div className="flex items-center gap-4">
                <style.Icon className="w-14 h-14 shrink-0" />
                <div>
                  <p className="display text-4xl sm:text-5xl">{style.title}</p>
                  <p className="text-sm mt-1 opacity-90">{result.message}</p>
                </div>
              </div>
              {b && (
                <dl className="grid grid-cols-2 gap-4 mt-6 pt-5 border-t border-current/20 text-fg">
                  <div><dt className="eyebrow">Event</dt><dd className="font-semibold mt-0.5">{b.eventName}</dd></div>
                  <div><dt className="eyebrow">Seat</dt><dd className="display text-3xl">{b.seatNumber}</dd></div>
                  <div><dt className="eyebrow">Booking</dt><dd className="font-semibold mt-0.5 tabular-nums">#{b.id}</dd></div>
                  <div><dt className="eyebrow">Status</dt><dd className="font-semibold mt-0.5">{b.status}</dd></div>
                </dl>
              )}
              <button onClick={next} className="btn btn-secondary mt-6"><RotateCcw className="w-4 h-4" /> Next ticket</button>
            </div>
          )}
        </div>

        <aside className="card p-6" aria-labelledby="log-title">
          <h2 id="log-title" className="text-lg font-bold mb-3">This session</h2>
          {log.length === 0 ? (
            <p className="text-sm text-muted">Scanned tickets will be listed here.</p>
          ) : (
            <ul className="divide-y divide-line-soft">
              {log.map(({ at, r }, i) => {
                const s = RESULT[r.result] || RESULT.INVALID;
                return (
                  <li key={i} className="py-2.5 flex items-center gap-3 text-sm">
                    <s.Icon className={`w-5 h-5 shrink-0 ${s.tone.split(" ")[1]}`} />
                    <span className="flex-1 min-w-0 truncate">{r.booking ? `${r.booking.seatNumber} · ${r.booking.eventName}` : s.title}</span>
                    <span className="text-xs text-faint tabular-nums">{at.toLocaleTimeString(undefined, { hour: "numeric", minute: "2-digit" })}</span>
                  </li>
                );
              })}
            </ul>
          )}
        </aside>
      </div>
    </div>
  );
};

export default CheckIn;
