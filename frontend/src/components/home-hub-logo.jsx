export function HomeHubLogo({ size = 36, showText = false, subtitle = 'BuildingCare' }) {
  return (
    <div className="inline-flex items-center gap-3 select-none">
      <svg
        width={size}
        height={size}
        viewBox="0 0 64 64"
        fill="none"
        xmlns="http://www.w3.org/2000/svg"
        aria-label="HomeHub logo"
        className="shrink-0"
      >
        <rect
          x="2"
          y="2"
          width="60"
          height="60"
          rx="14"
          fill="#007d9c"
          stroke="#164e63"
          strokeWidth="2"
        />
        <path
          d="M15 29L32 15L49 29"
          stroke="#ffffff"
          strokeWidth="4.5"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <circle cx="32" cy="27" r="3.5" fill="#67e8f9" />
        <rect x="20" y="31" width="6" height="18" rx="2" fill="#ffffff" />
        <rect x="38" y="31" width="6" height="18" rx="2" fill="#ffffff" />
        <rect x="24" y="38.5" width="16" height="4.5" rx="1.5" fill="#ffffff" />
      </svg>
      {showText && (
        <div className="leading-tight">
          <div className="text-sm font-semibold text-ocean-text tracking-tight">HomeHub</div>
          {subtitle && <div className="text-[11px] text-ocean-text/65">{subtitle}</div>}
        </div>
      )}
    </div>
  );
}
