"use client";

import {
  Boxes,
  Cpu,
  Download,
  Monitor,
  Package,
  ShieldCheck,
  Sparkles,
  Terminal,
  Wrench,
} from "lucide-react";
import { CopyServerButton } from "@/components/CopyServerButton";
import { GitHubIcon } from "@/components/GitHubIcon";
import { Hero } from "@/components/Hero";
import { useLanguage } from "@/components/LanguageProvider";
import { Navbar } from "@/components/Navbar";
import { interpolate } from "@/lib/i18n";
import { assetPath, SITE } from "@/lib/site";

const FEATURE_META = [
  { icon: ShieldCheck, bg: "/assets/card-bg-1.webp" },
  { icon: Boxes, bg: "/assets/card-bg-2.webp" },
  { icon: Package, bg: "/assets/card-bg-3.webp" },
  { icon: Sparkles, bg: "/assets/card-bg-4.webp" },
  { icon: Cpu, bg: "/assets/card-bg-5.webp" },
  { icon: Terminal, bg: "/assets/card-bg-6.webp" },
];

const HUD_ICONS = [
  "/assets/hud-fps.png",
  "/assets/hud-ping.png",
  "/assets/hud-coords.png",
  "/assets/hud-armor.png",
  "/assets/hud-compass.png",
  "/assets/hud-clock.png",
  "/assets/hud-speed.png",
  "/assets/hud-server.png",
];

const PROFILE_META = [
  { image: "/assets/profile-vanilla.webp", ready: true },
  { image: "/assets/profile-fabric.webp", ready: true },
  { image: "/assets/profile-forge.webp", ready: false },
  { image: "/assets/profile-neoforge.webp", ready: false },
];

