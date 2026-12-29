import React, { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import DashboardLayout from "@/components/common/DashboardLayout";
import api from "@/services/api";
import { toast } from "sonner";
import { Mail, RefreshCw, Send, CheckCircle2, AlertCircle } from "lucide-react";

const SupportInbox = () => {
  const [searchParams] = useSearchParams();
  const initialTicketRef = searchParams.get("ticket");

  const [tickets, setTickets] = useState([]);
  const [selected, setSelected] = useState(null);
  const [replyText, setReplyText] = useState("");
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  const loadTickets = async () => {
    setLoading(true);
    try {
      const res = await api.get("/support/admin/tickets");
      const list = Array.isArray(res.data) ? res.data : [];
      setTickets(list);
      if (initialTicketRef && !selected) {
        const match = list.find((t) => t.referenceCode === initialTicketRef);
        if (match) setSelected(match);
      } else if (selected) {
        const updated = list.find((t) => t.id === selected.id);
        if (updated) setSelected(updated);
      }
    } catch (err) {
      toast.error(err?.response?.data?.message || "Failed to load support tickets");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadTickets();
  }, []);

  const handleReply = async (e) => {
    e.preventDefault();
    if (!selected || !replyText.trim()) return;
    setSubmitting(true);
    try {
      const res = await api.post(`/support/admin/tickets/${selected.id}/reply`, { reply: replyText.trim() });
      setSelected(res.data);
      setReplyText("");
      toast.success("Reply saved");
      loadTickets();
    } catch (err) {
      toast.error(err?.response?.data?.message || "Failed to send reply");
    } finally {
      setSubmitting(false);
    }
  };

  const handleStatusChange = async (newStatus) => {
    if (!selected) return;
    try {
      const res = await api.patch(`/support/admin/tickets/${selected.id}/status`, { status: newStatus });
      setSelected(res.data);
      toast.success(`Status updated to ${newStatus}`);
      loadTickets();
    } catch (err) {
      toast.error(err?.response?.data?.message || "Failed to update status");
    }
  };

  const handleRetryEmail = async () => {
    if (!selected) return;
    try {
      const res = await api.post(`/support/admin/tickets/${selected.id}/retry-email`);
      setSelected(res.data);
      toast.info(`Email retry triggered (status: ${res.data.emailStatus})`);
      loadTickets();
    } catch (err) {
      toast.error(err?.response?.data?.message || "Email retry failed");
    }
  };

  return (
    <DashboardLayout>
      <div className="max-w-6xl mx-auto space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <h1 className="text-2xl font-bold text-[#163D32] dark:text-[#F5F7F6]">Admin Support Inbox</h1>
            <p className="text-sm text-[#4B5B55] dark:text-slate-300">
              Review citizen support inquiries, update status, reply, and retry failed notifications.
            </p>
          </div>
          <button
            type="button"
            onClick={loadTickets}
            className="px-4 py-2 rounded-xl bg-[#163D32] text-white text-sm font-medium flex items-center gap-2 hover:bg-[#1F5948] transition cursor-pointer"
          >
            <RefreshCw size={15} /> Refresh
          </button>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Ticket List */}
          <div className="lg:col-span-1 rounded-2xl bg-[#FFFDF8] dark:bg-[#182C25] border border-[#DDE2DF] dark:border-[#264338] p-4 space-y-3 max-h-[70vh] overflow-y-auto">
            {loading ? (
              <p className="text-sm text-[#4B5B55] dark:text-slate-300">Loading tickets...</p>
            ) : tickets.length === 0 ? (
              <p className="text-sm text-[#4B5B55] dark:text-slate-300">No support tickets yet.</p>
            ) : (
              tickets.map((t) => (
                <button
                  key={t.id}
                  type="button"
                  onClick={() => setSelected(t)}
                  className={`w-full text-left p-3.5 rounded-xl border transition cursor-pointer ${
                    selected?.id === t.id
                      ? "bg-[#DCEBDD] dark:bg-[#1F5948] border-[#163D32] dark:border-[#DCEBDD]"
                      : "bg-white dark:bg-[#11211C] border-[#DDE2DF] dark:border-[#264338] hover:border-[#163D32]/50"
                  }`}
                >
                  <div className="flex items-center justify-between text-xs font-mono text-[#4B5B55] dark:text-slate-300">
                    <span>{t.referenceCode}</span>
                    <span className="font-semibold">{t.status}</span>
                  </div>
                  <p className="text-sm font-semibold text-[#18332B] dark:text-white mt-1 truncate">{t.subject}</p>
                  <p className="text-xs text-[#4B5B55] dark:text-slate-300 truncate">{t.name} ({t.email})</p>
                </button>
              ))
            )}
          </div>

          {/* Ticket Detail */}
          <div className="lg:col-span-2 rounded-2xl bg-[#FFFDF8] dark:bg-[#182C25] border border-[#DDE2DF] dark:border-[#264338] p-6">
            {!selected ? (
              <div className="text-center py-12 text-sm text-[#4B5B55] dark:text-slate-300">
                Select a support ticket from the list to inspect and reply.
              </div>
            ) : (
              <div className="space-y-5">
                <div className="flex flex-wrap items-start justify-between gap-3 border-b border-[#DDE2DF] dark:border-[#264338] pb-4">
                  <div>
                    <span className="text-xs font-mono text-[#1F5948] dark:text-emerald-300">{selected.referenceCode}</span>
                    <h2 className="text-lg font-bold text-[#18332B] dark:text-white">{selected.subject}</h2>
                    <p className="text-sm text-[#4B5B55] dark:text-slate-300">From: {selected.name} &lt;{selected.email}&gt;</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <select
                      aria-label="Ticket status"
                      value={selected.status}
                      onChange={(e) => handleStatusChange(e.target.value)}
                      className="px-3 py-1.5 rounded-lg border border-[#DDE2DF] dark:border-[#264338] bg-white dark:bg-[#11211C] text-sm"
                    >
                      <option value="OPEN">OPEN</option>
                      <option value="IN_PROGRESS">IN_PROGRESS</option>
                      <option value="REPLIED">REPLIED</option>
                      <option value="CLOSED">CLOSED</option>
                    </select>
                  </div>
                </div>

                <div className="p-4 rounded-xl bg-[#F7F1E6] dark:bg-[#11211C] text-sm text-[#18332B] dark:text-slate-100 whitespace-pre-wrap">
                  {selected.message}
                </div>

                <div className="flex items-center justify-between text-xs p-3 rounded-xl bg-white dark:bg-[#11211C] border border-[#DDE2DF] dark:border-[#264338]">
                  <span className="flex items-center gap-1.5">
                    {selected.emailStatus === "SENT" ? (
                      <CheckCircle2 size={14} className="text-emerald-600" />
                    ) : (
                      <AlertCircle size={14} className="text-amber-600" />
                    )}
                    Notification Email Status: <strong>{selected.emailStatus}</strong>
                  </span>
                  {selected.emailStatus !== "SENT" && (
                    <button
                      type="button"
                      onClick={handleRetryEmail}
                      className="px-3 py-1 rounded-lg bg-[#DCEBDD] text-[#163D32] font-semibold hover:bg-[#c5ddc6] cursor-pointer flex items-center gap-1"
                    >
                      <Mail size={13} /> Retry Email
                    </button>
                  )}
                </div>

                {selected.adminReply && (
                  <div className="p-4 rounded-xl bg-emerald-50 dark:bg-emerald-950/30 border border-emerald-200 dark:border-emerald-800 space-y-1">
                    <p className="text-xs font-semibold text-emerald-800 dark:text-emerald-300">
                      Previous Reply ({selected.repliedBy || "admin"})
                    </p>
                    <p className="text-sm text-[#18332B] dark:text-slate-100">{selected.adminReply}</p>
                  </div>
                )}

                <form onSubmit={handleReply} className="space-y-3">
                  <label className="block text-sm font-medium text-[#18332B] dark:text-slate-200">
                    Admin Reply
                  </label>
                  <textarea
                    rows={3}
                    value={replyText}
                    onChange={(e) => setReplyText(e.target.value)}
                    placeholder="Write your response to this ticket..."
                    className="w-full p-3 rounded-xl border border-[#DDE2DF] dark:border-[#264338] bg-white dark:bg-[#11211C] text-sm"
                  />
                  <button
                    type="submit"
                    disabled={submitting || !replyText.trim()}
                    className="px-4 py-2 rounded-xl bg-[#163D32] text-white text-sm font-semibold hover:bg-[#1F5948] disabled:opacity-50 flex items-center gap-2 cursor-pointer"
                  >
                    <Send size={14} /> {submitting ? "Saving..." : "Send Reply"}
                  </button>
                </form>
              </div>
            )}
          </div>
        </div>
      </div>
    </DashboardLayout>
  );
};

export default SupportInbox;
