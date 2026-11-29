import axios from "axios";

const api = axios.create({
  baseURL: "http://localhost:8080",
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem("stageflow_token");
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
}, (error) => {
  return Promise.reject(error);
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response && error.response.status === 401) {
      localStorage.removeItem("stageflow_token");
      localStorage.removeItem("stageflow_user");
      if (
        window.location.pathname !== "/login" &&
        window.location.pathname !== "/register" &&
        window.location.pathname !== "/"
      ) {
        window.location.href = "/login";
      }
    }
    return Promise.reject(error);
  }
);

export const getErrorMessage = (err, defaultMsg = "An unexpected error occurred.") => {
  if (!err) return defaultMsg;
  if (!err.response) {
    return "Server unavailable. Please ensure API Gateway is running on port 8080.";
  }
  const status = err.response.status;
  const data = err.response.data;
  const serverMsg = typeof data === "string" ? data : data?.message || data?.error;

  if (status === 401) {
    return serverMsg || "Authentication required or session expired. Please log in.";
  }
  if (status === 403) {
    return serverMsg || "You do not have permission to perform this action.";
  }
  if (status === 404) {
    return serverMsg || "The requested resource was not found.";
  }
  if (status === 409) {
    return serverMsg || "Conflict detected: The seat may already be held or booked.";
  }
  if (status >= 500) {
    return serverMsg || "Internal server error. Please try again later.";
  }

  return serverMsg || defaultMsg;
};

export default api;
