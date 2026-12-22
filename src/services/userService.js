import api from "@/services/api";

export const userService = {
  getMe: async () => {
    const res = await api.get("/users/me");
    return res.data;
  },

  updateMe: async (payload) => {
    const res = await api.put("/users/me", payload);
    return res.data;
  },

  updateProfile: async (payload) => {
    const res = await api.put("/users/me", payload);
    return res.data;
  },

  uploadAvatar: async (formData) => {
    const res = await api.post("/users/me/avatar", formData, {
      headers: { "Content-Type": "multipart/form-data" }
    });
    return res.data;
  },

  updateSettings: async (payload) => {
    const res = await api.put("/users/me/settings", payload);
    return res.data;
  },

  changePassword: async (oldPasswordOrPayload, newPassword) => {
    const payload =
      typeof oldPasswordOrPayload === "object" && oldPasswordOrPayload !== null
        ? oldPasswordOrPayload
        : { oldPassword: oldPasswordOrPayload, newPassword };
    const res = await api.put("/users/me/password", payload);
    return res.data;
  },

  getDevices: async () => {
    const res = await api.get("/users/me/devices");
    return res.data;
  },

  enable2fa: async () => {
    const res = await api.post("/users/me/2fa/enable");
    return res.data;
  },

  disable2fa: async () => {
    const res = await api.post("/users/me/2fa/disable");
    return res.data;
  },

  logoutAllDevices: async () => {
    const res = await api.post("/users/me/logout-all");
    return res.data;
  },

  downloadDataReport: async () => {
    const res = await api.get("/users/me/data-report", { responseType: "blob" });
    return res.data;
  },

  deleteAccountRequest: async (payload) => {
    const res = await api.post("/users/me/delete-request", payload);
    return res.data;
  }
};
