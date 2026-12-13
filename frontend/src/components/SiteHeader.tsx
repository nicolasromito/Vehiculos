import Link from "next/link";

const GLOW_MAIN = "rgba(141, 55, 98, 0.32)";
const GLOW_SOFT = "rgba(236, 72, 153, 0.10)";
const GLOW_RADIUS = "clamp(260px, 62vw, 620px)";
const GLOW_POS = "50% 385%";

export default function SiteHeader() {
  const headerGlow = `radial-gradient(circle ${GLOW_RADIUS} at ${GLOW_POS}, ${GLOW_MAIN} 0%, ${GLOW_SOFT} 45%, transparent 68%)`;

  return (
    <header
      style={{ backgroundImage: headerGlow }}
      className="border-b border-white/[0.06] bg-[#050506]"
    >
      <div className="mx-auto flex w-full max-w-6xl items-center justify-between px-4 py-3 sm:px-6">
        <Link href="/" aria-label="Ir al inicio">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img
            src="/logo.svg"
            alt="Logo de la empresa"
            width={700}
            height={200}
            className="h-10 w-auto sm:h-12"
          />
        </Link>

        <Link
          href="/admin"
          className="group inline-flex shrink-0 items-center gap-2 rounded-lg border border-white/15 bg-[#0c0b09] px-3.5 py-2 text-sm font-medium text-neutral-400 transition-all duration-200 hover:border-[#c9a96e]/70 hover:bg-[#17130b] hover:text-[#d4af6a] focus-visible:border-[#c9a96e]/70 focus-visible:text-[#d4af6a] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#c9a96e]"
        >
          <svg
            viewBox="0 0 24 24"
            className="size-4 text-neutral-500 transition-colors duration-200 group-hover:text-[#d4af6a] group-focus-visible:text-[#d4af6a]"
            fill="none"
            stroke="currentColor"
            strokeWidth="1.9"
            strokeLinecap="round"
            strokeLinejoin="round"
            aria-hidden="true"
          >
            <circle cx="12" cy="12" r="3" />
            <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z" />
          </svg>
          <span>Administrador</span>
        </Link>
      </div>
    </header>
  );
}