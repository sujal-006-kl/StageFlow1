import React, { createContext, useCallback, useContext, useEffect, useState } from "react";

// Two themes: "dark" (Night venue) and "light" (Campus poster).
// index.html applies the saved theme before React loads; this keeps it in sync.
const STORAGE_KEY = "stageflow_theme";
const ThemeContext = createContext({ theme: "dark", toggleTheme: () => {} });

const readInitialTheme = () => {
  const current = document.documentElement.getAttribute("data-theme");
  return current === "light" ? "light" : "dark";
};

export const ThemeProvider = ({ children }) => {
  const [theme, setTheme] = useState(readInitialTheme);

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", theme);
    try {
      localStorage.setItem(STORAGE_KEY, theme);
    } catch {
      /* private mode: theme just won't be remembered */
    }
  }, [theme]);

  const toggleTheme = useCallback(() => setTheme((t) => (t === "dark" ? "light" : "dark")), []);

  return <ThemeContext.Provider value={{ theme, toggleTheme }}>{children}</ThemeContext.Provider>;
};

// eslint-disable-next-line react-refresh/only-export-components
export const useTheme = () => useContext(ThemeContext);
