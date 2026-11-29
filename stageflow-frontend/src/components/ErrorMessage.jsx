import React from "react";
import { AlertTriangle, RefreshCw } from "lucide-react";

const ErrorMessage = ({ message = "Something went wrong. Try again.", onRetry }) => (
  <div className="card max-w-lg mx-auto my-10 p-6 text-center space-y-4" role="alert">
    <span className="mx-auto w-11 h-11 rounded-full bg-danger-soft text-danger flex items-center justify-center">
      <AlertTriangle className="w-5 h-5" />
    </span>
    <div>
      <h2 className="text-lg font-bold">Couldn't load this</h2>
      <p className="text-sm text-muted mt-1">{message}</p>
    </div>
    {onRetry && (
      <button onClick={onRetry} className="btn btn-secondary">
        <RefreshCw className="w-4 h-4" /> Try again
      </button>
    )}
  </div>
);

export default ErrorMessage;
