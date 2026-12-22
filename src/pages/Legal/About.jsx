import { Link } from "react-router-dom";
import Navbar from "@/components/common/Navbar";
import Footer from "@/components/common/Footer";
import { Shield, Scale, FileText, ArrowRight } from "lucide-react";

export default function About() {
  return (
    <div className="min-h-screen flex flex-col bg-[#FEFDFA] text-[#18332B]">
      <Navbar />
      <main className="flex-1 pt-28 pb-16 px-4 sm:px-6 lg:px-8 max-w-5xl mx-auto w-full space-y-10">
        <div className="space-y-4">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-[#DCEBDD] text-[#163D32] text-xs font-bold uppercase tracking-wider">
            <Scale size={14} /> About ARAM Legal Aid Platform
          </div>
          <h1 className="text-3xl sm:text-4xl font-black text-[#163D32] tracking-tight">
            Citizen-First Bilingual Legal Aid &amp; Grievance Redressal
          </h1>
          <p className="text-base text-[#4A5D56] leading-relaxed">
            ARAM (அறம்) connects citizens across Tamil Nadu with statutory information, AI-assisted intake triage,
            verified district legal guides, and district administration oversight.
          </p>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          <div className="p-6 rounded-2xl bg-white border border-[#E6E1D8] shadow-xs space-y-3">
            <Shield className="text-[#12805A]" size={24} />
            <h2 className="font-bold text-lg text-[#163D32]">Privacy &amp; PII Masking</h2>
            <p className="text-sm text-[#4A5D56]">
              Citizen privacy controls allow VISIBLE, PARTIAL, or HIDDEN identity modes alongside automated Aadhaar,
              mobile, PAN, and UPI redaction in OCR logs.
            </p>
          </div>
          <div className="p-6 rounded-2xl bg-white border border-[#E6E1D8] shadow-xs space-y-3">
            <FileText className="text-[#12805A]" size={24} />
            <h2 className="font-bold text-lg text-[#163D32]">Fail-Closed Legal Guidance</h2>
            <p className="text-sm text-[#4A5D56]">
              Statutory references are checked against retrieved corpus documents and clearly separated from general legal
              information. Responses do not replace advice from a qualified advocate.
            </p>
          </div>
          <div className="p-6 rounded-2xl bg-white border border-[#E6E1D8] shadow-xs space-y-3">
            <Scale className="text-[#12805A]" size={24} />
            <h2 className="font-bold text-lg text-[#163D32]">District-Isolated Governance</h2>
            <p className="text-sm text-[#4A5D56]">
              Every district grievance is routed within strict regional access boundaries so citizens receive local,
              accountable support.
            </p>
          </div>
        </div>

        <div>
          <Link
            to="/citizen/chatbot"
            className="inline-flex items-center gap-2 px-6 py-3 rounded-xl bg-[#163D32] hover:bg-[#1F5948] text-white text-sm font-bold transition"
          >
            <span>Open Legal Aid Assistant</span>
            <ArrowRight size={16} />
          </Link>
        </div>
      </main>
      <Footer />
    </div>
  );
}
