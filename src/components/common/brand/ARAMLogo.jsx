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
  const goldGradId = `aramGold_${uid}`;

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
        <linearGradient id={bgGradId} x1="6" y1="4" x2="58" y2="60" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor={light ? "#1F5948" : "#1D4F40"} />
          <stop offset="100%" stopColor={light ? "#0B241D" : "#0F2B23"} />
        </linearGradient>
        <linearGradient id={goldGradId} x1="16" y1="12" x2="48" y2="52" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#F5DC93" />
          <stop offset="100%" stopColor="#C99B3B" />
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
        strokeWidth="1.75"
      />

      {/* Inner Protective Civic Shield Outline */}
      <path
        d="M32 10 L49 16.5 V30.5 C49 41.8 41.6 50.2 32 54 C22.4 50.2 15 41.8 15 30.5 V16.5 L32 10 Z"
        fill="#FFFFFF"
        fillOpacity="0.05"
        stroke={`url(#${goldGradId})`}
        strokeOpacity="0.45"
        strokeWidth="1.25"
      />

      {/* Guiding Flame / Apex Beacon */}
      <path
        d="M32 13.5 C33.8 16 34.5 17.6 34.5 19 C34.5 20.4 33.4 21.5 32 21.5 C30.6 21.5 29.5 20.4 29.5 19 C29.5 17.6 30.2 16 32 13.5 Z"
        fill={`url(#${goldGradId})`}
      />

      {/* Balanced Scale Beam */}
      <path
        d="M19.5 25.5 Q32 22.8 44.5 25.5"
        stroke="#FFFDF8"
        strokeWidth="2.1"
        strokeLinecap="round"
        fill="none"
      />

      {/* Central "A" Pillar of Justice */}
      <path
        d="M32 22.5 L24.5 44.5 M32 22.5 L39.5 44.5"
        stroke="#FFFDF8"
        strokeWidth="2.4"
        strokeLinecap="round"
      />
      <line
        x1="27.2"
        y1="37"
        x2="36.8"
        y2="37"
        stroke={`url(#${goldGradId})`}
        strokeWidth="2.2"
        strokeLinecap="round"
      />

      {/* Left Scale Cords & Pan */}
      <line x1="20.5" y1="25.8" x2="17" y2="33.5" stroke="#FFFDF8" strokeWidth="1.15" strokeOpacity="0.85" />
      <line x1="20.5" y1="25.8" x2="24" y2="33.5" stroke="#FFFDF8" strokeWidth="1.15" strokeOpacity="0.85" />
      <path d="M16.2 33.5 C16.2 37.8 24.8 37.8 24.8 33.5 Z" fill={`url(#${goldGradId})`} />

      {/* Right Scale Cords & Pan */}
      <line x1="43.5" y1="25.8" x2="40" y2="33.5" stroke="#FFFDF8" strokeWidth="1.15" strokeOpacity="0.85" />
      <line x1="43.5" y1="25.8" x2="47" y2="33.5" stroke="#FFFDF8" strokeWidth="1.15" strokeOpacity="0.85" />
      <path d="M39.2 33.5 C39.2 37.8 47.8 37.8 47.8 33.5 Z" fill={`url(#${goldGradId})`} />

      {/* Foundation Step */}
      <path
        d="M22.5 46.5 H41.5"
        stroke={`url(#${goldGradId})`}
        strokeWidth="2.2"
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
