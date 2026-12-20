"use client";

import { useEffect, useState } from "react";
import { Download, Menu, X } from "lucide-react";
import { GitHubIcon } from "@/components/GitHubIcon";
import { useLanguage } from "@/components/LanguageProvider";
import { assetPath, SITE } from "@/lib/site";

export function Navbar() {
  const { lang, setLang, t } = useLanguage();
  const [scrolled, setScrolled] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);

  const navItems = [
    { href: "#features", label: t.nav.features },
    { href: "#astra-client", label: t.nav.client },
    { href: "#profiles", label: t.nav.profiles },
    { href: "#download", label: t.nav.download },
  ];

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

          <nav className="nav-links" aria-label={t.nav.mainNav}>
            {navItems.map((item) => (
              <a key={item.href} href={item.href}>
                {item.label}
              </a>
            ))}
          </nav>

          <div className="nav-actions">
            <div className="lang-switch" role="group" aria-label="Language">
              <button
                type="button"
                className={lang === "en" ? "active" : ""}
                onClick={() => setLang("en")}
                aria-pressed={lang === "en"}
              >
                EN
              </button>
              <button
                type="button"
                className={lang === "pl" ? "active" : ""}
                onClick={() => setLang("pl")}
                aria-pressed={lang === "pl"}
              >
                PL
              </button>
            </div>
            <a
              href={SITE.githubUrl}
              target="_blank"
              rel="noreferrer"
              className="btn btn-sm btn-ghost"
            >
              <GitHubIcon size={16} />
              {t.nav.github}
            </a>
            <a href={SITE.releasesUrl} target="_blank" rel="noreferrer" className="btn btn-sm btn-green">
              <Download size={15} />
              {t.nav.download}
            </a>
          </div>

          <button
            type="button"
            className="mobile-toggle"
            aria-label={menuOpen ? t.nav.closeMenu : t.nav.openMenu}
            aria-expanded={menuOpen}
            onClick={() => setMenuOpen((prev) => !prev)}
          >
            {menuOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
        </div>
      </header>

      {menuOpen && (
        <nav className="mobile-menu" aria-label={t.nav.mobileNav}>
          {navItems.map((item) => (
            <a key={item.href} href={item.href} onClick={() => setMenuOpen(false)}>
              {item.label}
            </a>
          ))}
          <a href={SITE.githubUrl} target="_blank" rel="noreferrer" onClick={() => setMenuOpen(false)}>
            {t.nav.github}
          </a>
          <div className="mobile-lang">
            <div className="lang-switch" role="group" aria-label="Language">
              <button
                type="button"
                className={lang === "en" ? "active" : ""}
                onClick={() => setLang("en")}
                aria-pressed={lang === "en"}
              >
                EN
              </button>
              <button
                type="button"
                className={lang === "pl" ? "active" : ""}
                onClick={() => setLang("pl")}
                aria-pressed={lang === "pl"}
              >
                PL
              </button>
            </div>
          </div>
        </nav>
      )}
    </>
  );
}
