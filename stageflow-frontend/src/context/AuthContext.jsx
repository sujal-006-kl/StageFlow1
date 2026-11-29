import React, { createContext, useContext, useState, useEffect } from "react";

const AuthContext = createContext(null);

// Utility to parse standard base64 JWT payload
export const parseJwt = (token) => {
  if (!token || typeof token !== "string") return null;
  try {
    const parts = token.split(".");
    if (parts.length < 2) return null;
    const base64Url = parts[1];
    const base64 = base64Url.replace(/-/g, "+").replace(/_/g, "/");
    const jsonPayload = decodeURIComponent(
      atob(base64)
        .split("")
        .map((c) => "%" + ("00" + c.charCodeAt(0).toString(16)).slice(-2))
        .join("")
    );
    return JSON.parse(jsonPayload);
  } catch (e) {
    console.warn("Failed to parse JWT payload", e);
    return null;
  }
};

const normalizeRole = (role) => {
  if (!role) return "USER";
  const r = String(role).replace(/^ROLE_/, "").toUpperCase().trim();
  return r === "ADMIN" ? "ADMIN" : "USER";
};

export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(null);
  const [token, setToken] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    try {
      const savedToken = localStorage.getItem("stageflow_token");
      const savedUserStr = localStorage.getItem("stageflow_user");

      if (savedToken) {
        const decoded = parseJwt(savedToken);
        // If token has exp claim and is expired, clear auth
        if (decoded?.exp && decoded.exp * 1000 < Date.now()) {
          console.warn("Stored JWT session expired. Clearing authentication.");
          localStorage.removeItem("stageflow_token");
          localStorage.removeItem("stageflow_user");
          setToken(null);
          setUser(null);
        } else {
          setToken(savedToken);
          let parsedUser = savedUserStr ? JSON.parse(savedUserStr) : {};
          
          // Re-normalize role & identifiers
          const derivedRole = normalizeRole(parsedUser.role || decoded?.role);
          const userId = parsedUser.id || parsedUser.userId || decoded?.userId;
          const email = parsedUser.email || decoded?.sub;

          const normalizedUser = {
            ...parsedUser,
            id: userId,
            userId: userId,
            email: email,
            role: derivedRole,
          };

          setUser(normalizedUser);
        }
      }
    } catch (e) {
      console.error("Error loading auth state from localStorage", e);
      localStorage.removeItem("stageflow_token");
      localStorage.removeItem("stageflow_user");
    } finally {
      setLoading(false);
    }
  }, []);

  const login = (authData) => {
    // Expected authData: { token, userId, id, name, email, role, tokenType }
    const tokenVal = authData.token || authData.accessToken;
    const { token: _t, accessToken: _at, ...userInfo } = authData;

    const decoded = parseJwt(tokenVal);
    const resolvedRole = normalizeRole(userInfo.role || decoded?.role);
    const resolvedId = userInfo.id || userInfo.userId || decoded?.userId;
    const resolvedEmail = userInfo.email || decoded?.sub;

    const normalizedUser = {
      ...userInfo,
      id: resolvedId,
      userId: resolvedId,
      email: resolvedEmail,
      role: resolvedRole,
    };

    setToken(tokenVal);
    setUser(normalizedUser);

    if (tokenVal) {
      localStorage.setItem("stageflow_token", tokenVal);
    }
    localStorage.setItem("stageflow_user", JSON.stringify(normalizedUser));
  };

  const logout = () => {
    setToken(null);
    setUser(null);
    localStorage.removeItem("stageflow_token");
    localStorage.removeItem("stageflow_user");
  };

  // Merge profile changes (e.g. a new name) into the stored user
  const updateUser = (changes) => {
    setUser((prev) => {
      const next = { ...prev, ...changes };
      localStorage.setItem("stageflow_user", JSON.stringify(next));
      return next;
    });
  };

  const isAuthenticated = Boolean(token && user);
  const isAdmin = normalizeRole(user?.role) === "ADMIN";

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        isAuthenticated,
        isAdmin,
        login,
        logout,
        updateUser,
        loading,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used within an AuthProvider");
  }
  return context;
};
