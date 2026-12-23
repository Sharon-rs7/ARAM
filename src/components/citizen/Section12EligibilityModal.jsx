import React, { useState } from "react";
import { X, Scale, CheckCircle2, AlertCircle, PhoneCall, Building2, ShieldCheck, ArrowRight } from "lucide-react";
import { useLanguage } from "@/context/LanguageContext";
import { toast } from "sonner";

const Section12EligibilityModal = ({ isOpen, onClose, district = "Salem District", onMarkEligible }) => {
  const { t } = useLanguage();

  const [answers, setAnswers] = useState({
    isWomanOrChild: false,
    isScSt: false,
    isTraffickingOrBegar: false,
    isDisabilityOrDisaster: false,
    isIndustrialWorkman: false,
    isInCustody: false,
    isLowIncome: false
  });

  const [submitted, setSubmitted] = useState(false);

  if (!isOpen) return null;

  const isEligible = Object.values(answers).some(Boolean);

  const questions = [
    {
      id: "isWomanOrChild",
      title: t("civicFeatures.sec12Q1", "Are you a woman or a child (under 18)?"),
      lawRef: "Sec. 12(c), Legal Services Authorities Act, 1987",
      desc: "Women and children are entitled to free legal services under Section 12(c) irrespective of income."
    },
    {
      id: "isScSt",
      title: t("civicFeatures.sec12Q2", "Do you belong to a Scheduled Caste (SC) or Scheduled Tribe (ST)?"),
      lawRef: "Sec. 12(a), Legal Services Authorities Act, 1987",
      desc: "Members of SC and ST communities are statutorily covered under Section 12(a)."
    },
    {
      id: "isTraffickingOrBegar",
      title: "Are you a victim of trafficking in human beings or begar (forced labour)?",
      lawRef: "Sec. 12(b), Legal Services Authorities Act, 1987 (Art. 23)",
      desc: "Covers victims of human trafficking or begar as referred to in Article 23 of the Constitution of India."
    },
    {
      id: "isDisabilityOrDisaster",
      title: t("civicFeatures.sec12Q3", "Are you a person with disability, or a victim of mass disaster, caste atrocity, flood, or industrial disaster?"),
      lawRef: "Sec. 12(d), (e), Legal Services Authorities Act, 1987",
      desc: "Covers persons with disability under Sec. 12(d) and victims of undeserved want (mass/industrial disaster, ethnic violence, flood, drought, earthquake) under Sec. 12(e)."
    },
    {
      id: "isIndustrialWorkman",
      title: "Are you an industrial workman?",
      lawRef: "Sec. 12(f), Legal Services Authorities Act, 1987",
      desc: "Industrial workmen are eligible for free legal services under Section 12(f)."
    },
    {
      id: "isInCustody",
      title: "Are you a person in custody (including protective home, juvenile home, or psychiatric hospital)?",
      lawRef: "Sec. 12(g), Legal Services Authorities Act, 1987",
      desc: "Persons in custody, including in a protective home, juvenile home, or psychiatric hospital/nursing home, are covered under Section 12(g)."
    },
    {
      id: "isLowIncome",
      title: t("civicFeatures.sec12Q4", "Is your annual family income below ₹3,00,000 (Tamil Nadu TNSLSA threshold)?"),
      lawRef: "Sec. 12(h), Legal Services Authorities Act, 1987 (TN State Limit)",
      desc: "General category citizens with annual income below the State-prescribed limit (₹3,00,000 in Tamil Nadu, subject to current TNSLSA rules) qualify under Section 12(h)."
    }
  ];

  const handleToggle = (id) => {
    setAnswers((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const handleSubmit = () => {
    setSubmitted(true);
    if (isEligible && onMarkEligible) {
      onMarkEligible(true);
      toast.success("Self-declared eligibility noted (subject to DLSA document verification).");
    }
  };

  const handleReset = () => {
    setAnswers({
      isWomanOrChild: false,
      isScSt: false,
      isTraffickingOrBegar: false,
      isDisabilityOrDisaster: false,
      isIndustrialWorkman: false,
      isInCustody: false,
      isLowIncome: false
    });
    setSubmitted(false);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-xs p-4 overflow-y-auto">
      <div className="bg-[#FAF8F2] dark:bg-slate-900 rounded-3xl border border-[#E6E1D8] dark:border-slate-700 shadow-2xl max-w-xl w-full overflow-hidden my-auto flex flex-col">

        {/* Header */}
        <div className="p-5 sm:p-6 bg-[#163D32] text-white flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-white/10 flex items-center justify-center text-amber-300">
              <Scale size={20} />
            </div>
            <div>
              <h2 className="text-base sm:text-lg font-bold tracking-tight">
                {t("civicFeatures.sec12Title", "NALSA Section 12 Legal Aid Self-Check")}
              </h2>
              <p className="text-xs text-white/80">
                {t("civicFeatures.sec12Sub", "Preliminary self-assessment under the Legal Services Authorities Act, 1987 (not an official DLSA certification).")}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="w-8 h-8 rounded-full bg-white/10 hover:bg-white/20 flex items-center justify-center text-white/80 hover:text-white transition cursor-pointer"
          >
            <X size={18} />
          </button>
        </div>

        {/* Content Body */}
        <div className="p-6 space-y-6 overflow-y-auto max-h-[75vh]">

          {!submitted ? (
            <div className="space-y-4">
              <p className="text-sm text-[#3F4E48] dark:text-slate-300 leading-relaxed">
                Under <strong>Section 12 of the Legal Services Authorities Act, 1987</strong>, citizens in the categories below may apply for free legal services through the District Legal Services Authority (DLSA). Select any that apply for a <strong>preliminary self-declared check</strong>:
              </p>

              <div className="space-y-3">
                {questions.map((q) => {
                  const checked = answers[q.id];
                  return (
                    <div
                      key={q.id}
                      onClick={() => handleToggle(q.id)}
                      className={`p-4 rounded-2xl border transition duration-150 cursor-pointer flex items-start gap-3.5 ${
                        checked
                          ? "bg-emerald-50/80 dark:bg-emerald-950/40 border-emerald-400 text-emerald-950 dark:text-emerald-100 shadow-2xs"
                          : "bg-white dark:bg-slate-800 border-[#E6E1D8] dark:border-slate-700 text-slate-800 dark:text-slate-100 hover:border-[#163D32]/40"
                      }`}
                    >
                      <div className={`w-5 h-5 rounded-md border flex items-center justify-center mt-0.5 transition shrink-0 ${
                        checked ? "bg-[#163D32] border-[#163D32] text-white" : "border-slate-300 dark:border-slate-600 bg-white dark:bg-slate-900"
                      }`}>
                        {checked && <CheckCircle2 size={14} />}
                      </div>

                      <div className="space-y-1">
                        <p className="text-sm font-semibold">{q.title}</p>
                        <p className="text-xs text-[#55635D] dark:text-slate-400">{q.desc}</p>
                        <span className="inline-block text-xs font-mono text-[#1F5948] dark:text-emerald-300 bg-[#DCEBDD]/60 dark:bg-emerald-900/50 px-2 py-0.5 rounded">
                          {q.lawRef}
                        </span>
                      </div>
                    </div>
                  );
                })}
              </div>

              <div className="pt-2">
                <button
                  type="button"
                  onClick={handleSubmit}
                  className="w-full py-3 rounded-2xl bg-[#163D32] hover:bg-[#1F5948] text-white text-sm font-semibold transition shadow-xs flex items-center justify-center gap-2 cursor-pointer"
                >
                  <span>{t("civicFeatures.btnCheckSec12", "Check Preliminary Eligibility")}</span>
                  <ArrowRight size={16} />
                </button>
              </div>
            </div>
          ) : (
            <div className="space-y-5">
              {isEligible ? (
                <div className="p-6 rounded-3xl bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-800 text-emerald-950 dark:text-emerald-100 space-y-4">
                  <div className="flex items-center gap-3">
                    <div className="w-12 h-12 rounded-2xl bg-emerald-700 text-white flex items-center justify-center shadow-xs">
                      <ShieldCheck size={24} />
                    </div>
                    <div>
                      <span className="text-xs font-semibold uppercase tracking-wider px-2.5 py-0.5 rounded-full bg-emerald-200 dark:bg-emerald-800 text-emerald-900 dark:text-emerald-100">
                        Self-Declared Preliminary Match
                      </span>
                      <h3 className="text-base font-bold text-emerald-900 dark:text-emerald-100 mt-1">
                        {t("civicFeatures.sec12Eligible", "Likely Eligible — Pending DLSA Verification")}
                      </h3>
                    </div>
                  </div>

                  <p className="text-sm text-emerald-900 dark:text-emerald-200 leading-relaxed">
                    {t("civicFeatures.sec12EligibleDesc", "Based on your self-declared answers, you appear to meet Section 12 criteria. Official eligibility is verified only by the District Legal Services Authority (DLSA) after reviewing your supporting documents.")}
                  </p>

                  <div className="p-4 rounded-2xl bg-white/90 dark:bg-slate-800 border border-emerald-200/80 dark:border-slate-700 space-y-2 text-sm">
                    <div className="flex items-center gap-2 font-semibold text-slate-900 dark:text-white">
                      <Building2 size={15} className="text-emerald-700 dark:text-emerald-400" />
                      <span>{district} District Legal Services Authority (DLSA)</span>
                    </div>
                    <p className="text-xs text-slate-600 dark:text-slate-300">
                      Contact your local DLSA at the District Court Complex with your ID and supporting certificates for formal verification.
                    </p>
                    <div className="flex items-center gap-2 font-mono text-emerald-800 dark:text-emerald-300 font-semibold pt-1">
                      <PhoneCall size={14} />
                      <span>NALSA Legal Aid Helpline: 15100</span>
                    </div>
                  </div>
                </div>
              ) : (
                <div className="p-6 rounded-3xl bg-amber-50 dark:bg-amber-950/30 border border-amber-200 dark:border-amber-800 text-amber-950 dark:text-amber-100 space-y-4">
                  <div className="flex items-center gap-3">
                    <div className="w-12 h-12 rounded-2xl bg-amber-600 text-white flex items-center justify-center shadow-xs">
                      <AlertCircle size={24} />
                    </div>
                    <div>
                      <span className="text-xs font-semibold uppercase tracking-wider px-2.5 py-0.5 rounded-full bg-amber-200 dark:bg-amber-800 text-amber-950 dark:text-amber-100">
                        Preliminary Notice
                      </span>
                      <h3 className="text-base font-bold text-amber-950 dark:text-amber-100 mt-1">
                        {t("civicFeatures.sec12NotEligible", "Standard Informational Guidance")}
                      </h3>
                    </div>
                  </div>

                  <p className="text-sm text-amber-900 dark:text-amber-200 leading-relaxed">
                    {t("civicFeatures.sec12NotEligibleDesc", "Based on your self-declared answers, you may not fall under Section 12 free court-counsel categories, though you can still confirm directly with DLSA (15100). ARAM informational guidance remains free.")}
                  </p>
                </div>
              )}

              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={handleReset}
                  className="flex-1 py-2.5 rounded-xl border border-[#E6E1D8] dark:border-slate-700 bg-white dark:bg-slate-800 text-sm font-semibold text-[#18332B] dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-slate-700 transition cursor-pointer"
                >
                  Recalculate
                </button>
                <button
                  type="button"
                  onClick={onClose}
                  className="flex-1 py-2.5 rounded-xl bg-[#163D32] hover:bg-[#1F5948] text-white text-sm font-semibold transition cursor-pointer"
                >
                  Done
                </button>
              </div>
            </div>
          )}

        </div>

      </div>
    </div>
  );
};

export default Section12EligibilityModal;
