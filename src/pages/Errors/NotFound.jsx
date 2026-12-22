import { Link } from "react-router-dom";
import { HelpCircle, ArrowLeft } from "lucide-react";

export default function NotFound() {
  return (
    <div className="min-h-screen bg-[#FAF8F2] dark:bg-[#0D1915] flex items-center justify-center p-6">
      <div className="w-full max-w-md bg-[#FFFDF8] dark:bg-[#11201B] rounded-3xl p-8 shadow-xl text-center border border-[#E6E1D8] dark:border-emerald-900/40">
        <div className="w-20 h-20 bg-[#DCEBDD] text-[#163D32] rounded-full flex items-center justify-center mx-auto mb-6">
          <HelpCircle size={40} />
        </div>
        <h1 className="text-4xl font-extrabold text-[#163D32] dark:text-white mb-2">404</h1>
        <h2 className="text-xl font-bold text-[#18332B] dark:text-slate-200 mb-4">Page Not Found</h2>
        <p className="text-[#65736D] dark:text-slate-400 mb-8 leading-relaxed">
          The page you are looking for does not exist or has been moved.
        </p>
        <Link
          to="/"
          className="inline-flex items-center justify-center gap-2 h-14 px-8 w-full bg-[#163D32] text-white rounded-xl hover:bg-[#1F5948] font-semibold transition shadow-lg"
        >
          <ArrowLeft size={18} />
          Go to Home
        </Link>
      </div>
    </div>
  );
}
