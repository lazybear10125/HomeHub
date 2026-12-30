export function BuildingIllustration() {
  return (
    <svg
      viewBox="0 0 420 280"
      fill="none"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
      className="w-full h-auto max-w-sm mx-auto"
    >
      {/* Subtle architectural backdrop */}
      <rect
        x="24"
        y="24"
        width="372"
        height="232"
        rx="16"
        fill="#0e2d3d"
        fillOpacity="0.45"
        stroke="#67e8f9"
        strokeOpacity="0.18"
      />
      <path d="M24 218H396" stroke="#67e8f9" strokeOpacity="0.35" strokeWidth="2" />

      {/* Left wing building */}
      <rect
        x="58"
        y="114"
        width="84"
        height="104"
        rx="6"
        fill="#007d9c"
        stroke="#67e8f9"
        strokeOpacity="0.35"
        strokeWidth="1.5"
      />
      <rect x="72" y="130" width="16" height="14" rx="2" fill="#d4f3f8" fillOpacity="0.9" />
      <rect x="108" y="130" width="16" height="14" rx="2" fill="#67e8f9" fillOpacity="0.55" />
      <rect x="72" y="154" width="16" height="14" rx="2" fill="#67e8f9" fillOpacity="0.55" />
      <rect x="108" y="154" width="16" height="14" rx="2" fill="#d4f3f8" fillOpacity="0.9" />
      <rect x="72" y="178" width="16" height="14" rx="2" fill="#d4f3f8" fillOpacity="0.9" />
      <rect x="108" y="178" width="16" height="14" rx="2" fill="#d4f3f8" fillOpacity="0.9" />

      {/* Right wing building */}
      <rect
        x="278"
        y="96"
        width="84"
        height="122"
        rx="6"
        fill="#007d9c"
        stroke="#67e8f9"
        strokeOpacity="0.35"
        strokeWidth="1.5"
      />
      <rect x="292" y="112" width="16" height="14" rx="2" fill="#67e8f9" fillOpacity="0.65" />
      <rect x="328" y="112" width="16" height="14" rx="2" fill="#d4f3f8" fillOpacity="0.9" />
      <rect x="292" y="136" width="16" height="14" rx="2" fill="#d4f3f8" fillOpacity="0.9" />
      <rect x="328" y="136" width="16" height="14" rx="2" fill="#67e8f9" fillOpacity="0.55" />
      <rect x="292" y="160" width="16" height="14" rx="2" fill="#d4f3f8" fillOpacity="0.9" />
      <rect x="328" y="160" width="16" height="14" rx="2" fill="#d4f3f8" fillOpacity="0.9" />
      <rect x="292" y="184" width="16" height="14" rx="2" fill="#67e8f9" fillOpacity="0.55" />
      <rect x="328" y="184" width="16" height="14" rx="2" fill="#d4f3f8" fillOpacity="0.9" />

      {/* Main central apartment tower */}
      <rect
        x="132"
        y="54"
        width="156"
        height="164"
        rx="8"
        fill="#f0fbfd"
        stroke="#ffffff"
        strokeWidth="2"
      />
      <rect x="164" y="42" width="92" height="12" rx="4" fill="#67e8f9" />
      <circle cx="210" cy="34" r="4" fill="#67e8f9" />

      {/* Central tower windows grid */}
      {[72, 98, 124, 150].map((y, rowIdx) => (
        <g key={y}>
          <rect
            x="150"
            y={y}
            width="26"
            height="16"
            rx="3"
            fill={rowIdx % 2 === 0 ? '#007d9c' : '#0891b2'}
          />
          <rect
            x="197"
            y={y}
            width="26"
            height="16"
            rx="3"
            fill={rowIdx === 1 ? '#67e8f9' : '#007d9c'}
          />
          <rect
            x="244"
            y={y}
            width="26"
            height="16"
            rx="3"
            fill={rowIdx % 2 === 1 ? '#007d9c' : '#0891b2'}
          />
        </g>
      ))}

      {/* Lobby entrance */}
      <rect x="182" y="180" width="56" height="38" rx="4" fill="#164e63" />
      <rect x="196" y="188" width="12" height="30" rx="2" fill="#67e8f9" fillOpacity="0.85" />
      <rect x="212" y="188" width="12" height="30" rx="2" fill="#d4f3f8" fillOpacity="0.9" />

      {/* Courtyard trees */}
      <circle cx="44" cy="198" r="10" fill="#0891b2" />
      <rect x="42.5" y="206" width="3" height="12" rx="1.5" fill="#d4f3f8" />
      <circle cx="376" cy="198" r="10" fill="#0891b2" />
      <rect x="374.5" y="206" width="3" height="12" rx="1.5" fill="#d4f3f8" />
    </svg>
  );
}
