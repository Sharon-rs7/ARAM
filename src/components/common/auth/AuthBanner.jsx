import React, { useState, useEffect } from "react";
import Logo from "@/components/common/Logo";
import { Shield, Scale, Languages, CheckCircle2, Info } from "lucide-react";
import { useLanguage } from "@/context/LanguageContext";

const AuthBanner = () => {
  const { t } = useLanguage();

  const slides = [
    {
      badge: t("auth.banner.slide1Badge", "Calm Step-by-Step Guidance"),
      title: t("auth.banner.slide1Title", "Clear Grievance Assistance When You Need It Most"),
      desc: t("auth.banner.slide1Desc", "Organize your situation, understand general statutory options, and prepare structured drafts in English, Tamil, Hindi, or Tanglish."),
      icon: Scale,
    },
    {
      badge: t("auth.banner.slide2Badge", "Privacy & Protection"),
      title: t("auth.banner.slide2Title", "Private Case Records & Protected Evidence"),
      desc: t("auth.banner.slide2Desc", "Your complaints, documents, and sensitive identity details remain restricted to your account and authorized case reviewers."),
      icon: Shield,
    },
    {
      badge: t("auth.banner.slide3Badge", "Accessible Multilingual Support"),
      title: t("auth.banner.slide3Title", "Designed for Clarity in Your Preferred Language"),
      desc: t("auth.banner.slide3Desc", "Simple guided steps and plain-language explanations without intimidating jargon."),
      icon: Languages,
    }
  ];

  const [currentSlide, setCurrentSlide] = useState(0);

  useEffect(() => {
    const timer = setInterval(() => {
      setCurrentSlide((prev) => (prev + 1) % slides.length);
    }, 7000);
    return () => clearInterval(timer);
  }, [slides.length]);

  const active = slides[currentSlide];
  const Icon = active.icon;

  const trustPoints = [
    t("auth.banner.trust1", "Plain-language grievance drafting & preparation"),
    t("auth.banner.trust2", "Role-restricted access & encrypted evidence storage"),
    t("auth.banner.trust3", "Free public guidance chatbot available without sign-in")
  ];

  return (
    <aside className="relative hidden lg:flex flex-col justify-between p-8 xl:p-12 bg-[#0F2744] text-white w-[46%] xl:w-[48%] min-h-screen border-r border-[#1E3A5F]">
      {/* Top Header: Brand & Experimental Notice Tag */}
      <div className="relative z-10">
        <div className="flex items-center justify-between gap-3">
          <Logo size="lg" light={true} />
          <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#16365C] border border-teal-400/30 text-[11px] font-semibold text-teal-200 whitespace-nowrap">
            <span className="w-2 h-2 rounded-full bg-[#0D9488]" />
            <span>{t("auth.banner.govtTag", "Experimental Civic Platform")}</span>
          </div>
        </div>
        <p className="mt-2 text-xs font-medium text-slate-300 leading-relaxed">
          {t("auth.banner.copilotDesc", "Accessible Rights & Assistance Management — Grievance Support Workspace")}
        </p>
      </div>

      {/* Center: Calm Information Card */}
      <div className="relative z-10 my-auto py-4">
        <div className="p-6 xl:p-7 rounded-2xl bg-[#163254] border border-[#244770] shadow-sm">
          <div className="inline-flex items-center gap-2 px-2.5 py-1 rounded-full bg-[#0D9488]/20 border border-[#0D9488]/40 text-[11px] font-semibold text-teal-200 uppercase tracking-wider mb-4">
            <span>{active.badge}</span>
          </div>

          <div className="flex items-start gap-4">
            <div className="w-12 h-12 rounded-xl bg-[#0D9488]/20 border border-[#0D9488]/40 flex items-center justify-center text-teal-300 shrink-0">
              <Icon size={24} />
            </div>

            <div className="flex-1 min-w-0">
              <h2 className="text-xl xl:text-2xl font-bold tracking-tight text-white leading-snug">
                {active.title}
              </h2>
              <p className="mt-2 text-xs xl:text-sm text-slate-200 leading-relaxed">
                {active.desc}
              </p>
            </div>
          </div>

          {/* Slide Dots */}
          <div className="flex items-center gap-2 mt-6 pt-4 border-t border-white/10">
            {slides.map((_, idx) => (
              <button
                key={idx}
                type="button"
                onClick={() => setCurrentSlide(idx)}
                className={`h-2 rounded-full transition-all duration-200 cursor-pointer ${
                  currentSlide === idx
                    ? "w-7 bg-[#0D9488]"
                    : "w-2 bg-white/25 hover:bg-white/45"
                }`}
                aria-label={`Slide ${idx + 1}`}
              />
            ))}
            <span className="ml-auto text-[11px] font-medium text-slate-300">
              {currentSlide + 1} {t("auth.banner.of", "of")} {slides.length}
            </span>
          </div>
        </div>

        {/* Calm Key Points */}
        <div className="grid grid-cols-1 gap-2 mt-5">
          {trustPoints.map((pt, i) => (
            <div key={i} className="flex items-center gap-2.5 text-xs text-slate-200 font-medium">
              <CheckCircle2 size={15} className="text-[#2DD4BF] shrink-0" />
              <span>{pt}</span>
            </div>
          ))}
        </div>

        {/* Clear Experimental Platform Disclaimer */}
        <div className="mt-5 p-3.5 rounded-xl bg-[#0B1D33] border border-[#244770] flex items-start gap-2.5 text-[11px] text-slate-300 leading-relaxed">
          <Info size={15} className="text-amber-300 shrink-0 mt-0.5" />
          <span>
            ARAM is an experimental grievance assistance and informational platform. It is not a law firm, lawyer, government authority, or official complaint filing service.
          </span>
        </div>
      </div>

      {/* Bottom Footer Details */}
      <div className="relative z-10 pt-4 border-t border-white/10 flex items-center justify-between gap-2 text-[11px] text-slate-300 font-medium">
        <span>
          {t("auth.banner.officialSupport", "Support:")} <strong className="text-white">ouraramsupport@gmail.com</strong>
        </span>
        <span className="text-slate-400">Experimental Release</span>
      </div>
    </aside>
  );
};

export default AuthBanner;
