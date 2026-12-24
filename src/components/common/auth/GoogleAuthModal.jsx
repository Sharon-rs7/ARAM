import React, { useState, useEffect, useRef } from 'react';
import { X, Loader2, ShieldCheck, AlertCircle } from 'lucide-react';
import { authService } from '@/services/authService';
import { useAuth } from '@/context/AuthContext';
import { useLanguage } from '@/context/LanguageContext';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';

export const GoogleAuthModal = ({ isOpen, onClose, defaultRole = 'CITIZEN', defaultDistrict = 'Coimbatore' }) => {
  const { login } = useAuth();
  const { t } = useLanguage();
  const navigate = useNavigate();
  const gsiContainerRef = useRef(null);
  const googleClientId = (import.meta.env.VITE_GOOGLE_CLIENT_ID || '').trim();
  const hasRealGoogleClient =
    Boolean(googleClientId) &&
    !googleClientId.startsWith('your-google-oauth');

  const [loading, setLoading] = useState(false);
  const [gsiReady, setGsiReady] = useState(false);
  const [error, setError] = useState('');

  const handlePerformGoogleAuth = async (credential) => {
    if (!credential) {
      setError('Google did not return a verified ID token.');
      return;
    }
    setError('');
    setLoading(true);
    try {
      const res = await authService.loginWithGoogle({
        credential,
        idToken: credential,
        role: defaultRole,
        district: defaultDistrict,
      });
      const userData = res.user;
      const token = res.token || res.accessToken;
      if (!userData || !token) {
        throw new Error('Authentication response incomplete.');
      }
      login(res, true);
      toast.success(`Signed in with Google as ${userData.name}`);
      onClose();
      const role = (userData.role || 'CITIZEN').toUpperCase();
      if (role === 'SUPER_ADMIN') navigate('/superadmin/dashboard');
      else if (role === 'ADMIN') navigate('/admin/dashboard');
      else if (role === 'GUIDE' || role === 'HELPER') navigate('/guide/dashboard');
      else navigate('/citizen/dashboard');
    } catch (err) {
      const msg = err?.response?.data?.message || err?.message || 'Google Sign-In failed. Please try again.';
      setError(msg);
      toast.error(msg);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (!isOpen || !hasRealGoogleClient) return undefined;

    let cancelled = false;
    const renderGoogleButton = () => {
      if (cancelled || !window.google?.accounts?.id || !gsiContainerRef.current) return;
      try {
        window.google.accounts.id.initialize({
          client_id: googleClientId,
          callback: async (response) => {
            await handlePerformGoogleAuth(response?.credential);
          },
        });
        gsiContainerRef.current.innerHTML = '';
        window.google.accounts.id.renderButton(gsiContainerRef.current, {
          theme: 'outline',
          size: 'large',
          width: 320,
          text: 'continue_with',
          shape: 'pill',
        });
        setGsiReady(true);
      } catch (err) {
        setError(err?.message || 'Unable to initialize Google Identity Services.');
      }
    };

    if (window.google?.accounts?.id) {
      renderGoogleButton();
    } else {
      const existingScript = document.querySelector('script[data-aram-gsi="true"]');
      if (existingScript) {
        existingScript.addEventListener('load', renderGoogleButton);
      } else {
        const script = document.createElement('script');
        script.src = 'https://accounts.google.com/gsi/client';
        script.async = true;
        script.defer = true;
        script.dataset.aramGsi = 'true';
        script.onload = renderGoogleButton;
        script.onerror = () => {
          if (!cancelled) setError('Could not load Google Sign-In script. Check network settings.');
        };
        document.head.appendChild(script);
      }
    }

    return () => {
      cancelled = true;
    };
  }, [isOpen, hasRealGoogleClient, googleClientId, defaultRole, defaultDistrict]);

  if (!isOpen) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md bg-[#FFFDF8] dark:bg-[#11201B] rounded-3xl shadow-2xl border border-[#E6E1D8] dark:border-emerald-500/25 overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between px-6 py-4 border-b border-[#E6E1D8] dark:border-emerald-900/40">
          <div className="flex items-center gap-2.5">
            <div className="w-7 h-7 flex items-center justify-center">
              <svg className="w-6 h-6" viewBox="0 0 24 24" aria-hidden="true">
                <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z" />
                <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" />
                <path fill="#FBBC05" d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.06H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.94l2.85-2.22.81-.63z" />
                <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z" />
              </svg>
            </div>
            <div>
              <h3 className="text-sm font-bold text-[#163D32] dark:text-white">
                {t('auth.google.title', 'Sign in with Google')}
              </h3>
              <p className="text-[11px] text-[#65736D] dark:text-slate-400">
                {t('auth.google.subtitle', 'Cryptographic Google Identity verification')}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close Google Sign-In"
            className="p-1.5 rounded-full text-slate-400 hover:text-[#163D32] dark:hover:text-white hover:bg-[#F7F1E6] dark:hover:bg-[#1A2C26] transition cursor-pointer"
          >
            <X size={18} />
          </button>
        </div>

        <div className="p-6 space-y-4">
          {error && (
            <div className="p-3 rounded-xl bg-rose-50 dark:bg-rose-950/40 border border-rose-200 dark:border-rose-900 text-rose-700 dark:text-rose-300 text-xs font-medium">
              {error}
            </div>
          )}

          {hasRealGoogleClient ? (
            <div className="space-y-4 text-center py-2">
              <p className="text-xs text-[#4A5D56] dark:text-slate-300 leading-relaxed">
                Sign in quickly and securely with your Google account.
              </p>
              {typeof window !== 'undefined' && /^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(window.location.hostname) && (
                <div className="p-3 rounded-xl bg-amber-50 dark:bg-amber-950/30 border border-amber-200 dark:border-amber-800/50 text-amber-900 dark:text-amber-100 text-[11px] leading-relaxed text-left">
                  Google Sign-In is blocked on local Wi-Fi addresses unless this address is added in Google Cloud Console. Please sign in with your <strong>email and password</strong> instead.
                </div>
              )}
              <div className="flex justify-center min-h-[44px]">
                <div ref={gsiContainerRef} aria-label="Sign in with Google" />
              </div>
              {(!gsiReady || loading) && !error && (
                <div className="inline-flex items-center gap-2 text-xs text-[#65736D]">
                  <Loader2 size={14} className="animate-spin" />
                  {loading ? 'Signing you in...' : 'Loading Google Sign-In...'}
                </div>
              )}
            </div>
          ) : (
            <div className="space-y-4">
              <div className="p-4 rounded-2xl bg-[#F7F1E6] dark:bg-amber-950/30 border border-[#E6E1D8] dark:border-amber-800/50 text-xs text-[#18332B] dark:text-amber-100 flex items-start gap-3">
                <AlertCircle size={18} className="text-[#C58A25] shrink-0 mt-0.5" />
                <div className="space-y-1.5 leading-relaxed">
                  <p className="font-bold text-[#163D32] dark:text-amber-200">
                    Google OAuth Client ID Not Configured
                  </p>
                  <p className="text-[#4A5D56] dark:text-amber-100/80">
                    To enable real Google Sign-In, set <code className="font-mono bg-white/80 dark:bg-black/30 px-1 py-0.5 rounded">VITE_GOOGLE_CLIENT_ID</code> and backend <code className="font-mono bg-white/80 dark:bg-black/30 px-1 py-0.5 rounded">GOOGLE_CLIENT_ID</code> from Google Cloud Console.
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={onClose}
                className="w-full py-2.5 px-4 rounded-xl bg-[#163D32] hover:bg-[#1F5948] text-white font-bold text-xs transition cursor-pointer"
              >
                Use Email &amp; Password Login
              </button>
            </div>
          )}

          <div className="pt-3 border-t border-[#E6E1D8] dark:border-emerald-900/30 text-center">
            <p className="text-[11px] text-[#65736D] dark:text-slate-400 flex items-center justify-center gap-1.5">
              <ShieldCheck size={13} className="text-[#12805A]" />
              {t('auth.google.securityNote', 'Grounded & encrypted under Indian IT Act & DPDP 2023')}
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};

export default GoogleAuthModal;
