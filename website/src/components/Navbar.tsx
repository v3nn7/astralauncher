"use client";

import { useEffect, useState } from "react";
import { Download, Menu, X } from "lucide-react";
import { GitHubIcon } from "@/components/GitHubIcon";
import { assetPath, SITE } from "@/lib/site";

const NAV_ITEMS = [
  { href: "#funkcje", label: "Funkcje" },
  { href: "#astra-client", label: "Astra Client" },
  { href: "#profile", label: "Profile" },
  { href: "#pobierz", label: "Pobierz" },
];

export function Navbar() {
  const [scrolled, setScrolled] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 24);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  return (
    <>
      <header className={`navbar ${scrolled ? "scrolled" : ""}`}>
        <div className="container nav-inner">
          <a href="#start" className="brand" aria-label={SITE.name}>
            <img src={assetPath("/assets/astra-icon-256.webp")} alt="" width={34} height={34} />
            <span>{SITE.name}</span>
          </a>

          <nav className="nav-links" aria-label="Główna nawigacja">
            {NAV_ITEMS.map((item) => (
              <a key={item.href} href={item.href}>
                {item.label}
              </a>
            ))}
          </nav>

          <div className="nav-actions">
            <a
              href={SITE.githubUrl}
              target="_blank"
              rel="noreferrer"
              className="btn btn-sm btn-ghost"
            >
              <GitHubIcon size={16} />
              GitHub
            </a>
            <a href={SITE.releasesUrl} target="_blank" rel="noreferrer" className="btn btn-sm btn-green">
              <Download size={15} />
              Pobierz
            </a>
          </div>

          <button
            type="button"
            className="mobile-toggle"
            aria-label={menuOpen ? "Zamknij menu" : "Otwórz menu"}
            aria-expanded={menuOpen}
            onClick={() => setMenuOpen((prev) => !prev)}
          >
            {menuOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
        </div>
      </header>

      {menuOpen && (
        <nav className="mobile-menu" aria-label="Menu mobilne">
          {NAV_ITEMS.map((item) => (
            <a key={item.href} href={item.href} onClick={() => setMenuOpen(false)}>
              {item.label}
            </a>
          ))}
          <a href={SITE.githubUrl} target="_blank" rel="noreferrer" onClick={() => setMenuOpen(false)}>
            GitHub
          </a>
        </nav>
      )}
    </>
  );
}
