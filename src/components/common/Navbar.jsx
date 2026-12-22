import { useState, useEffect, useRef } from "react";
import { Link, useLocation } from "react-router-dom";
import Logo from "@/components/common/Logo";
import { 
  Menu, X, Shield, Globe, Award, Sparkles, LogIn, ChevronDown, Check,
  Sun, Moon, Search, User
} from "lucide-react";
import { useAuth } from "@/context/AuthContext";
import { useLanguage } from "@/context/LanguageContext";
import { useTheme } from "@/context/ThemeContext";

const Navbar = () => {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [langMenuOpen, setLangMenuOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const langMenuRef = useRef(null);
  const location = useLocation();
  const { user } = useAuth();
  const { resolvedTheme, setMode } = useTheme();
  const { language, changeLanguage, availableLanguages, t } = useLanguage();

  useEffect(() => {
    const handleScroll = () => {
      setScrolled(window.scrollY > 20);
    };
    window.addEventListener("scroll", handleScroll);
    return () => window.removeEventListener("scroll", handleScroll);
  }, []);

  // Close menus on outside click or route change
  useEffect(() => {
    setMobileMenuOpen(false);
    setLangMenuOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    const handleClickOutside = (e) => {
      if (langMenuRef.current && !langMenuRef.current.contains(e.target)) {
        setLangMenuOpen(false);
      }
    };
    if (langMenuOpen) {
      document.addEventListener("mousedown", handleClickOutside);
    }
    return () => document.removeEventListener("mousedown", handleClickOutside);
  }, [langMenuOpen]);

  const navLinks = [
    { name: t("nav.home", "Home"), href: "/" },
    { name: t("nav.howItWorks", "How ARAM Works"), href: "/#how-it-works" },
    { name: t("nav.services", "Services"), href: "/#services" },
    { name: t("nav.trackCase", "Track Case"), href: "/track-complaint" },
    { name: t("nav.contact", "Contact"), href: "/#contact" },
  ];

  return (
    <nav className={`fixed top-0 left-0 right-0 z-50 transition-all duration-300 ${
      scrolled 
        ? "bg-[#FEFDFA]/95 backdrop-blur-md shadow-xs border-b border-[#E6E1D8]" 
        : "bg-[#FEFDFA]/80 backdrop-blur-xs"
    }`}>
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between h-20">
          
          <Logo size="md" />

          {/* Desktop Nav Links */}
          <div className="hidden lg:flex items-center gap-6 xl:gap-7">
            {navLinks.map((link) => {
              const isHash = link.href.includes("#");
              const isActive = location.pathname === link.href;
              return isHash ? (
                <a
                  key={link.name}
                  href={link.href}
                  className="text-xs font-bold uppercase tracking-wider transition hover:text-[#1F5948] text-[#65736D]"
                >
                  {link.name}
                </a>
              ) : (
                <Link
                  key={link.name}
                  to={link.href}
                  className={`text-xs font-bold uppercase tracking-wider transition hover:text-[#1F5948] ${
                    isActive ? "text-[#163D32] border-b-2 border-[#163D32] pb-1" : "text-[#65736D]"
                  }`}
                >
                  {link.name}
                </Link>
              );
            })}
          </div>

          {/* Language & Actions */}
          <div className="hidden lg:flex items-center gap-3">
            {/* Ask ARAM AI primary pill */}
            <Link
              to="/citizen/chatbot"
              className="px-4 py-2 rounded-full bg-[#12805A] hover:bg-[#0D6245] text-white text-xs font-bold flex items-center gap-1.5 shadow-sm transition hover:shadow-md cursor-pointer"
            >
              <Sparkles size={14} className="text-[#A3E5C9]" />
              <span>{t("nav.askAi", "Ask ARAM AI")}</span>
            </Link>

            {/* Search Button */}
            <Link
              to="/citizen/chatbot"
              className="p-2 rounded-full text-[#163D32] hover:bg-[#DCEBDD]/40 transition cursor-pointer"
              title="Search legal aid topics"
              aria-label="Search"
            >
              <Search size={18} />
            </Link>

            {/* Language dropdown */}
            <div className="relative" ref={langMenuRef}>
              <button
                type="button"
                onClick={() => setLangMenuOpen(!langMenuOpen)}
                className="flex items-center gap-2 px-3.5 py-2 rounded-full border border-[#DDE2DF] bg-[#FFFDF8] text-xs font-bold text-[#18332B] hover:bg-[#DCEBDD]/40 transition shadow-2xs cursor-pointer min-h-[38px]"
                aria-label="Select platform language"
              >
                <span>{availableLanguages.find(l => l.code === language)?.label || "English"}</span>
                <ChevronDown size={13} className={`transition-transform duration-200 ${langMenuOpen ? "rotate-180" : ""}`} />
              </button>

              {langMenuOpen && (
                <div className="absolute right-0 mt-2 w-48 rounded-2xl bg-[#FFFDF8] border border-[#E6E1D8] shadow-xl py-2 z-50 animate-in fade-in zoom-in-95 duration-150">
                  <div className="px-3 py-1.5 text-[10px] font-black uppercase tracking-wider text-[#65736D] border-b border-[#E6E1D8]/60">
                    Choose Language / மொழி
                  </div>
                  {availableLanguages.map((l) => (
                    <button
                      key={l.code}
                      onClick={() => {
                        changeLanguage(l.code);
                        setLangMenuOpen(false);
                      }}
                      className={`w-full text-left px-4 py-2.5 text-xs font-medium transition flex items-center justify-between cursor-pointer ${
                        language === l.code ? "bg-[#DCEBDD]/60 text-[#163D32] font-bold" : "text-[#18332B] hover:bg-[#DCEBDD]/30"
                      }`}
                    >
                      <span className="flex items-center gap-2">
                        <span className="font-semibold">{l.nativeLabel}</span>
                        <span className="text-[11px] text-[#65736D]">({l.label})</span>
                      </span>
                      {language === l.code && <Check size={14} className="text-[#163D32] shrink-0" />}
                    </button>
                  ))}
                </div>
              )}
            </div>

            {/* Light / Dark Mode Toggle Button */}
            <button
              type="button"
              onClick={() => setMode(resolvedTheme === "dark" ? "LIGHT" : "DARK")}
              className="p-2.5 rounded-full border border-[#DDE2DF] bg-[#FFFDF8] text-[#163D32] hover:bg-[#DCEBDD]/40 transition cursor-pointer flex items-center justify-center shadow-2xs min-h-[38px] min-w-[38px]"
              title={resolvedTheme === "dark" ? "Switch to Light Mode" : "Switch to Dark Mode"}
              aria-label="Toggle theme"
            >
              {resolvedTheme === "dark" ? (
                <Sun size={16} className="text-[#C58A25]" />
              ) : (
                <Moon size={16} className="text-[#163D32]" />
              )}
            </button>

            {user ? (
              <Link
                to={user.role === "ADMIN" ? "/admin/dashboard" : user.role === "VOLUNTEER" || user.role === "GUIDE" ? "/guide/dashboard" : "/citizen/dashboard"}
                className="px-5 py-2.5 rounded-full bg-[#0D3B2E] hover:bg-[#165340] text-white font-bold text-xs flex items-center gap-2 shadow-sm transition"
              >
                <span>{t("nav.dashboard", "Dashboard")}</span>
                <User size={15} />
              </Link>
            ) : (
              <Link
                to="/login"
                className="px-5 py-2.5 rounded-full bg-[#0D3B2E] hover:bg-[#165340] text-white font-bold text-xs flex items-center gap-2 shadow-sm transition"
              >
                <span>{t("nav.signIn", "Sign In")}</span>
                <User size={15} />
              </Link>
            )}
          </div>

          {/* Mobile & Tablet top actions & hamburger */}
          <div className="lg:hidden flex items-center gap-2">
            {/* Quick Mobile Theme Button */}
            <button
              type="button"
              onClick={() => setMode(resolvedTheme === "dark" ? "LIGHT" : "DARK")}
              className="p-2 rounded-xl border border-[#E6E1D8] bg-[#FFFDF8] text-[#163D32] min-h-[40px] min-w-[40px] flex items-center justify-center cursor-pointer shadow-2xs"
              aria-label="Toggle color theme"
            >
              {resolvedTheme === "dark" ? <Sun size={15} className="text-[#C58A25]" /> : <Moon size={15} className="text-[#163D32]" />}
            </button>

            {/* Mobile hamburger */}
            <button
              type="button"
              onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
              className="p-2 rounded-xl border border-[#E6E1D8] bg-[#FFFDF8] text-[#163D32] hover:bg-[#DCEBDD]/40 min-h-[40px] min-w-[40px] flex items-center justify-center cursor-pointer shadow-2xs"
              aria-label={mobileMenuOpen ? "Close navigation menu" : "Open navigation menu"}
              aria-expanded={mobileMenuOpen}
            >
              {mobileMenuOpen ? <X size={22} /> : <Menu size={22} />}
            </button>
          </div>

        </div>
      </div>

      {/* Mobile / Tablet Drawer Menu */}
      {mobileMenuOpen && (
        <div className="lg:hidden bg-[#FFFDF8] border-b border-[#E6E1D8] px-5 pt-3 pb-6 space-y-4 shadow-xl animate-in slide-in-from-top-3 duration-200">
          
          {/* Trilingual Mobile Selector Pill Bar */}
          <div className="space-y-1.5">
            <div className="text-[10px] font-black uppercase tracking-wider text-[#65736D]">
              Platform Language / மொழி
            </div>
            <div className="flex items-center gap-1.5 p-1 rounded-2xl bg-[#F7F1E6] border border-[#E6E1D8]">
              {availableLanguages.map((l) => (
                <button
                  key={l.code}
                  type="button"
                  onClick={() => {
                    changeLanguage(l.code);
                  }}
                  className={`flex-1 py-2 text-xs font-bold rounded-xl transition cursor-pointer text-center min-h-[36px] flex items-center justify-center gap-1 ${
                    language === l.code
                      ? "bg-[#163D32] text-white shadow-xs"
                      : "text-[#18332B] hover:bg-white/70"
                  }`}
                >
                  <span>{l.nativeLabel}</span>
                  {language === l.code && <Check size={11} className="text-[#DCEBDD]" />}
                </button>
              ))}
            </div>
          </div>

          {/* Navigation Links */}
          <div className="space-y-1 pt-1 border-t border-[#E6E1D8]/60">
            {navLinks.map((link) => {
              const isHash = link.href.includes("#");
              const isActive = location.pathname === link.href;
              return isHash ? (
                <a
                  key={link.name}
                  href={link.href}
                  onClick={() => setMobileMenuOpen(false)}
                  className="block py-2.5 px-3 rounded-xl text-xs font-bold uppercase tracking-wider transition min-h-[44px] flex items-center text-[#18332B] hover:bg-[#F7F1E6] hover:text-[#1F5948]"
                >
                  {link.name}
                </a>
              ) : (
                <Link
                  key={link.name}
                  to={link.href}
                  onClick={() => setMobileMenuOpen(false)}
                  className={`block py-2.5 px-3 rounded-xl text-xs font-bold uppercase tracking-wider transition min-h-[44px] flex items-center ${
                    isActive
                      ? "bg-[#DCEBDD]/50 text-[#163D32]"
                      : "text-[#18332B] hover:bg-[#F7F1E6] hover:text-[#1F5948]"
                  }`}
                >
                  {link.name}
                </Link>
              );
            })}
          </div>

          {/* Action CTAs in Mobile Drawer */}
          <div className="pt-2 border-t border-[#E6E1D8] space-y-2">
            {/* Ask ARAM AI Mobile Button */}
            <Link
              to="/citizen/chatbot"
              onClick={() => setMobileMenuOpen(false)}
              className="w-full text-center text-xs py-3 min-h-[44px] rounded-full bg-[#12805A] hover:bg-[#0D6245] text-white font-bold flex items-center justify-center gap-2 shadow-sm transition"
            >
              <Sparkles size={15} className="text-[#A3E5C9]" />
              <span>{t("nav.askAi", "Ask ARAM AI")}</span>
            </Link>

            {/* User Sign In / Dashboard CTA */}
            <Link
              to={user ? (user.role === "ADMIN" ? "/admin/dashboard" : user.role === "VOLUNTEER" || user.role === "GUIDE" ? "/guide/dashboard" : "/citizen/dashboard") : "/login"}
              onClick={() => setMobileMenuOpen(false)}
              className="btn-aram-primary w-full text-center text-xs py-3 min-h-[44px] flex items-center justify-center gap-2 shadow-sm rounded-full"
            >
              {user ? (
                <span>{t("nav.dashboard", "Open Dashboard")}</span>
              ) : (
                <>
                  <LogIn size={15} />
                  <span>{t("nav.signIn", "Sign In to ARAM")}</span>
                </>
              )}
            </Link>
          </div>
        </div>
      )}
    </nav>
  );
};

export default Navbar;
