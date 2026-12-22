import Logo from "@/components/common/Logo";
import { ShieldCheck } from "lucide-react";
import { useLanguage } from "@/context/LanguageContext";

const AuthLayout = ({ children }) => {
  const { t } = useLanguage();

  return (
    <main className="min-h-screen w-full flex flex-col justify-between bg-[#F8FAFC] dark:bg-[#0B1523] text-[#0F2744] dark:text-slate-100 transition-colors duration-200 font-sans selection:bg-[#0F2744] selection:text-white px-4 py-5 sm:px-6 sm:py-8">
      {/* Clean Top Brand Bar */}
      <header className="w-full max-w-[460px] mx-auto flex items-center justify-between gap-3">
        <Logo size="md" />
        <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-teal-50 dark:bg-teal-950/60 border border-teal-200 dark:border-teal-800/50 text-[11px] font-semibold text-[#0F2744] dark:text-teal-300">
          <ShieldCheck size={13} className="text-[#0D9488] dark:text-teal-400 shrink-0" />
          <span>{t("auth.layout.mobileBadge", "Experimental Aid")}</span>
        </div>
      </header>

      {/* Centered Auth Card Container */}
      <div className="w-full max-w-[460px] mx-auto my-auto py-6">
        {children}
      </div>

      {/* Calm Experimental Platform Notice & Support Footer */}
      <footer className="w-full max-w-[520px] mx-auto text-center space-y-1.5 pt-2">
        <p className="text-[11px] text-slate-500 dark:text-slate-400 leading-relaxed">
          {t(
            "auth.layout.mobileFooter",
            "ARAM is an experimental grievance assistance and informational platform — not a law firm, government authority, or official filing portal."
          )}
        </p>
        <p className="text-[11px] text-slate-500 dark:text-slate-400">
          Support: <span className="font-semibold text-[#0F2744] dark:text-slate-200">ouraramsupport@gmail.com</span>
        </p>
      </footer>
    </main>
  );
};

export default AuthLayout;
