import React from "react";
import { Moon, Sun } from "lucide-react";
import { useTheme } from "../context/ThemeContext";

// Switches between Night venue (dark) and Campus poster (light).
const ThemeToggle = ({ className = "" }) => {
  const { theme, toggleTheme } = useTheme();
  const isDark = theme === "dark";

  return (
    <button
      type="button"
      onClick={toggleTheme}
      role="switch"
      aria-checked={!isDark}
      aria-label={isDark ? "Switch to light theme" : "Switch to dark theme"}
      title={isDark ? "Light theme" : "Dark theme"}
      className={`relative inline-flex h-9 w-[4.25rem] shrink-0 items-center rounded-full bg-surface-2 border-[length:var(--border-w)] border-line transition-colors ${className}`}
    >
      <Moon className="absolute left-2.5 h-4 w-4 text-muted" aria-hidden="true" />
      <Sun className="absolute right-2.5 h-4 w-4 text-muted" aria-hidden="true" />
      <span
        className={`relative z-10 inline-flex h-7 w-7 items-center justify-center rounded-full bg-highlight text-on-highlight transition-transform duration-200 ${
          isDark ? "translate-x-1" : "translate-x-[2.15rem]"
        }`}
      >
        {isDark ? <Moon className="h-3.5 w-3.5" /> : <Sun className="h-3.5 w-3.5" />}
      </span>
    </button>
  );
};

export default ThemeToggle;
