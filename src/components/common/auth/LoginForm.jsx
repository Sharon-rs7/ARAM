import { useState } from "react";
import { useNavigate, Link } from "react-router-dom";
import { Mail, Lock, Loader2, AlertCircle, ArrowRight, Eye, EyeOff, ArrowLeft, Sun, Moon, Globe, ChevronDown, Check, MessageSquare } from "lucide-react";
import { useAuth } from "@/context/AuthContext";
import { useTheme } from "@/context/ThemeContext";
import { useLanguage } from "@/context/LanguageContext";
import { authService } from "@/services/authService";
import { toast } from "sonner";
import Checkbox from "@/components/common/Checkbox";

import GoogleAuthModal from "@/components/common/auth/GoogleAuthModal";

const LoginForm = () => {
  const navigate = useNavigate();
  const { login } = useAuth();
  const { resolvedTheme, setMode } = useTheme();
  const { language, changeLanguage, availableLanguages, t } = useLanguage();

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [rememberMe, setRememberMe] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [googleModalOpen, setGoogleModalOpen] = useState(false);
  const [langMenuOpen, setLangMenuOpen] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!email.trim() || !password.trim()) {
      setError(t("auth.login.emailPasswordRequired", "Please enter both your email and password."));
      return;
    }
    setError("");
    setLoading(true);

    try {
      const res = await authService.login({
        email: email.trim(),
        username: email.trim(),
        password: password
      });
      login(res, rememberMe);
      toast.success(t("auth.login.loginSuccess", "Welcome back to ARAM."));

      const role = String(res?.user?.role || res?.role || "").toUpperCase();
      if (role === "SUPER_ADMIN") {
        navigate("/superadmin/dashboard");
      } else if (role === "ADMIN") {
        navigate("/admin/dashboard");
      } else if (role === "VOLUNTEER" || role === "GUIDE" || role === "HELPER") {
        navigate("/guide/dashboard");
      } else {
        navigate("/citizen/dashboard");
      }
    } catch (err) {
      console.error("Login failed:", err);
      const validationErrs = err?.response?.data?.validationErrors;
      let errorMsg = err?.response?.data?.message || err?.response?.data?.error || err?.message;
      if (validationErrs && typeof validationErrs === "object") {
        errorMsg = Object.values(validationErrs).join(", ");
      }
      setError(errorMsg || t("auth.login.invalidCredentials", "Invalid email or password. Please verify your credentials."));
    } finally {
      setLoading(false);
    }
  };

  const handleGoogleLogin = () => {
    setError("");
    setGoogleModalOpen(true);
  };

  return (
    <div className="w-full max-w-[440px] mx-auto rounded-2xl bg-white dark:bg-[#101F33] p-5 sm:p-7 border border-slate-200 dark:border-slate-700/70 shadow-sm transition-colors">
      {/* Top Controls: Back link, Language selector & Theme toggle */}
      <div className="flex items-center justify-between pb-3 border-b border-slate-100 dark:border-slate-800 mb-4">
        <Link
          to="/"
          className="inline-flex items-center gap-1.5 min-h-[44px] px-1 text-xs font-semibold text-slate-600 dark:text-slate-300 hover:text-[#0F2744] dark:hover:text-white transition cursor-pointer select-none"
        >
          <ArrowLeft size={15} />
          <span>{t("auth.login.backHome", "Back to Home")}</span>
        </Link>

        <div className="flex items-center gap-2">
          {/* Language Selector Dropdown */}
          <div className="relative">
            <button
              type="button"
              onClick={() => setLangMenuOpen(!langMenuOpen)}
              className="flex items-center gap-1.5 min-h-[44px] px-3 rounded-xl border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-[#162840] text-xs font-semibold text-[#0F2744] dark:text-slate-100 hover:bg-slate-100 dark:hover:bg-[#1D3554] transition cursor-pointer"
              title="Change Language"
            >
              <Globe size={14} className="text-[#0D9488] dark:text-teal-400" />
              <span>{availableLanguages.find(l => l.code === language)?.label || "English"}</span>
              <ChevronDown size={12} className={`transition-transform duration-150 ${langMenuOpen ? "rotate-180" : ""}`} />
            </button>

            {langMenuOpen && (
              <div className="absolute right-0 mt-1.5 w-44 rounded-xl bg-white dark:bg-[#162840] border border-slate-200 dark:border-slate-700 shadow-lg py-1.5 z-50">
                <div className="px-3 py-1 text-[10px] font-bold uppercase tracking-wider text-slate-500 dark:text-slate-400 border-b border-slate-100 dark:border-slate-700/70">
                  Language / மொழி
                </div>
                {availableLanguages.map((l) => (
                  <button
                    key={l.code}
                    type="button"
                    onClick={() => {
                      changeLanguage(l.code);
                      setLangMenuOpen(false);
                    }}
                    className={`w-full text-left px-3.5 py-2.5 text-xs font-medium transition flex items-center justify-between cursor-pointer ${
                      language === l.code
                        ? "bg-teal-50 dark:bg-teal-950/60 text-[#0F2744] dark:text-teal-300 font-bold"
                        : "text-slate-700 dark:text-slate-200 hover:bg-slate-50 dark:hover:bg-[#1D3554]"
                    }`}
                  >
                    <span>{l.nativeLabel}</span>
                    {language === l.code && <Check size={13} className="text-[#0D9488] dark:text-teal-400 shrink-0" />}
                  </button>
                ))}
              </div>
            )}
          </div>

          {/* Theme Toggle */}
          <button
            type="button"
            onClick={() => setMode(resolvedTheme === "dark" ? "LIGHT" : "DARK")}
            className="min-h-[44px] min-w-[44px] rounded-xl bg-slate-50 dark:bg-[#162840] text-slate-700 dark:text-slate-200 hover:text-[#0F2744] dark:hover:text-white transition cursor-pointer flex items-center justify-center border border-slate-200 dark:border-slate-700"
            title="Toggle theme"
            aria-label="Toggle theme"
          >
            {resolvedTheme === "dark" ? <Sun size={16} /> : <Moon size={16} />}
          </button>
        </div>
      </div>

      {/* Main Title */}
      <div className="text-left mb-4">
        <span className="inline-flex items-center px-2.5 py-1 rounded-full bg-teal-50 dark:bg-teal-950/60 border border-teal-200 dark:border-teal-800/50 text-[11px] font-semibold text-[#0F2744] dark:text-teal-300 uppercase tracking-wider mb-2">
          {t("auth.login.portalBadge", "ARAM Account Access")}
        </span>
        <h1 className="text-2xl font-bold text-[#0F2744] dark:text-white tracking-tight">
          {t("auth.login.title", "Sign In")}
        </h1>
        <p className="text-xs sm:text-sm text-slate-600 dark:text-slate-300 mt-1 leading-relaxed">
          {t("auth.login.subtitle", "Access your grievance records, case updates, and guidance workspace.")}
        </p>
      </div>

      {/* Error Message */}
      {error && (
        <div role="alert" className="mb-4 p-3 rounded-xl bg-rose-50 dark:bg-rose-950/50 border border-rose-200 dark:border-rose-800/60 text-rose-800 dark:text-rose-200 text-xs flex items-start gap-2.5">
          <AlertCircle size={16} className="shrink-0 mt-0.5 text-rose-600 dark:text-rose-400" />
          <span className="font-medium leading-relaxed">{error}</span>
        </div>
      )}

      {/* Login Form */}
      <form onSubmit={handleSubmit} className="space-y-3.5">
        <div>
          <label htmlFor="email" className="block text-xs font-semibold text-[#0F2744] dark:text-slate-200 mb-1.5 text-left">
            {t("auth.login.emailLabel", "Email Address")}
          </label>
          <div className="relative">
            <Mail size={16} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-500 dark:text-slate-400 pointer-events-none" />
            <input
              id="email"
              type="email"
              inputMode="email"
              autoCapitalize="none"
              autoCorrect="off"
              spellCheck={false}
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder={t("auth.login.emailPlaceholder", "name@example.com")}
              required
              autoComplete="email"
              className="h-11 w-full rounded-xl border border-slate-300 dark:border-slate-600 bg-white dark:bg-[#162840] pl-10 pr-3.5 text-sm text-[#0F2744] dark:text-white placeholder:text-slate-400 dark:placeholder:text-slate-400 focus:border-[#0D9488] focus:ring-3 focus:ring-teal-500/20 outline-none transition"
            />
          </div>
        </div>

        <div>
          <div className="flex items-center justify-between mb-1">
            <label htmlFor="password" className="block text-xs font-semibold text-[#0F2744] dark:text-slate-200 text-left">
              {t("auth.login.passwordLabel", "Password")}
            </label>
            <Link
              to="/forgot-password"
              className="inline-flex items-center min-h-[36px] text-xs font-semibold text-[#0D9488] dark:text-teal-400 hover:underline cursor-pointer"
            >
              {t("auth.login.forgotPassword", "Forgot Password?")}
            </Link>
          </div>
          <div className="relative">
            <Lock size={16} className="absolute left-3.5 top-1/2 -translate-y-1/2 text-slate-500 dark:text-slate-400 pointer-events-none" />
            <input
              id="password"
              type={showPassword ? "text" : "password"}
              autoCapitalize="none"
              autoCorrect="off"
              spellCheck={false}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder={t("auth.login.passwordPlaceholder", "Enter your password")}
              required
              autoComplete="current-password"
              className="h-11 w-full rounded-xl border border-slate-300 dark:border-slate-600 bg-white dark:bg-[#162840] pl-10 pr-12 text-sm text-[#0F2744] dark:text-white placeholder:text-slate-400 dark:placeholder:text-slate-400 focus:border-[#0D9488] focus:ring-3 focus:ring-teal-500/20 outline-none transition"
            />
            <button
              type="button"
              onClick={() => setShowPassword(!showPassword)}
              className="absolute right-0.5 top-1/2 -translate-y-1/2 min-h-[42px] min-w-[42px] text-slate-500 dark:text-slate-300 hover:text-[#0F2744] dark:hover:text-white flex items-center justify-center cursor-pointer transition"
              title={showPassword ? "Hide password" : "Show password"}
              aria-label={showPassword ? "Hide password" : "Show password"}
            >
              {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
            </button>
          </div>
        </div>

        {/* Remember Me (unchecked by default for shared device safety) */}
        <div className="pt-0.5">
          <Checkbox
            id="rememberMe"
            checked={rememberMe}
            onChange={(e) => setRememberMe(e.target.checked)}
            label={
              <span className="text-xs text-slate-600 dark:text-slate-300 select-none">
                {t("auth.login.rememberMe", "Keep me signed in on this trusted device")}
              </span>
            }
          />
        </div>

        {/* Primary Sign In Button */}
        <button
          type="submit"
          disabled={loading}
          className="w-full h-11 rounded-xl bg-[#0F2744] hover:bg-[#16365C] dark:bg-[#0D9488] dark:hover:bg-[#0F766E] text-white text-sm font-semibold shadow-xs transition cursor-pointer flex items-center justify-center gap-2 disabled:opacity-50 disabled:cursor-not-allowed"
        >
          {loading ? (
            <Loader2 className="h-5 w-5 animate-spin" />
          ) : (
            <>
              <span>{t("auth.login.signInBtn", "Sign In to Account")}</span>
              <ArrowRight size={16} />
            </>
          )}
        </button>
      </form>

      {/* Divider */}
      <div className="relative flex items-center justify-center my-4">
        <div className="w-full border-t border-slate-200 dark:border-slate-700"></div>
        <span className="bg-white dark:bg-[#101F33] px-3 text-[11px] font-semibold text-slate-500 dark:text-slate-400 uppercase tracking-wider absolute">
          {t("auth.login.orContinueWith", "or continue with")}
        </span>
      </div>

      {/* Google SSO Button */}
      <button
        type="button"
        onClick={handleGoogleLogin}
        disabled={loading}
        className="w-full h-11 rounded-xl border border-slate-300 dark:border-slate-600 hover:border-[#0F2744] dark:hover:border-teal-400 bg-white dark:bg-[#162840] hover:bg-slate-50 dark:hover:bg-[#1D3554] text-[#0F2744] dark:text-slate-100 text-xs sm:text-sm font-semibold transition flex items-center justify-center gap-2.5 cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed"
      >
        <svg className="h-4 w-4 shrink-0" viewBox="0 0 24 24" aria-hidden="true">
          <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" />
          <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" />
          <path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z" />
          <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z" />
        </svg>
        <span>{t("auth.login.googleSignIn", "Sign in with Google")}</span>
      </button>

      {/* Free Public Chatbot Link (No Login Required) */}
      <div className="mt-3">
        <Link
          to="/chatbot"
          className="w-full min-h-[44px] rounded-xl border border-teal-200 dark:border-teal-800/60 bg-teal-50/70 dark:bg-teal-950/30 hover:bg-teal-50 dark:hover:bg-teal-950/50 text-[#0F2744] dark:text-teal-200 text-xs font-semibold flex items-center justify-center gap-2 transition"
        >
          <MessageSquare size={14} className="text-[#0D9488] dark:text-teal-400 shrink-0" />
          <span>{t("auth.login.tryGuestChatbot", "Need general guidance first? Try Free Chatbot (No Login)")}</span>
        </Link>
      </div>

      {/* Create Account Link */}
      <div className="mt-3.5 text-center">
        <p className="text-xs text-slate-600 dark:text-slate-300 leading-relaxed">
          {t("auth.login.noAccount", "Don't have an account yet?")}{" "}
          <Link to="/register" className="font-semibold text-[#0D9488] dark:text-teal-400 hover:underline whitespace-nowrap cursor-pointer">
            {t("auth.login.createAccount", "Create Free Citizen Profile →")}
          </Link>
        </p>
      </div>

      {/* Google Auth Modal */}
      <GoogleAuthModal
        isOpen={googleModalOpen}
        onClose={() => setGoogleModalOpen(false)}
      />
    </div>
  );
};

export default LoginForm;
