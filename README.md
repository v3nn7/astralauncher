<div align="center">

<img src="website/public/assets/astra-wordmark.webp" alt="Astra Launcher" width="380" />

<p><strong>A fast, modern Minecraft: Java Edition launcher built with Rust, Tauri 2, and Svelte 5.</strong></p>

<p>
  <a href="https://github.com/v3nn7/astralauncher/releases/latest">
    <img src="https://img.shields.io/badge/version-0.1.1-e87920?style=flat-square" alt="Version" />
  </a>
  <img src="https://img.shields.io/badge/Minecraft-1.20.x%20%7C%201.21.x%20%7C%2026.x-2fcf5a?style=flat-square" alt="Minecraft Versions" />
  <img src="https://img.shields.io/badge/Tauri-2.x-24C8DB?style=flat-square&logo=tauri&logoColor=white" alt="Tauri 2" />
  <img src="https://img.shields.io/badge/Rust-stable-orange?style=flat-square&logo=rust&logoColor=white" alt="Rust" />
  <img src="https://img.shields.io/badge/Svelte-5-FF3E00?style=flat-square&logo=svelte&logoColor=white" alt="Svelte 5" />
</p>

<p>
  <a href="#features">Features</a> ·
  <a href="#astra-client">Astra Client</a> ·
  <a href="#getting-started">Getting Started</a> ·
  <a href="#building">Building</a> ·
  <a href="#website-github-pages">Website</a>
</p>

</div>

---

## Features

- **Microsoft Authentication** — Device Code → Xbox Live SISU/XAL → XSTS → Minecraft Services flow with automatic session refresh on restart.
- **Isolated Profiles** — Separate Minecraft version, loader, RAM allocation, and game directory per profile.
- **Vanilla & Fabric Support** — Dynamic Mojang version list and automatic downloads of client JARs, libraries, natives, and assets with SHA-1 verification.
- **Mods & Modpacks** — Built-in Modrinth browser filtered for the active profile version and loader, local `.jar` drag-in support, and `.mrpack` modpack import/installation.
- **Live Launch Progress & Console** — Real-time download progress bar and stdout/stderr game output viewer. Full logs are saved to `AstraLauncher/game/profiles/<profile>/logs/latest-launch.log`.
- **Clean Desktop UI** — Custom dark interface with avatar rendering, RAM controls, mod manager, and quick server launch.

> **Note:** Forge and NeoForge appear in the profile creator, but dedicated loader installers are not yet implemented.

---

## Astra Client

Astra Launcher ships with the built-in Fabric mod **Astra Client**, featuring:

- Minimal in-game menu and configurable HUD modules (FPS, ping, coordinates, armor durability, compass, clock, speed, server info)
- Fullbright mode
- Multiversion mappings in `src-tauri/builtin-mod/multiversion` for `1.20.x`, `1.21.x`, and `26.x`

You can rebuild the built-in mod after editing assets or mappings:

```powershell
npm run mod:build
```

---

## Getting Started

### Prerequisites

- [Node.js](https://nodejs.org/) 22+
- [Rust](https://rustup.rs/) (stable toolchain)
- Java 21 (for running Minecraft and rebuilding the built-in mod)
- WebView2 runtime on Windows

### Development

```powershell
npm install
npm run tauri dev
```

### Type Checking & Build Checks

```powershell
npm run check
npm run build
cargo check --manifest-path src-tauri\Cargo.toml
```

---

## Building

To produce a release executable and Windows installers (MSI / NSIS):

```powershell
npm run tauri build
```

Artifacts are generated inside `src-tauri/target/release/` and `src-tauri/target/release/bundle/`.

---

## Website (GitHub Pages)

The landing page lives in [`website/`](website/) and is built with Next.js static export (`output: "export"`).

```powershell
cd website
npm install
npm run dev     # local preview
npm run build   # static export to website/out
npm run lint    # TypeScript check
```

Pushing changes in `website/` to `main` triggers [`.github/workflows/pages.yml`](.github/workflows/pages.yml), which builds and deploys the site to GitHub Pages automatically.

---

## Authentication & Privacy

Astra Launcher does **not** require a custom Azure client secret. It uses the public Xbox Live identity flow for Minecraft:

1. A device code is displayed in the UI and copied to your clipboard.
2. Microsoft's sign-in page opens in your browser.
3. After approval, the Rust backend exchanges the token via XSTS, fetches your Minecraft profile, and verifies Java Edition ownership.

XAL tokens are stored locally in Astra's data directory and are never printed to logs or sent to any third-party server.

---

## Project Structure

```text
astralauncher/
├── src/                  # Svelte 5 + Vite frontend
├── src-tauri/            # Rust / Tauri 2 backend & built-in Fabric mod
├── website/              # Next.js static landing page (GitHub Pages)
└── .github/workflows/    # GitHub Pages deployment workflow
```

---

<div align="center">
  <sub>Astra Launcher is not affiliated with Mojang Studios or Microsoft Corporation.</sub>
</div>
