import React, { useId } from "react";
import { Link } from "react-router-dom";

/**
 * ARAM Brand Emblem & Logo System.
 * Creative geometric mark combining a protective civic shield, an "A" pillar of justice,
 * balanced scales, and a guiding lamp finial in Forest Green (#163D32) and Warm Gold (#E8C978).
 */
export const ARAMEmblem = ({ size = 40, className = "", light = false }) => {
  const uid = useId().replace(/:/g, "");
  const bgGradId = `aramBg_${uid}`;
  const glowGradId = `aramGlow_${uid}`;
  const goldGradId = `aramGold_${uid}`;
  const ivoryGradId = `aramIvory_${uid}`;

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 64 64"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      className={`shrink-0 transition-transform duration-200 hover:scale-105 ${className}`}
      aria-label="ARAM Emblem"
    >
      <defs>
        <linearGradient id={bgGradId} x1="8" y1="4" x2="56" y2="60" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor={light ? "#1C5443" : "#184B3C"} />
          <stop offset="55%" stopColor={light ? "#0E2E24" : "#0D2A21"} />
          <stop offset="100%" stopColor="#071913" />
        </linearGradient>
        <radialGradient id={glowGradId} cx="32" cy="28" r="24" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#348A6D" stopOpacity="0.34" />
          <stop offset="100%" stopColor="#0D2A21" stopOpacity="0" />
        </radialGradient>
        <linearGradient id={goldGradId} x1="14" y1="10" x2="50" y2="54" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FCE9AE" />
          <stop offset="38%" stopColor="#E4BE68" />
          <stop offset="75%" stopColor="#C49438" />
          <stop offset="100%" stopColor="#9C7120" />
        </linearGradient>
        <linearGradient id={ivoryGradId} x1="32" y1="22" x2="32" y2="46" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FFFFFF" />
          <stop offset="100%" stopColor="#E4DDD0" />
        </linearGradient>
      </defs>

      {/* Outer Rounded Badge */}
      <rect
        x="3"
        y="3"
        width="58"
        height="58"
        rx="16"
        fill={`url(#${bgGradId})`}
        stroke={`url(#${goldGradId})`}
        strokeWidth="1.35"
      />

      {/* Ambient Center Lighting + Inner Rim */}
      <rect x="4" y="4" width="56" height="56" rx="15" fill={`url(#${glowGradId})`} />
      <rect
        x="4.5"
        y="4.5"
        width="55"
        height="55"
        rx="14.5"
        stroke="#FFFFFF"
        strokeOpacity="0.08"
        strokeWidth="0.75"
      />

      {/* Inner Protective Civic Shield */}
      <path
        d="M32 10 L48.5 16.2 V30.2 C48.5 41.3 41.4 49.7 32 53.5 C22.6 49.7 15.5 41.3 15.5 30.2 V16.2 L32 10 Z"
        fill="#061611"
        fillOpacity="0.32"
        stroke={`url(#${goldGradId})`}
        strokeOpacity="0.58"
        strokeWidth="1.1"
        strokeLinejoin="round"
      />

      {/* Guiding Flame / Apex Beacon */}
      <path
        d="M32 13.8 C33.6 16.1 34.3 17.6 34.3 19 C34.3 20.3 33.3 21.3 32 21.3 C30.7 21.3 29.7 20.3 29.7 19 C29.7 17.6 30.4 16.1 32 13.8 Z"
        fill={`url(#${goldGradId})`}
      />

      {/* Balanced Scale Beam */}
      <path
        d="M19.8 25.6 Q32 23.2 44.2 25.6"
        stroke={`url(#${ivoryGradId})`}
        strokeWidth="1.75"
        strokeLinecap="round"
        fill="none"
      />

      {/* Central "A" Pillar of Justice */}
      <path
        d="M32 22.8 L24.8 44.2 M32 22.8 L39.2 44.2"
        stroke={`url(#${ivoryGradId})`}
        strokeWidth="2.1"
        strokeLinecap="round"
        strokeLinejoin="round"
      />

      {/* Fulcrum Jewel */}
      <circle cx="32" cy="24.2" r="1.45" fill={`url(#${goldGradId})`} stroke="#0B241C" strokeWidth="0.6" />

      {/* "A" Crossbar */}
      <line
        x1="27.4"
        y1="36.8"
        x2="36.6"
        y2="36.8"
        stroke={`url(#${goldGradId})`}
        strokeWidth="1.85"
        strokeLinecap="round"
      />

      {/* Left Scale Cords & Pan */}
      <line x1="20.6" y1="25.9" x2="17.2" y2="33.4" stroke="#E8E2D5" strokeWidth="0.95" strokeOpacity="0.82" />
      <line x1="20.6" y1="25.9" x2="24" y2="33.4" stroke="#E8E2D5" strokeWidth="0.95" strokeOpacity="0.82" />
      <path d="M16.5 33.4 C16.5 37.1 24.7 37.1 24.7 33.4 Z" fill={`url(#${goldGradId})`} />

      {/* Right Scale Cords & Pan */}
      <line x1="43.4" y1="25.9" x2="40" y2="33.4" stroke="#E8E2D5" strokeWidth="0.95" strokeOpacity="0.82" />
      <line x1="43.4" y1="25.9" x2="46.8" y2="33.4" stroke="#E8E2D5" strokeWidth="0.95" strokeOpacity="0.82" />
      <path d="M39.3 33.4 C39.3 37.1 47.5 37.1 47.5 33.4 Z" fill={`url(#${goldGradId})`} />

      {/* Foundation Step */}
      <path
        d="M22.8 46.2 H41.2"
        stroke={`url(#${goldGradId})`}
        strokeWidth="1.85"
        strokeLinecap="round"
      />
    </svg>
  );
};

