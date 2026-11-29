import React, { useState } from "react";
import { Link, useNavigate, useLocation } from "react-router-dom";
import { registerUser, loginUser } from "../services/authService";
import { useAuth } from "../context/AuthContext";
import AuthLayout from "../components/AuthLayout";
import PasswordInput from "../components/PasswordInput";
import { redirectAfterLogin } from "../utils/format";
import { AlertCircle, Check } from "lucide-react";

const Rule = ({ ok, children }) => (
  <li className={`flex items-center gap-1.5 ${ok ? "text-success" : "text-faint"}`}>
    <Check className="w-3.5 h-3.5" aria-hidden="true" /> {children}
  </li>
);


const Register = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const { login } = useAuth();
  const [form, setForm] = useState({ name: "", email: "", password: "", confirmPassword: "" });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const set = (e) => setForm({ ...form, [e.target.name]: e.target.value });
  const longEnough = form.password.length >= 6;
  const matches = form.password && form.password === form.confirmPassword;

  const handleSubmit = async (e) => {
    e.preventDefault();
    const name = form.name.trim();
    const email = form.email.trim();
    if (!name || !email || !form.password) return setError("Fill in your name, email and a password.");
    if (!longEnough) return setError("Use at least 6 characters for your password.");
    if (!matches) return setError("The two passwords don't match.");

    setLoading(true);
    setError("");
    try {
      await registerUser({ name, email, password: form.password });
      // Sign the new user straight in
      const data = await loginUser({ email, password: form.password });
      login(data);
      navigate(redirectAfterLogin(data.role, location.state?.from?.pathname), { replace: true });
    } catch (err) {
      if (!err.response) setError("Can't reach the server right now. Try again in a moment.");
      else if (err.response.status === 409) setError("There's already an account with that email. Try logging in.");
      else setError(err.response?.data?.message || "Sign-up failed. Try again.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      title="Create your account"
      subtitle="It takes a minute. Then pick your first seat."
      footer={<>Already have an account? <Link to="/login" state={location.state} className="link">Log in</Link></>}
    >
      <form onSubmit={handleSubmit} className="space-y-5" noValidate>
        {error && (
          <div className="alert alert-danger" role="alert">
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" /> <span>{error}</span>
          </div>
        )}
        <div>
          <label htmlFor="reg-name" className="label">Full name</label>
          <input id="reg-name" name="name" className="input" autoComplete="name" value={form.name} onChange={set} placeholder="Priya Sharma" autoFocus />
        </div>
        <div>
          <label htmlFor="reg-email" className="label">Email</label>
          <input id="reg-email" name="email" type="email" className="input" autoComplete="email" value={form.email} onChange={set} placeholder="you@college.edu" />
        </div>
        <div className="grid gap-5 sm:grid-cols-2">
          <div>
            <label htmlFor="reg-password" className="label">Password</label>
            <PasswordInput id="reg-password" name="password" autoComplete="new-password" value={form.password} onChange={set} />
          </div>
          <div>
            <label htmlFor="reg-confirm" className="label">Confirm password</label>
            <PasswordInput id="reg-confirm" name="confirmPassword" autoComplete="new-password" value={form.confirmPassword} onChange={set} />
          </div>
        </div>
        <ul className="text-xs space-y-1" aria-live="polite">
          <Rule ok={longEnough}>At least 6 characters</Rule>
          <Rule ok={matches}>Passwords match</Rule>
        </ul>
        <button type="submit" disabled={loading} className="btn btn-primary btn-lg w-full">
          {loading ? "Creating account…" : "Create account"}
        </button>
      </form>
    </AuthLayout>
  );
};

export default Register;
