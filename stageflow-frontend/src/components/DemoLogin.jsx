import React, { useEffect, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { getDemoInfo, demoLogin } from "../services/authService";
import { useAuth } from "../context/AuthContext";
import { redirectAfterLogin } from "../utils/format";
import { Shield, Ticket, ArrowRight } from "lucide-react";

const META = {
  USER: { Icon: Ticket, title: "Demo user", body: "Browse, book seats and get QR tickets" },
  ADMIN: { Icon: Shield, title: "Demo admin", body: "Manage events, members and check-in" },
};

// One-click demo logins. Renders nothing unless the backend has demo mode on.
const DemoLogin = ({ onError }) => {
  const navigate = useNavigate();
  const location = useLocation();
  const { login } = useAuth();
  const [accounts, setAccounts] = useState([]);
  const [busy, setBusy] = useState(null);

  useEffect(() => {
    getDemoInfo()
      .then((d) => setAccounts(d?.enabled ? d.accounts || [] : []))
      .catch(() => setAccounts([]));
  }, []);

  if (accounts.length === 0) return null;

  const go = async (role) => {
    setBusy(role);
    onError?.("");
    try {
      const data = await demoLogin(role);
      login(data);
      navigate(redirectAfterLogin(data.role, location.state?.from?.pathname), { replace: true });
    } catch {
      onError?.("Demo login isn't available right now.");
      setBusy(null);
    }
  };

  return (
    <section aria-labelledby="demo-title" className="space-y-3">
      <div className="flex items-center gap-3">
        <span className="h-px flex-1 bg-line" aria-hidden="true" />
        <h2 id="demo-title" className="eyebrow">Or try a demo account</h2>
        <span className="h-px flex-1 bg-line" aria-hidden="true" />
      </div>
      <div className="grid gap-3 sm:grid-cols-2">
        {["USER", "ADMIN"]
          .filter((r) => accounts.some((a) => a.role === r))
          .map((role) => {
            const { Icon, title, body } = META[role];
            return (
              <button
                key={role}
                type="button"
                onClick={() => go(role)}
                disabled={busy !== null}
                className="card card-hover group text-left p-4 flex items-start gap-3 disabled:opacity-60"
              >
                <span className="w-10 h-10 shrink-0 rounded-[var(--radius)] bg-chip text-on-chip flex items-center justify-center">
                  <Icon className="w-5 h-5" />
                </span>
                <span className="min-w-0 flex-1">
                  <span className="flex items-center justify-between gap-2 font-semibold">
                    {busy === role ? "Signing in…" : title}
                    <ArrowRight className="w-4 h-4 text-faint group-hover:text-accent transition-colors" aria-hidden="true" />
                  </span>
                  <span className="block text-xs text-muted mt-0.5">{body}</span>
                </span>
              </button>
            );
          })}
      </div>
    </section>
  );
};

export default DemoLogin;