export const ARAMLogo = ({
  size = "md",
  withLink = true,
  light = false,
  showTamil = true,
  subtitle = "LEGAL AID & JUSTICE",
  className = ""
}) => {
  const sizeMap = {
    sm: { mark: 32, title: "text-base font-bold", badge: "text-xs px-1.5", sub: "text-[10px]" },
    md: { mark: 40, title: "text-xl font-bold", badge: "text-xs px-2", sub: "text-[11px]" },
    lg: { mark: 50, title: "text-2xl font-extrabold", badge: "text-xs px-2.5", sub: "text-xs" }
  };

  const s = sizeMap[size] || sizeMap.md;

  const content = (
    <div className={`inline-flex items-center gap-3 select-none group ${className}`}>
      <ARAMEmblem size={s.mark} light={light} />
      <div className="flex flex-col justify-center">
        <div className="flex items-center gap-2">
          <span
            className={`tracking-tight leading-none transition-colors font-serif ${s.title} ${
              light ? "text-[#FFFDF8]" : "text-[#163D32] dark:text-[#FFFDF8]"
            }`}
          >
            ARAM
          </span>

          {showTamil && (
            <span
              className={`rounded-md font-semibold py-0.5 leading-none transition ${s.badge} ${
                light
                  ? "bg-white/15 text-amber-200 border border-white/25"
                  : "bg-[#E8C978]/35 text-[#163D32] border border-[#D4AF37]/60 dark:bg-white/15 dark:text-amber-200 dark:border-white/25"
              }`}
            >
              அறம்
            </span>
          )}
        </div>

        <span
          className={`font-semibold tracking-wider uppercase mt-1 leading-none ${s.sub} ${
            light ? "text-amber-200/90" : "text-[#4B5B55] dark:text-amber-200/85"
          }`}
        >
          {subtitle}
        </span>
      </div>
    </div>
  );

  if (withLink) {
    return (
      <Link to="/" className="inline-block" aria-label="ARAM Home">
        {content}
      </Link>
    );
  }

  return content;
};

export default ARAMLogo;
