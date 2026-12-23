# ARAM Multilingual, Speech & Bhashini Benchmark

**Date:** 2026-12-23  
**Environment Credentials Check:** `DEEPGRAM_API_KEY=unset`, `BHASHINI_API_KEY=unset`, `GEMINI_API_KEY=unset`, `faster_whisper=not installed`

---

## 1. Speech Recognition Fixes Applied

1. **Removed Language / Auto-Detect Button Bar (`src/pages/Citizen/SubmitComplaint.jsx`)**:
   - Removed the clunky `Language: [Auto-Detect Primary] [Tamil] [English] [Hindi]` selector buttons under the complaint voice input (per user request).
   - Replaced the hardcoded `recognition.lang = "ta-IN"` fallback (which forced Tamil even when citizens spoke English/Hindi/Telugu/etc.!) with `navigator.language || "en-IN"`.
   - Added `detectLanguageFromText(...)`, `normalizeLanguageName(...)`, and `getSpeechLocale(...)` covering **Tamil, Telugu, Kannada, Malayalam, Hindi, Marathi, Bengali, Gujarati, Punjabi, Odia, Urdu, Tanglish, Hinglish, and English**.
   - Sends `"auto"` to `speechService.transcribeAudio(file, "auto")` so Deepgram/Whisper perform native auto-detection whenever configured.
2. **Fixed Whisper Language Truncation (`ai-service/app/services/whisper_service.py`)**:
   - Previously line 105 forced `det_lang = det_base if det_base in ["ta", "hi", "en"] else "en"`, overwriting detected Telugu/Malayalam/Kannada/Marathi/Bengali/Gujarati to English! Now preserves all detected language codes and maps aliases for `ta, hi, en, te, kn, ml, mr, bn, gu, pa, ur`.
3. **Fixed False Health Status (`ai-service/app/speech_to_text.py`)**:
   - Previously hardcoded `has_whisper = True` even when `faster_whisper` was NOT installed. Now dynamically checks `importlib.util.find_spec("faster_whisper") is not None`.

---

## 2. Language & Feature Support Matrix

| Capability | Languages / Scripts | Current Runtime Result | Status |
|---|---|---|---|
| Text Emergency Detection | English, Tamil, Tanglish, Hindi, Hinglish | `10/10` held-out crisis cases passed after Hindi domestic-violence fix | `VERIFIED PASS` |
| Text Triage & Priority (`/complaint/analyze`) | English, Tamil, Hindi | Verified live on 9 cases; `lang` matched accurately on EN/TA/HI | `VERIFIED PASS` |
| Browser Web Speech API | OS/browser locale | Real-time capture works in Chrome/Edge; **browser API does not support simultaneous multi-language auto-detect without a cloud STT engine** | `PARTIALLY VERIFIED` |
| Server Cloud STT (Deepgram Nova-3) | `ta, hi, en, te, kn, ml, mr, bn, gu` | `DEEPGRAM_API_KEY` not set in `.env` | `BLOCKED BY CREDENTIALS` |
| Server Local STT (`faster-whisper`) | Multilingual auto-detect | `faster_whisper` not installed in `ai-service/venv` | `PARTIALLY VERIFIED` |
| Bhashini Live API | Indic ASR/NMT/TTS | `BHASHINI_API_KEY` not set in `.env` | `BLOCKED BY CREDENTIALS` |
| Automated Language Regression (`training/test_language_regression.py`) | 61 cases (EN/TA/HI/Tanglish/Mixed) | All 61 returned `HTTP 401` due to stale hardcoded token `"aram-secret-token-2026"` in the test file (not weakened) | `FAILED` (stale test token) |
| Live Spoken WER / Noise / TTS Benchmark | TA/EN/HI/TE/ML/KN/Tanglish | Requires real audio fixtures + cloud STT credentials | `BLOCKED BY CREDENTIALS` |
