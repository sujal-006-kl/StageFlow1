import api from "./api";

export const loginUser = async (credentials) => {
  const response = await api.post("/api/auth/login", credentials);
  return response.data;
};

export const registerUser = async (userData) => {
  const response = await api.post("/api/auth/register", userData);
  return response.data;
};

export const getMe = async () => {
  const response = await api.get("/api/users/me");
  return response.data;
};

// Demo mode (only when the backend has STAGEFLOW_DEMO_ENABLED=true)
export const getDemoInfo = async () => {
  const response = await api.get("/api/auth/demo");
  return response.data; // { enabled, accounts: [{ role, name, email }] }
};

export const demoLogin = async (role) => {
  const response = await api.post("/api/auth/demo-login", { role });
  return response.data; // same shape as loginUser
};
