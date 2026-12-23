import React from "react";
import { Link } from "react-router-dom";
import { ARAMEmblem } from "@/components/common/brand/ARAMLogo";

/**
 * ARAM Legal Aid Emblem & Logo Mark.
 * Re-exports the creative geometric shield + A-pillar + scales emblem.
 */
export const AramMark = ({ size = 36, light = false, className = "" }) => (
  <ARAMEmblem size={size} light={light} className={className} />
);

const Logo = ({
  size = "md",
  light = false,
  withLink = true,
  variant = "full",
  tamil = true,
  className = ""
}) => {
  const sizes = {
    xs: { mark: 26, title: "text-xs", sub: "text-[8px]", badge: "text-[8px] px-1", gap: "gap-2" },
    sm: { mark: 32, title: "text-sm font-black", sub: "text-[9px]", badge: "text-[9px] px-1.5", gap: "gap-2.5" },
    md: { mark: 38, title: "text-lg font-black", sub: "text-[10px]", badge: "text-[10px] px-1.5", gap: "gap-3" },
    lg: { mark: 46, title: "text-2xl font-black", sub: "text-xs", badge: "text-xs px-2", gap: "gap-3.5" },
    xl: { mark: 56, title: "text-3xl font-black", sub: "text-sm", badge: "text-xs px-2.5", gap: "gap-4" },
  };

  const s = sizes[size] || sizes.md;

  if (variant === "mark") {
    const markContent = <AramMark size={s.mark} light={light} className={className} />;
    return withLink ? <Link to="/" aria-label="ARAM Home">{markContent}</Link> : markContent;
  }

  const content = (
    <div className={`inline-flex items-center ${s.gap} select-none group cursor-pointer ${className}`}>
      <AramMark size={s.mark} light={light} />

      <div className="flex flex-col justify-center">
        <div className="flex items-center gap-1.5">
          <span
            className={`tracking-tight leading-none transition-colors ${s.title} ${
              light ? "text-white group-hover:text-white/90" : "text-[#163D32] group-hover:text-[#1F5948]"
            }`}
          >
            ARAM
          </span>

          {tamil && (
            <span
              className={`rounded font-bold py-0.5 leading-none transition ${s.badge} ${
                light
                  ? "bg-white/15 text-emerald-100 border border-white/20"
                  : "bg-[#DCEBDD] text-[#163D32] border border-[#B8D8BC]"
              }`}
            >
              அறம்
            </span>
          )}
        </div>

        <span
          className={`font-extrabold uppercase tracking-widest leading-none mt-1 ${s.sub} ${
            light ? "text-[#DCEBDD]/80" : "text-[#5A6E65] dark:text-[#B8C9C1]"
          }`}
        >
          LEGAL AID & JUSTICE
        </span>
      </div>
    </div>
  );

  if (withLink) {
    return (
      <Link to="/" className="inline-block" aria-label="ARAM Legal Aid Home">
        {content}
      </Link>
    );
  }

  return content;
};

export default Logo;
