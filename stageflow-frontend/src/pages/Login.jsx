import React, { useState } from "react";
import { Link, useNavigate, useLocation } from "react-router-dom";
import { loginUser } from "../services/authService";
import { useAuth } from "../context/AuthContext";
import AuthLayout from "../components/AuthLayout";
import PasswordInput from "../components/PasswordInput";
import DemoLogin from "../components/DemoLogin";
import { AlertCircle } from "lucide-react";
import { redirectAfterLogin } from "../utils/format";

const Login = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const { login } = useAuth();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const handleSubmit = async (e) => {
    e.preventDefault();
    const cleanEmail = email.trim();
    if (!cleanEmail || !password) {
      setError("Enter your email and password.");
      return;
    }
    setLoading(true);
    setError("");
    try {
      const data = await loginUser({ email: cleanEmail, password });
      login(data);
      navigate(redirectAfterLogin(data.role, location.state?.from?.pathname), { replace: true });
    } catch (err) {
      if (!err.response) setError("Can't reach the server right now. Try again in a moment.");
      else if (err.response.status === 401 || err.response.status === 400) setError("That email and password don't match.");
      else setError(err.response?.data?.message || "Login failed. Try again.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout
      title="Welcome back"
      subtitle="Log in to see your tickets and book seats."
      footer={<>New here? <Link to="/register" state={location.state} className="link">Create an account</Link></>}
    >
      <form onSubmit={handleSubmit} className="space-y-5" noValidate>
        {error && (
          <div className="alert alert-danger" role="alert">
            <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" /> <span>{error}</span>
          </div>
        )}
        <div>
          <label htmlFor="login-email" className="label">Email</label>
          <input
            id="login-email"
            type="email"
            className="input"
            autoComplete="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="you@college.edu"
            aria-invalid={Boolean(error) && !email.trim()}
            autoFocus
          />
        </div>
        <div>
          <label htmlFor="login-password" className="label">Password</label>
          <PasswordInput
            id="login-password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            aria-invalid={Boolean(error) && !password}
          />
        </div>
        <button type="submit" disabled={loading} className="btn btn-primary btn-lg w-full">
          {loading ? "Logging in…" : "Log in"}
        </button>
      </form>
      <DemoLogin onError={setError} />
    </AuthLayout>
  );
};

export default Login;
