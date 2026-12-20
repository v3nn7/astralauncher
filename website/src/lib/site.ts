export const BASE_PATH = process.env.NEXT_PUBLIC_BASE_PATH ?? "";

export function assetPath(path: string): string {
  const normalized = path.startsWith("/") ? path : `/${path}`;
  return `${BASE_PATH}${normalized}`;
}

export const SITE = {
  name: "Astra Launcher",
  shortName: "Astra",
  tagline: "Modern Minecraft: Java Edition Launcher",
  description:
    "A fast, polished Minecraft: Java Edition launcher built with Rust, Tauri 2, and Svelte. Microsoft sign-in, Vanilla & Fabric profiles, Modrinth mods & modpacks, and the built-in Astra Client.",
  githubRepo: "v3nn7/astralauncher",
  githubUrl: "https://github.com/v3nn7/astralauncher",
  releasesUrl: "https://github.com/v3nn7/astralauncher/releases/latest",
  issuesUrl: "https://github.com/v3nn7/astralauncher/issues",
  version: "0.1.2",
  mcSupport: "1.20.x · 1.21.x · 26.x",
} as const;
