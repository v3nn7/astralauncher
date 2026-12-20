"use client";

import { useState } from "react";
import { Download, Layers, Moon, ShieldCheck, Sun, Zap } from "lucide-react";
import { GitHubIcon } from "@/components/GitHubIcon";
import { useLanguage } from "@/components/LanguageProvider";
import { interpolate } from "@/lib/i18n";
import { assetPath, SITE } from "@/lib/site";

export function Hero() {
  const { t } = useLanguage();
  const [night, setNight] = useState(true);
  const [offset, setOffset] = useState({ x: 0, y: 0 });

  function handlePointerMove(event: React.PointerEvent<HTMLElement>) {
    const rect = event.currentTarget.getBoundingClientRect();
    const x = (event.clientX - rect.left) / rect.width - 0.5;
    const y = (event.clientY - rect.top) / rect.height - 0.5;
    setOffset({ x, y });
  }

  const shift = (strength: number) => ({
    transform: `translate3d(${offset.x * strength}px, ${offset.y * strength * 0.65}px, 0)`,
  });

  return (
    <section
      id="start"
      className="hero"
      onPointerMove={handlePointerMove}
      onPointerLeave={() => setOffset({ x: 0, y: 0 })}
    >
      <div className="hero-scene" aria-hidden="true">
        {/* Day layers */}
        <img
          src={assetPath("/assets/hero-sky.webp")}
          alt=""
          className={`hero-layer ${night ? "hidden" : ""}`}
          style={shift(8)}
        />
        <img
          src={assetPath("/assets/hero-mountains.webp")}
          alt=""
          className={`hero-layer ${night ? "hidden" : ""}`}
          style={shift(16)}
        />
        <img
          src={assetPath("/assets/hero-hills.webp")}
          alt=""
          className={`hero-layer ${night ? "hidden" : ""}`}
          style={shift(26)}
        />
        <img
          src={assetPath("/assets/hero-foreground.webp")}
          alt=""
          className={`hero-layer ${night ? "hidden" : ""}`}
          style={shift(36)}
        />

        {/* Night layers */}
        <img
          src={assetPath("/assets/hero-night-sky.webp")}
          alt=""
          className={`hero-layer ${night ? "" : "hidden"}`}
          style={shift(8)}
        />
        <img
          src={assetPath("/assets/hero-night-mountains.webp")}
          alt=""
          className={`hero-layer ${night ? "" : "hidden"}`}
          style={shift(16)}
        />
        <img
          src={assetPath("/assets/hero-night-hills.webp")}
          alt=""
          className={`hero-layer ${night ? "" : "hidden"}`}
          style={shift(26)}
        />
        <img
          src={assetPath("/assets/hero-night-foreground.webp")}
          alt=""
          className={`hero-layer ${night ? "" : "hidden"}`}
          style={shift(36)}
        />

        <div className="hero-vignette" />
      </div>

      <div className="container hero-content">
        <div className="hero-top-row">
          <div className="pill">
            <span className="pill-dot" />
            {interpolate(t.hero.badge, {
              version: SITE.version,
              mcSupport: SITE.mcSupport,
            })}
          </div>
          <button
            type="button"
            className="theme-toggle"
            onClick={() => setNight((prev) => !prev)}
            aria-label={night ? t.hero.toDayLabel : t.hero.toNightLabel}
          >
            {night ? <Sun size={15} /> : <Moon size={15} />}
            <span>{night ? t.hero.toDay : t.hero.toNight}</span>
          </button>
        </div>

        <img
          src={assetPath("/assets/astra-wordmark.webp")}
          alt={SITE.name}
          className="hero-wordmark"
        />

        <h1 className="hero-title">
          {t.hero.titleStart}
          <span>{t.hero.titleAccent}</span>
        </h1>

        <p className="hero-lead">{t.hero.lead}</p>

        <div className="hero-cta">
          <a href={SITE.releasesUrl} target="_blank" rel="noreferrer" className="btn btn-lg btn-green">
            <Download size={19} />
            {t.hero.ctaDownload}
          </a>
          <a href={SITE.githubUrl} target="_blank" rel="noreferrer" className="btn btn-lg btn-ghost">
            <GitHubIcon size={18} />
            {t.hero.ctaSource}
          </a>
        </div>

        <div className="hero-meta">
          <span>
            <ShieldCheck size={16} color="#5ee27f" />
            {t.hero.metaAuth}
          </span>
          <span>
            <Zap size={16} color="#ffae5e" />
            {t.hero.metaStack}
          </span>
          <span>
            <Layers size={16} color="#7bd4ff" />
            {t.hero.metaHash}
          </span>
        </div>
      </div>
    </section>
  );
}
