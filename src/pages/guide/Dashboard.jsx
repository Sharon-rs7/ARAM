import React, { useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";
import DashboardLayout from "@/components/common/DashboardLayout";
import { Bell, User, Clock, ArrowRight, MessageSquare, AlertCircle } from "lucide-react";
import { volunteerService } from "@/services/volunteerService";
import { useAuth } from "@/context/AuthContext";
import { toast } from "sonner";

const Dashboard = () => {
  const navigate = useNavigate();
  const { user } = useAuth();
  
  const [loading, setLoading] = useState(true);
  const [guideInfo, setGuideInfo] = useState({
    verified: false,
    availabilityStatus: "UNAVAILABLE"
  });
  const [dutyUpdating, setDutyUpdating] = useState(false);
  const [pendingRequests, setPendingRequests] = useState([]);
  const [declineTarget, setDeclineTarget] = useState(null);
  const [declineReason, setDeclineReason] = useState("");
  const [actionBusyId, setActionBusyId] = useState(null);
  const [stats, setStats] = useState({
    activeCases: 0,
    needsResponse: 0,
    resolved: 0
  });
  
  const [assignedList, setAssignedList] = useState([]);
  const [attentionCase, setAttentionCase] = useState(null);
  const [recentMessages, setRecentMessages] = useState([]);

  const fetchGuideDashboard = async () => {
      try {
        setLoading(true);
        const data = await volunteerService.getDashboard();
        
        // Count statuses
        const cases = data?.assignedCases || [];
        const pendingReqs = data?.pendingRequests || [];
        setPendingRequests(pendingReqs);
        setAssignedList(cases);
        const active = cases.filter(c => c.status !== "RESOLVED" && c.status !== "CLOSED").length;
        const resolved = cases.filter(c => c.status === "RESOLVED" || c.status === "RESOLVED_BY_GUIDE" || c.status === "CLOSED").length;
        const pending = pendingReqs.length;
        
        setStats({
          activeCases: active || 0,
          needsResponse: pending || 0,
          resolved: resolved || 0
        });

        if (data?.volunteer) {
          setGuideInfo({
            verified: Boolean(data.volunteer.verified),
            availabilityStatus: (data.volunteer.availabilityStatus || "UNAVAILABLE").toUpperCase()
          });
        }

        if (cases.length > 0) {
          const first = cases[0];
          const customId = first.complaintCustomId || `ARAM-2026-TN-${String(first.id).padStart(6, "0")}`;
          setAttentionCase({
            id: customId,
            rawId: first.id,
            title: first.title || `${first.categoryLabel || first.category || "Legal Aid"} — Case #${first.id}`,
            priority: first.priority || "MEDIUM",
            citizenName: first.citizenName || first.userName || first.citizen?.name || "Citizen Applicant",
            language: first.language === "ta-IN" ? "Tamil" : first.language === "hi-IN" ? "Hindi" : "English",
            assignedTime: "Active jurisdiction case",
            status: first.status || "IN_PROGRESS"
          });

          setRecentMessages(
            cases.slice(0, 3).map((c) => ({
              sender: c.citizenName || c.userName || "Citizen Applicant",
              caseId: c.complaintCustomId || `ARAM-${c.id}`,
              text: c.title || "Case discussion channel is open. Click to communicate.",
              timeAgo: new Date(c.createdAt || Date.now()).toLocaleDateString(),
              rawId: c.id
            }))
          );
        } else {
          setAttentionCase(null);
          setRecentMessages([]);
        }
      } catch (err) {
        console.error("Failed to load guide dashboard:", err);
      } finally {
        setLoading(false);
      }
  };

  useEffect(() => {
    fetchGuideDashboard();
  }, []);

  const handleToggleDuty = async () => {
    const next = guideInfo.availabilityStatus === "AVAILABLE" ? "UNAVAILABLE" : "AVAILABLE";
    setDutyUpdating(true);
    try {
      await volunteerService.updateAvailability(next);
      setGuideInfo((prev) => ({ ...prev, availabilityStatus: next }));
      toast.success(next === "AVAILABLE" ? "You are now On Duty and can receive new requests." : "You are now Off Duty. New requests are paused.");
    } catch (err) {
      toast.error(err?.response?.data?.message || "Could not update your duty status.");
    } finally {
      setDutyUpdating(false);
    }
  };

  const handleAcceptRequest = async (id) => {
    setActionBusyId(id);
    try {
      await volunteerService.acceptCase(id);
      toast.success("Case accepted! Full details are now unlocked.");
      fetchGuideDashboard();
    } catch (err) {
      toast.error(err?.response?.data?.message || "Could not accept this case.");
    } finally {
      setActionBusyId(null);
    }
  };

  const handleConfirmDecline = async () => {
    if (!declineTarget) return;
    if (!declineReason.trim() || declineReason.trim().length < 3) {
      toast.error("Please enter a short reason before declining.");
      return;
    }
    setActionBusyId(declineTarget.id);
    try {
      await volunteerService.declineCase(declineTarget.id, declineReason.trim());
      toast.info("Case declined and returned to your district admin.");
      setDeclineTarget(null);
      setDeclineReason("");
      fetchGuideDashboard();
    } catch (err) {
      toast.error(err?.response?.data?.message || "Could not decline this case.");
    } finally {
      setActionBusyId(null);
    }
  };

  return (
    <DashboardLayout>
      <div className="max-w-5xl mx-auto space-y-6 pb-8">
        
        {/* Top Header Card */}
        <div className="bg-[#FFFDF8] border border-[#E6E1D8] rounded-3xl p-5 sm:p-6 shadow-sm">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div className="space-y-1.5">
              <div className="flex items-center gap-2 text-xs font-bold text-[#65736D] uppercase tracking-wider">
                <span className="bg-[#DCEBDD] text-[#163D32] px-2.5 py-0.5 rounded-full font-black border border-[#c5ddc6]">
                  {user?.district || "District"}
                </span>
                <span>•</span>
                <span>{guideInfo.verified ? "Verified Guide" : "Pending Verification"}</span>
              </div>
              <h1 className="text-xl sm:text-3xl font-black text-[#163D32] tracking-tight">
                Welcome back, {user?.name || "Legal Guide"} 👋
              </h1>
              <p className="text-xs text-[#65736D] font-medium">
                Toggle your duty status, review new case requests, and help citizens step by step.
              </p>
            </div>

            {/* On / Off Duty Toggle */}
            <div className="flex items-center justify-between sm:justify-start gap-3 bg-[#F7F1E6]/60 border border-[#E6E1D8] p-3.5 sm:p-4 rounded-2xl w-full sm:w-auto shrink-0">
              <div>
                <span className="text-[10px] font-extrabold uppercase text-[#65736D] block">Duty Status</span>
                <span className={`text-xs font-black flex items-center gap-1.5 mt-0.5 ${guideInfo.availabilityStatus === "AVAILABLE" ? "text-emerald-700" : "text-slate-600"}`}>
                  <span className={`w-2 h-2 rounded-full ${guideInfo.availabilityStatus === "AVAILABLE" ? "bg-emerald-500 animate-pulse" : "bg-slate-400"}`} />
                  {guideInfo.availabilityStatus === "AVAILABLE" ? "On Duty" : "Off Duty"}
                </span>
              </div>
              <button
                type="button"
                onClick={handleToggleDuty}
                disabled={dutyUpdating || !guideInfo.verified}
                className={`px-3.5 py-2 rounded-xl text-xs font-bold transition cursor-pointer disabled:opacity-50 ${
                  guideInfo.availabilityStatus === "AVAILABLE"
                    ? "bg-[#163D32] text-white hover:bg-[#1F5948]"
                    : "bg-white border border-[#163D32] text-[#163D32] hover:bg-[#DCEBDD]"
                }`}
                title={!guideInfo.verified ? "Account must be verified by your District Admin before going On Duty" : "Switch duty status"}
              >
                {dutyUpdating ? "Saving..." : guideInfo.availabilityStatus === "AVAILABLE" ? "Go Off Duty" : "Go On Duty"}
              </button>
            </div>
          </div>
        </div>

        {/* 3 Metric Cards */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div className="bg-[#FFFDF8] rounded-3xl p-4 sm:p-6 border border-[#E6E1D8] shadow-sm flex items-center justify-between">
            <div>
              <span className="text-[10px] font-extrabold text-[#65736D] uppercase tracking-wider block">
                Active Cases
              </span>
              <span className="text-2xl sm:text-3xl font-black text-[#163D32] mt-1 block">
                {stats.activeCases}
              </span>
              <span className="text-[11px] text-[#8B9690] font-medium mt-0.5 block">Under ongoing guidance</span>
            </div>
            <div className="h-11 w-11 sm:h-12 sm:w-12 rounded-2xl bg-[#DCEBDD]/50 border border-[#c5ddc6] flex items-center justify-center text-[#163D32] font-black text-lg shrink-0">
              📂
            </div>
          </div>

          <div className="bg-[#FFFDF8] rounded-3xl p-4 sm:p-6 border border-[#E6E1D8] shadow-sm flex items-center justify-between">
            <div>
              <span className="text-[10px] font-extrabold text-[#65736D] uppercase tracking-wider block">
                Needs Your Response
              </span>
              <span className="text-2xl sm:text-3xl font-black text-[#B96845] mt-1 block">
                {stats.needsResponse}
              </span>
              <span className="text-[11px] text-[#8B9690] font-medium mt-0.5 block">Awaiting consultation review</span>
            </div>
            <div className="h-11 w-11 sm:h-12 sm:w-12 rounded-2xl bg-[#F7F1E6] border border-[#E6E1D8] flex items-center justify-center text-[#B96845] font-black text-lg shrink-0">
              ⏳
            </div>
          </div>

          <div className="bg-[#FFFDF8] rounded-3xl p-4 sm:p-6 border border-[#E6E1D8] shadow-sm flex items-center justify-between">
            <div>
              <span className="text-[10px] font-extrabold text-[#65736D] uppercase tracking-wider block">
                Resolved Grievances
              </span>
              <span className="text-2xl sm:text-3xl font-black text-[#1F5948] mt-1 block">
                {stats.resolved}
              </span>
              <span className="text-[11px] text-[#8B9690] font-medium mt-0.5 block">Successfully closed cases</span>
            </div>
            <div className="h-11 w-11 sm:h-12 sm:w-12 rounded-2xl bg-[#DCEBDD] border border-[#c5ddc6] flex items-center justify-center text-[#1F5948] font-black text-lg shrink-0">
              ✅
            </div>
          </div>
        </div>

        {/* New Case Requests (Redacted Preview Before Acceptance) */}
        {pendingRequests.length > 0 && (
          <div className="bg-[#FFFDF8] rounded-3xl p-5 sm:p-6 border border-amber-200 space-y-4 shadow-sm">
            <div className="flex items-center justify-between border-b border-amber-100 pb-3">
              <h3 className="text-xs font-extrabold text-amber-900 uppercase tracking-wider flex items-center gap-2">
                <Clock size={15} className="text-amber-600" /> New Case Requests ({pendingRequests.length})
              </h3>
              <span className="text-[10px] font-semibold text-amber-800">
                Details unlock after you accept
              </span>
            </div>

            <div className="space-y-3">
              {pendingRequests.map((req) => (
                <div key={req.id} className="flex flex-col md:flex-row md:items-center justify-between gap-4 p-4 rounded-2xl border border-amber-200 bg-amber-50/50">
                  <div className="space-y-1.5">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-mono text-xs font-bold text-[#163D32] bg-white px-2 py-0.5 rounded-md border border-[#E6E1D8]">
                        {req.complaintCustomId || `#${req.id}`}
                      </span>
                      <span className={`px-2 py-0.5 rounded-full text-[10px] font-black uppercase ${
                        req.priority === "HIGH" || req.priority === "CRITICAL"
                          ? "bg-red-100 text-red-800 border border-red-200"
                          : "bg-[#DCEBDD] text-[#163D32] border border-[#c5ddc6]"
                      }`}>
                        {req.priority || "MEDIUM"} Urgency
                      </span>
                    </div>
                    <h4 className="font-black text-sm text-[#18332B]">
                      {req.categoryLabel || req.category || "General Legal Aid"}
                    </h4>
                    <div className="flex flex-wrap gap-3 text-xs text-[#65736D] font-medium">
                      <span>District: <strong className="text-[#18332B]">{req.district || "-"}</strong></span>
                      <span>•</span>
                      <span>Language: <strong className="text-[#18332B]">{req.language || "English"}</strong></span>
                      {req.assignmentExpiresAt && (
                        <>
                          <span>•</span>
                          <span className="text-amber-800 font-semibold">
                            Respond by: {new Date(req.assignmentExpiresAt).toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}
                          </span>
                        </>
                      )}
                    </div>
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    <button
                      type="button"
                      disabled={actionBusyId === req.id}
                      onClick={() => handleAcceptRequest(req.id)}
                      className="px-4 py-2 rounded-xl bg-[#163D32] hover:bg-[#1F5948] text-white text-xs font-bold cursor-pointer disabled:opacity-50"
                    >
                      {actionBusyId === req.id ? "Working..." : "Accept"}
                    </button>
                    <button
                      type="button"
                      disabled={actionBusyId === req.id}
                      onClick={() => { setDeclineTarget(req); setDeclineReason(""); }}
                      className="px-4 py-2 rounded-xl bg-white border border-rose-300 text-rose-700 hover:bg-rose-50 text-xs font-bold cursor-pointer disabled:opacity-50"
                    >
                      Decline
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Decline Reason Modal */}
        {declineTarget && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
            <div className="w-full max-w-md rounded-2xl bg-white p-5 space-y-4 shadow-xl border border-[#E6E1D8]">
              <h4 className="text-sm font-black text-[#163D32]">Decline Case Request</h4>
              <p className="text-xs text-[#65736D]">
                Please share a brief reason so your District Admin can assign another guide right away.
              </p>
              <textarea
                rows={3}
                value={declineReason}
                onChange={(e) => setDeclineReason(e.target.value)}
                placeholder="e.g., Currently at capacity or outside my area"
                className="w-full rounded-xl border border-[#E6E1D8] p-3 text-xs text-[#18332B] outline-none focus:border-[#163D32]"
              />
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => { setDeclineTarget(null); setDeclineReason(""); }}
                  className="px-3.5 py-2 rounded-xl border border-[#E6E1D8] text-xs font-semibold text-[#65736D] cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  onClick={handleConfirmDecline}
                  disabled={actionBusyId === declineTarget.id}
                  className="px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold cursor-pointer disabled:opacity-50"
                >
                  Confirm Decline
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Priority Case: Needs Your Attention */}
        <div className="bg-[#FFFDF8] rounded-3xl p-6 border border-[#E6E1D8] space-y-4 shadow-sm">
          <div className="flex items-center justify-between border-b border-[#E6E1D8] pb-3">
            <h3 className="text-xs font-extrabold text-[#163D32] uppercase tracking-wider flex items-center gap-2">
              <AlertCircle size={15} className="text-[#B96845]" /> Highest Priority Case
            </h3>
            <span className="text-[10px] font-bold text-[#65736D] uppercase tracking-wider">
              Assigned to you
            </span>
          </div>

          {loading ? (
            <div className="py-8 text-center text-xs text-[#65736D] font-medium">Loading priority case...</div>
          ) : attentionCase ? (
            <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 p-5 rounded-2xl border border-[#c5ddc6] bg-[#DCEBDD]/20">
              <div className="space-y-1.5">
                <div className="flex items-center gap-2">
                  <span className="font-mono text-xs font-bold text-[#163D32] bg-[#DCEBDD] px-2 py-0.5 rounded-md border border-[#c5ddc6]">
                    {attentionCase.id}
                  </span>
                  <span className={`px-2.5 py-0.5 rounded-full text-[9px] font-black uppercase tracking-wider ${
                    attentionCase.priority === "HIGH" || attentionCase.priority === "CRITICAL"
                      ? "bg-red-100 text-red-800 border border-red-200"
                      : "bg-[#DCEBDD] text-[#163D32] border border-[#c5ddc6]"
                  }`}>
                    {attentionCase.priority} Priority
                  </span>
                </div>
                
                <h4 className="font-black text-base text-[#18332B] tracking-tight">
                  {attentionCase.title}
                </h4>
                
                <div className="flex flex-wrap gap-3 text-xs text-[#65736D] font-medium pt-1">
                  <span>Citizen: <strong className="text-[#18332B]">{attentionCase.citizenName}</strong></span>
                  <span>•</span>
                  <span>Language: <strong className="text-[#18332B]">{attentionCase.language}</strong></span>
                  <span>•</span>
                  <span>Status: <strong className="text-[#1F5948]">{attentionCase.status}</strong></span>
                </div>
              </div>

              <div className="flex items-center gap-2 shrink-0">
                <button
                  onClick={() => navigate(`/guide/complaint/${attentionCase.rawId}`)}
                  className="px-5 py-2.5 bg-[#163D32] hover:bg-[#1F5948] text-white text-xs font-bold rounded-xl transition shadow-sm cursor-pointer flex items-center gap-1.5"
                >
                  Open Workspace <ArrowRight size={14} />
                </button>
              </div>
            </div>
          ) : (
            <div className="py-8 text-center text-xs text-[#8B9690] font-medium">
              No urgent complaints requiring attention. All assigned cases are up to date.
            </div>
          )}
        </div>

        {/* Assigned Cases Table List */}
        <div className="bg-[#FFFDF8] rounded-3xl p-6 border border-[#E6E1D8] space-y-4 shadow-sm">
          <div className="flex items-center justify-between border-b border-[#E6E1D8] pb-3">
            <h3 className="text-xs font-extrabold text-[#163D32] uppercase tracking-wider flex items-center gap-2">
              <MessageSquare size={15} className="text-[#1F5948]" /> My Active Case Queue ({assignedList.length})
            </h3>
            <button
              onClick={() => navigate("/guide/assigned-cases")}
              className="text-xs font-bold text-[#1F5948] hover:underline cursor-pointer flex items-center gap-1"
            >
              View Full Queue <ArrowRight size={13} />
            </button>
          </div>

          {/* Mobile Card List (< sm) */}
          <div className="sm:hidden divide-y divide-[#E6E1D8]">
            {assignedList.length === 0 ? (
              <div className="py-8 text-center text-[#65736D] font-medium text-xs">
                No cases currently assigned. New cases from district admin will appear here.
              </div>
            ) : (
              assignedList.slice(0, 5).map((c) => (
                <div key={c.id} className="py-3.5 space-y-2">
                  <div className="flex items-center justify-between">
                    <span className="font-mono text-xs font-bold text-[#163D32]">
                      {c.complaintCustomId || `ARAM-${c.id}`}
                    </span>
                    <span className={`px-2 py-0.5 rounded-full text-[9px] font-black uppercase ${
                      c.priority === "CRITICAL" || c.priority === "HIGH"
                        ? "bg-red-100 text-red-800"
                        : "bg-[#DCEBDD] text-[#163D32]"
                    }`}>
                      {c.priority || "MEDIUM"}
                    </span>
                  </div>
                  <p className="text-xs font-bold text-[#18332B] truncate">
                    {c.title || c.categoryLabel || "Grievance Case"}
                  </p>
                  <div className="flex items-center justify-between text-[11px] text-[#65736D] pt-1">
                    <span>Citizen: <strong className="text-[#18332B]">{c.citizenName || c.userName || "Applicant"}</strong></span>
                    <button
                      onClick={() => navigate(`/guide/complaint/${c.id}`)}
                      className="px-3 py-1.5 bg-[#163D32] hover:bg-[#1F5948] text-white rounded-lg text-[10px] font-bold transition cursor-pointer"
                    >
                      Workspace →
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>

          {/* Desktop Table View (>= sm) */}
          <div className="hidden sm:block overflow-x-auto">
            <table className="w-full text-left text-xs border-collapse">
              <thead>
                <tr className="border-b border-[#E6E1D8] text-[#65736D] uppercase text-[10px] font-black tracking-wider bg-[#F7F1E6]/40">
                  <th className="py-3 px-4">Case ID</th>
                  <th className="py-3 px-4">Case Title</th>
                  <th className="py-3 px-4">Citizen</th>
                  <th className="py-3 px-4">Priority</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E6E1D8] text-[#18332B]">
                {assignedList.length === 0 ? (
                  <tr>
                    <td colSpan="6" className="py-8 text-center text-[#65736D] font-medium">
                      No cases currently assigned. New cases from district admin will appear here.
                    </td>
                  </tr>
                ) : (
                  assignedList.slice(0, 5).map((c) => (
                    <tr key={c.id} className="hover:bg-[#F7F1E6]/50 transition duration-100">
                      <td className="py-3 px-4 font-bold text-[#163D32]">
                        {c.complaintCustomId || `ARAM-${c.id}`}
                      </td>
                      <td className="py-3 px-4 font-bold text-[#18332B] max-w-xs truncate">
                        {c.title || c.categoryLabel || "Grievance Case"}
                      </td>
                      <td className="py-3 px-4 font-medium text-[#65736D]">
                        {c.citizenName || c.userName || "Applicant"}
                      </td>
                      <td className="py-3 px-4">
                        <span className={`px-2 py-0.5 rounded-full text-[9px] font-black uppercase ${
                          c.priority === "CRITICAL" || c.priority === "HIGH"
                            ? "bg-red-100 text-red-800"
                            : "bg-[#DCEBDD] text-[#163D32]"
                        }`}>
                          {c.priority || "MEDIUM"}
                        </span>
                      </td>
                      <td className="py-3 px-4">
                        <span className="px-2 py-0.5 rounded-full text-[9px] font-bold uppercase bg-[#F7F1E6] border border-[#E6E1D8] text-[#18332B]">
                          {c.status}
                        </span>
                      </td>
                      <td className="py-3 px-4 text-right">
                        <button
                          onClick={() => navigate(`/guide/complaint/${c.id}`)}
                          className="px-3 py-1.5 bg-[#163D32] hover:bg-[#1F5948] text-white rounded-lg text-[10px] font-bold transition cursor-pointer inline-flex items-center gap-1"
                        >
                          Workspace →
                        </button>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </div>

        {/* Section 2: Recent Communications */}
        <div className="bg-[#FFFDF8] rounded-3xl p-6 border border-[#E6E1D8] space-y-4 shadow-sm">
          <h3 className="text-xs font-extrabold text-[#163D32] uppercase tracking-wider border-b border-[#E6E1D8] pb-3 flex items-center gap-2">
            <MessageSquare size={15} className="text-[#1F5948]" /> Citizen Communication Feed
          </h3>

          <div className="space-y-3">
            {recentMessages.length === 0 ? (
              <div className="py-6 text-center text-xs text-[#8B9690] font-medium">
                No active messages yet. Communication threads with citizens will appear here.
              </div>
            ) : (
              recentMessages.map((msg, idx) => (
                <div
                  key={idx}
                  className="flex items-center justify-between p-4 rounded-2xl border border-[#E6E1D8] hover:bg-[#F7F1E6]/50 transition cursor-pointer"
                  onClick={() => navigate(`/guide/complaint/${msg.rawId}?tab=chat`)}
                >
                  <div className="min-w-0 pr-4 space-y-1">
                    <div className="flex items-center gap-2">
                      <span className="font-black text-xs text-[#18332B]">
                        {msg.sender}
                      </span>
                      <span className="font-mono text-[10px] text-[#65736D] bg-[#DCEBDD] px-1.5 py-0.5 rounded">
                        {msg.caseId}
                      </span>
                    </div>
                    <p className="text-xs text-[#65736D] truncate max-w-lg font-medium">
                      "{msg.text}"
                    </p>
                  </div>

                  <div className="flex flex-col items-end gap-1.5 shrink-0">
                    <span className="text-[10px] text-[#8B9690] font-semibold">{msg.timeAgo}</span>
                    <span className="text-[11px] font-extrabold text-[#1F5948] hover:underline flex items-center gap-1">
                      Open Chat <ArrowRight size={12} />
                    </span>
                  </div>
                </div>
              ))
            )}
          </div>
        </div>

      </div>
    </DashboardLayout>
  );
};

export default Dashboard;