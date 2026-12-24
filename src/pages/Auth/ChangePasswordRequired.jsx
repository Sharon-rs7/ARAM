import React, { useState } from "react";
import { useNavigate } from "react-router-dom";
import AuthLayout from "@/components/common/auth/AuthLayout";
import { Button } from "@/components/common/ui/button";
import { Lock, KeyRound } from "lucide-react";
import { toast } from "sonner";
import api from "@/services/api";
import { useAuth } from "@/context/AuthContext";
import { normalizeRole } from "@/utils/roleLabels";

const getDashboardPath = (rawRole) => {
  const r = normalizeRole(rawRole);
  if (r === "GUIDE") return "/guide/dashboard";
  if (r === "ADMIN") return "/admin/dashboard";
  if (r === "SUPER_ADMIN") return "/superadmin/dashboard";
  return "/citizen/dashboard";
};

const ChangePasswordRequired = () => {
  const navigate = useNavigate();
  const { role, updateUser } = useAuth();
  const [oldPassword, setOldPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    if (newPassword.length < 8) {
      setError("New password must be at least 8 characters long.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setError("Passwords do not match.");
      return;
    }

    setLoading(true);
    try {
      await api.put("/users/me/password", { oldPassword, newPassword });
      if (typeof updateUser === "function") {
        updateUser({ forcePasswordChange: false });
      }
      toast.success("Password updated! Redirecting to your dashboard...");
      navigate(getDashboardPath(role), { replace: true });
    } catch (err) {
      setError(err?.response?.data?.message || "Failed to update password.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout title="Password Change Required" subtitle="Please update your temporary password before continuing.">
      <form onSubmit={handleSubmit} className="space-y-4">
        {error && (
          <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-red-800 text-sm">
            {error}
          </div>
        )}
        <div>
          <label className="block text-sm font-medium mb-1">Current Password</label>
          <div className="relative">
            <KeyRound size={16} className="absolute left-3 top-3 text-slate-400" />
            <input
              type="password"
              required
              value={oldPassword}
              onChange={(e) => setOldPassword(e.target.value)}
              className="w-full pl-9 pr-3 py-2.5 rounded-xl border border-[#DDE2DF] bg-white text-sm"
            />
          </div>
        </div>
        <div>
          <label className="block text-sm font-medium mb-1">New Password (min 8 chars)</label>
          <div className="relative">
            <Lock size={16} className="absolute left-3 top-3 text-slate-400" />
            <input
              type="password"
              required
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              className="w-full pl-9 pr-3 py-2.5 rounded-xl border border-[#DDE2DF] bg-white text-sm"
            />
          </div>
        </div>
        <div>
          <label className="block text-sm font-medium mb-1">Confirm New Password</label>
          <div className="relative">
            <Lock size={16} className="absolute left-3 top-3 text-slate-400" />
            <input
              type="password"
              required
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              className="w-full pl-9 pr-3 py-2.5 rounded-xl border border-[#DDE2DF] bg-white text-sm"
            />
          </div>
        </div>
        <Button type="submit" disabled={loading} className="w-full">
          {loading ? "Updating..." : "Update Password & Continue"}
        </Button>
      </form>
    </AuthLayout>
  );
};

export default ChangePasswordRequired;
