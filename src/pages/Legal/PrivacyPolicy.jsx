import { Link } from "react-router-dom";
import { Shield, ArrowLeft } from "lucide-react";

export default function PrivacyPolicy() {
  return (
    <div className="min-h-screen bg-[#FAF8F2] dark:bg-[#0D1915] flex items-center justify-center p-6">
      <div className="w-full max-w-2xl bg-[#FFFDF8] dark:bg-[#11201B] rounded-3xl p-8 shadow-xl border border-[#E6E1D8] dark:border-emerald-900/40">
        <div className="flex items-center gap-4 border-b border-[#E6E1D8] dark:border-emerald-900/40 pb-6">
          <div className="p-3 bg-[#DCEBDD] text-[#163D32] rounded-2xl">
            <Shield size={32} />
          </div>
          <div>
            <h1 className="text-3xl font-bold text-[#163D32] dark:text-white">Privacy Policy</h1>
            <p className="text-[#65736D] dark:text-slate-400 text-sm">Last updated: December 2026</p>
          </div>
        </div>

        <div className="mt-6 space-y-4 text-slate-600 leading-relaxed max-h-[350px] overflow-y-auto pr-2">
          <h3 className="font-semibold text-slate-800 text-lg">1. Data Collection</h3>
          <p>
            We collect personal details (name, email, mobile) and the description of complaints you submit. If you upload evidence files, they are securely stored and analyzed for OCR verification.
          </p>

          <h3 className="font-semibold text-slate-800 text-lg">2. Preliminary Guidance Warning</h3>
          <p className="font-medium text-amber-700 bg-amber-50 p-3 rounded-lg border border-amber-100">
            ARAM provides preliminary complaint guidance only. It does not replace police, court, lawyer, or official authority.
          </p>

          <h3 className="font-semibold text-slate-800 text-lg">3. Privacy Constraints &amp; Women-Safety Protection</h3>
          <p>
            Public Users can set their Identity Visibility to <strong>VISIBLE</strong>, <strong>PARTIAL</strong>, or <strong>HIDDEN</strong>. Women-safety and sensitive harassment complaints default to <strong>HIDDEN</strong> identity visibility and female/trained guide matching. Detected PII (Aadhaar, PAN, mobile numbers, bank details, UPI IDs) is masked before OCR logging and guide review.
          </p>

          <h3 className="font-semibold text-slate-800 text-lg">4. Account Deletion &amp; Data Retention</h3>
          <p>
            Requesting account deletion immediately deactivates your account and revokes active login sessions. Because complaint records and blockchain audit entries may be subject to legal retention obligations and encrypted backups, permanent erasure occurs only after applicable retention reviews are completed.
          </p>

          <h3 className="font-semibold text-slate-800 text-lg">5. Operator &amp; Grievance Officer Details</h3>
          <p className="text-sm text-amber-800 bg-amber-50 p-3 rounded-lg border border-amber-200">
            <strong>Operator Input Required Before Public Launch:</strong> Legal Entity Name: <em>[OPERATOR_INPUT_REQUIRED]</em> | Registered Address: <em>[OPERATOR_INPUT_REQUIRED]</em> | Grievance Officer Name &amp; Contact Email (DPDP Act 2023): <em>[OPERATOR_INPUT_REQUIRED]</em>.
          </p>
        </div>

        <div className="mt-8 pt-6 border-t border-[#E6E1D8] dark:border-emerald-900/40 flex justify-end">
          <Link
            to="/"
            className="flex items-center gap-2 px-6 h-12 bg-[#163D32] hover:bg-[#1F5948] text-white rounded-xl font-medium transition"
          >
            <ArrowLeft size={16} />
            Back to Home
          </Link>
        </div>
      </div>
    </div>
  );
}
