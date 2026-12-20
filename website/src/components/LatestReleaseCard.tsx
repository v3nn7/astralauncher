"use client";

import { useEffect, useState } from "react";
import { Download, RefreshCw } from "lucide-react";
import { useLanguage } from "@/components/LanguageProvider";
import { interpolate } from "@/lib/i18n";
import { SITE } from "@/lib/site";

interface ReleaseData {
  tagName: string;
  publishedAt: string | null;
  downloadUrl: string;
  assetName: string | null;
}

interface GithubAsset {
  name: string;
  browser_download_url: string;
}

interface GithubReleaseResponse {
  tag_name?: string;
  published_at?: string;
  html_url?: string;
  assets?: GithubAsset[];
}

export function LatestReleaseCard() {
  const { lang, t } = useLanguage();
  const [release, setRelease] = useState<ReleaseData | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    fetch(`https://api.github.com/repos/${SITE.githubRepo}/releases/latest`, {
      headers: { Accept: "application/vnd.github+json" },
    })
      .then((res) => (res.ok ? (res.json() as Promise<GithubReleaseResponse>) : null))
      .then((data) => {
        if (!active || !data?.tag_name) return;
        const assets = data.assets ?? [];
        const installer =
          assets.find((a) => a.name.toLowerCase().endsWith("-setup.exe")) ??
          assets.find((a) => a.name.toLowerCase().endsWith(".msi")) ??
          assets.find((a) => a.name.toLowerCase().endsWith(".exe"));
        setRelease({
          tagName: data.tag_name,
          publishedAt: data.published_at ?? null,
          downloadUrl: installer?.browser_download_url ?? data.html_url ?? SITE.releasesUrl,
          assetName: installer?.name ?? null,
        });
      })
      .catch(() => {
        // Fallback to static link silently
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  const versionLabel = release?.tagName ?? `v${SITE.version}`;
  const formattedDate = release?.publishedAt
    ? new Intl.DateTimeFormat(lang === "pl" ? "pl-PL" : "en-US", {
        year: "numeric",
        month: "short",
        day: "numeric",
      }).format(new Date(release.publishedAt))
    : null;

  return (
    <article className="banner-card">
      <div className="banner-overlay" aria-hidden="true" />
      <div className="banner-content">
        <div className="eyebrow">
          <RefreshCw size={12} />
          {t.banners.updatesEyebrow}
        </div>
        <h3>{t.banners.updatesTitle}</h3>
        <p>{t.banners.updatesDesc}</p>
        <div className="release-meta-row">
          <span className="release-chip">
            {loading
              ? t.banners.updatesChecking
              : interpolate(t.banners.updatesLatest, { version: versionLabel })}
          </span>
          {formattedDate && (
            <span className="release-date">
              {interpolate(t.banners.updatesDate, { date: formattedDate })}
            </span>
          )}
        </div>
      </div>
      <div className="banner-actions">
        <a
          href={release?.downloadUrl ?? SITE.releasesUrl}
          target="_blank"
          rel="noreferrer"
          className="btn btn-green"
        >
          <Download size={16} />
          {release
            ? interpolate(t.banners.updatesCta, { version: versionLabel })
            : t.banners.updatesFallbackCta}
        </a>
      </div>
    </article>
  );
}