export function LandingPage() {
  const { t } = useLanguage();

  return (
    <>
      <Navbar />

      <main>
        <Hero />

        {/* Features */}
        <section id="features" className="section">
          <div className="container">
            <div className="section-head">
              <div className="eyebrow">{t.features.eyebrow}</div>
              <h2>{t.features.title}</h2>
              <p>{t.features.subtitle}</p>
            </div>

            <div className="features-grid">
              {t.features.items.map((feature, index) => {
                const meta = FEATURE_META[index];
                const Icon = meta.icon;
                return (
                  <article key={feature.title} className="feature-card">
                    <img
                      src={assetPath(meta.bg)}
                      alt=""
                      className="feature-card-bg"
                      aria-hidden="true"
                    />
                    <div className="feature-card-inner">
                      <div className="feature-icon">
                        <Icon size={21} />
                      </div>
                      <h3>{feature.title}</h3>
                      <p>{feature.description}</p>
                    </div>
                  </article>
                );
              })}
            </div>
          </div>
        </section>

        {/* Astra Client */}
        <section id="astra-client" className="section section-alt">
          <div className="container client-grid">
            <div className="client-visual">
              <img
                src={assetPath("/assets/astra-client-hero.webp")}
                alt="Astra Client"
              />
              <div className="client-visual-badge">
                <Sparkles size={15} color="#ffae5e" />
                {interpolate(t.client.badge, { mcSupport: SITE.mcSupport })}
              </div>
            </div>

            <div className="client-copy">
              <div className="eyebrow">{t.client.eyebrow}</div>
              <h2>{t.client.title}</h2>
              <p>{interpolate(t.client.description, { mcSupport: SITE.mcSupport })}</p>

              <div className="hud-grid">
                {t.client.hud.map((label, index) => (
                  <div key={label} className="hud-chip">
                    <img src={assetPath(HUD_ICONS[index])} alt="" width={24} height={24} />
                    <span>{label}</span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </section>

        {/* Profiles */}
        <section id="profiles" className="section">
          <div className="container">
            <div className="section-head">
              <div className="eyebrow">{t.profiles.eyebrow}</div>
              <h2>{t.profiles.title}</h2>
              <p>{t.profiles.subtitle}</p>
            </div>

            <div className="profiles-grid">
              {t.profiles.items.map((profile, index) => {
                const meta = PROFILE_META[index];
                return (
                  <article key={profile.name} className="profile-card">
                    <div className="profile-art">
                      <img src={assetPath(meta.image)} alt={profile.name} />
                      <span className={`profile-status ${meta.ready ? "ready" : "soon"}`}>
                        {meta.ready ? t.profiles.ready : t.profiles.soon}
                      </span>
                    </div>
                    <div className="profile-body">
                      <h3>{profile.name}</h3>
                      <p>{profile.description}</p>
                    </div>
                  </article>
                );
              })}
            </div>
          </div>
        </section>

        {/* Modrinth + Mysticube */}
        <section className="section section-alt">
          <div className="container banner-grid">
            <article className="banner-card">
              <img
                src={assetPath("/assets/modrinth-bg.webp")}
                alt=""
                className="banner-bg"
                aria-hidden="true"
              />
              <div className="banner-overlay" aria-hidden="true" />
              <div className="banner-content">
                <div className="eyebrow">{t.banners.modrinthEyebrow}</div>
                <h3>{t.banners.modrinthTitle}</h3>
                <p>
                  {t.banners.modrinthDescPrefix}
                  <code>.jar</code>
                  {t.banners.modrinthDescMid}
                  <code>.mrpack</code>
                  {t.banners.modrinthDescSuffix}
                </p>
              </div>
              <div className="banner-actions">
                <a href="#download" className="btn btn-orange">
                  <Download size={16} />
                  {t.banners.modrinthCta}
                </a>
              </div>
            </article>

            <article className="banner-card">
              <img
                src={assetPath("/assets/server-default.webp")}
                alt=""
                className="banner-bg"
                aria-hidden="true"
              />
              <div className="banner-overlay" aria-hidden="true" />
              <div className="banner-content">
                <div className="eyebrow">{t.banners.serverEyebrow}</div>
                <h3>{interpolate(t.banners.serverTitle, { serverName: SITE.serverName })}</h3>
                <p>{t.banners.serverDesc}</p>
              </div>
              <div className="banner-actions">
                <CopyServerButton address={SITE.serverAddress} />
              </div>
            </article>
          </div>
        </section>

        {/* Download */}
        <section id="download" className="section">
          <div className="container">
            <div className="download-box">
              <img
                src={assetPath("/assets/loading-bg.webp")}
                alt=""
                className="download-bg"
                aria-hidden="true"
              />
              <div className="download-overlay" aria-hidden="true" />
              <div className="download-inner">
                <div className="eyebrow">{t.download.eyebrow}</div>
                <h2>{t.download.title}</h2>
                <p>{t.download.subtitle}</p>

                <div className="download-actions">
                  <a
                    href={SITE.releasesUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="btn btn-lg btn-green"
                  >
                    <Download size={19} />
                    {t.download.ctaRelease}
                  </a>
                  <a
                    href={SITE.githubUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="btn btn-lg btn-ghost"
                  >
                    <GitHubIcon size={18} />
                    {t.download.ctaGithub}
                  </a>
                </div>

                <div className="req-row">
                  <span>
                    <Monitor size={15} />
                    {t.download.reqOs}
                  </span>
                  <span>
                    <Wrench size={15} />
                    {t.download.reqJava}
                  </span>
                  <span>
                    <ShieldCheck size={15} />
                    {t.download.reqAccount}
                  </span>
                </div>
              </div>
            </div>
          </div>
        </section>
      </main>

      <footer className="footer">
        <div className="container footer-inner">
          <div>
            <div className="brand">
              <img src={assetPath("/assets/astra-icon-256.webp")} alt="" width={28} height={28} />
              <span>{SITE.name}</span>
            </div>
            <p className="footer-note">{t.footer.note}</p>
          </div>

          <div className="footer-links">
            <a href={SITE.githubUrl} target="_blank" rel="noreferrer">
              {t.footer.github}
            </a>
            <a href={SITE.releasesUrl} target="_blank" rel="noreferrer">
              {t.footer.releases}
            </a>
            <a href={SITE.issuesUrl} target="_blank" rel="noreferrer">
              {t.footer.issues}
            </a>
          </div>
        </div>
      </footer>
    </>
  );
}
