export const BASE_PATH = process.env.NEXT_PUBLIC_BASE_PATH ?? "";

export function assetPath(path: string): string {
  const normalized = path.startsWith("/") ? path : `/${path}`;
  return `${BASE_PATH}${normalized}`;
}

export const SITE = {
  name: "Astra Launcher",
  shortName: "Astra",
  tagline: "Nowoczesny launcher Minecraft: Java Edition",
  description:
    "Szybki i dopracowany launcher Minecraft: Java Edition zbudowany w Rust, Tauri 2 i Svelte. Logowanie Microsoft, profile Vanilla i Fabric, modpacki i mody z Modrinth oraz wbudowany Astra Client.",
  githubUrl: "https://github.com/v3nn7/astralauncher",
  releasesUrl: "https://github.com/v3nn7/astralauncher/releases/latest",
  issuesUrl: "https://github.com/v3nn7/astralauncher/issues",
  serverAddress: "mysticube.pl",
  serverName: "Mysticube",
  version: "0.1.0",
  mcSupport: "1.20.x · 1.21.x · 26.x",
} as const;
