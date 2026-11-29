import api from "./api";

// ----- Read -----
export const getMe = async () => {
  const response = await api.get("/api/users/me");
  return response.data;
};

// Admin only
export const getAllUsers = async () => {
  const response = await api.get("/api/users");
  return response.data;
};

// Admin only
export const getAdminAllUsers = async () => {
  const response = await api.get("/api/users/admin/all");
  return response.data;
};

// Self or admin
export const getUserById = async (id) => {
  const response = await api.get(`/api/users/${id}`);
  return response.data;
};

// ----- Update -----
// Logged-in user edits own profile: { name?, password? }
export const updateMe = async (data) => {
  const response = await api.put("/api/users/me", data);
  return response.data;
};

// Admin edits any user: { name?, role?: "USER" | "ADMIN" }
export const updateUser = async (id, data) => {
  const response = await api.put(`/api/users/${id}`, data);
  return response.data;
};

// ----- Delete (admin only) -----
export const deleteUser = async (id) => {
  await api.delete(`/api/users/${id}`);
};
