import AuthBanner from "@/components/common/auth/AuthBanner";
import Logo from "@/components/common/Logo";
import { ShieldCheck } from "lucide-react";
import { useLanguage } from "@/context/LanguageContext";

const AuthLayout = ({ children }) => {
  const { t } = useLanguage();

  return (
    <main className="min-h-screen w-full flex flex-col lg:flex-row bg-[#F8FAFC] dark:bg-[#0B1523] text-[#0F2744] dark:text-slate-100 transition-colors duration-200 font-sans selection:bg-[#0F2744] selection:text-white">
      {/* Left Calm Trust Panel (Desktop / Large Tablet) */}
      <AuthBanner />

      {/* Right Form & Mobile Experience Container */}
      <div className="flex-1 flex flex-col items-center justify-between lg:justify-center px-4 py-4 sm:px-8 sm:py-6 lg:px-10 lg:py-8 relative overflow-y-auto min-h-screen">
        {/* Mobile-Only Header (< lg) */}
        <header className="w-full max-w-[440px] lg:hidden flex flex-col items-center text-center pt-1 pb-3">
          <div className="flex items-center justify-between w-full mb-1.5">
            <Logo size="md" />
            <div className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-teal-50 dark:bg-teal-950/60 border border-teal-200 dark:border-teal-800/50 text-[10px] font-semibold text-[#0F2744] dark:text-teal-300 uppercase tracking-wider">
              <ShieldCheck size={12} className="text-[#0D9488] dark:text-teal-400" />
              <span>{t("auth.layout.mobileBadge", "Experimental Aid")}</span>
            </div>
          </div>
          <p className="text-[11px] text-slate-500 dark:text-slate-400 font-medium">
            {t("auth.layout.mobileSubtitle", "Experimental Grievance Assistance & Informational Platform")}
          </p>
        </header>

        {/* Main Interactive Form Card Container */}
        <div className="w-full max-w-[440px] relative z-10 my-auto py-2">
          {children}
        </div>

        {/* Mobile-Only Footer Note */}
        <footer className="w-full max-w-[440px] lg:hidden text-center text-[11px] text-slate-500 dark:text-slate-400 pt-2 pb-2">
          <span>{t("auth.layout.mobileFooter", "Experimental Platform • Not an Official Government or Legal Filing Portal")}</span>
        </footer>
      </div>
    </main>
  );
};

export default AuthLayout;
