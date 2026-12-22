import api from "@/services/api";

export const regionalAdminService = {
  getDashboardStats: async (district) => {
    const res = await api.get(`/regional-admin/dashboard?district=${encodeURIComponent(district)}`);
    return res.data;
  },

  getAnalytics: async (district, range = "30d") => {
    const res = await api.get(`/regional-admin/analytics?district=${encodeURIComponent(district)}&range=${encodeURIComponent(range)}`);
    return res.data;
  },

  getComplaints: async (district) => {
    const res = await api.get(`/regional-admin/complaints?district=${encodeURIComponent(district)}`);
    return res.data;
  },

  getCitizens: async (district) => {
    const res = await api.get(`/regional-admin/citizens?district=${encodeURIComponent(district)}`);
    return res.data;
  },

  getGuides: async (district) => {
    const res = await api.get(`/regional-admin/guides?district=${encodeURIComponent(district)}`);
    return res.data;
  },

  getAdminUser: async (district) => {
    const res = await api.get(`/regional-admin/admin-user?district=${encodeURIComponent(district)}`);
    return res.data;
  },

  getRecommendedGuides: async (complaintId) => {
    const res = await api.get(`/regional-admin/complaints/${complaintId}/recommend-guides`);
    return res.data;
  },

  assignGuide: async (complaintId, guideId, overrideReason = "", adminNote = "") => {
    const res = await api.post(`/regional-admin/complaints/${complaintId}/assign-guide/${guideId}`, {
      legalGuideId: guideId,
      overrideReason,
      adminNote
    });
    return res.data;
  },

  getGuideRequests: async (district) => {
    const res = await api.get("/admin/helpers");
    const list = Array.isArray(res.data) ? res.data : [];
    const targetDist = district ? district.trim().toLowerCase() : null;
    return list.filter((u) => !u.helperVerified && (!targetDist || !u.district || u.district.trim().toLowerCase() === targetDist));
  },

  approveGuideRequest: async (id) => {
    const res = await api.put(`/admin/helpers/${encodeURIComponent(id)}/verify`);
    return res.data;
  },

  rejectGuideRequest: async (id) => {
    const res = await api.put(`/admin/helpers/${encodeURIComponent(id)}/reject`);
    return res.data;
  }
};
