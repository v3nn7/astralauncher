export type Lang = "en" | "pl";

export const DEFAULT_LANG: Lang = "en";

export const TRANSLATIONS = {
  en: {
    meta: {
      title: "Astra Launcher — Modern Minecraft: Java Edition Launcher",
      description:
        "A fast, polished Minecraft: Java Edition launcher built with Rust, Tauri 2, and Svelte. Microsoft sign-in, Vanilla & Fabric profiles, Modrinth mods & modpacks, and the built-in Astra Client.",
    },
    nav: {
      features: "Features",
      client: "Astra Client",
      profiles: "Profiles",
      download: "Download",
      github: "GitHub",
      openMenu: "Open menu",
      closeMenu: "Close menu",
      mainNav: "Main navigation",
      mobileNav: "Mobile navigation",
    },
    hero: {
      badge: "Version {version} · Minecraft {mcSupport}",
      toDay: "Day",
      toNight: "Night",
      toDayLabel: "Switch scene to day",
      toNightLabel: "Switch scene to night",
      titleStart: "Minecraft on your terms. ",
      titleAccent: "Fast and clean.",
      lead:
        "A fast, modern Minecraft: Java Edition launcher built with Rust, Tauri 2, and Svelte. Microsoft sign-in, Vanilla & Fabric profiles, Modrinth mods and modpacks, plus the built-in Astra Client.",
      ctaDownload: "Download for Windows",
      ctaSource: "Source Code",
      metaAuth: "Microsoft Sign-In (XAL)",
      metaStack: "Rust + Tauri 2 + Svelte",
      metaHash: "SHA-1 Verification",
    },
    features: {
      eyebrow: "Capabilities",
      title: "Everything you need to play",
      subtitle:
        "Designed for speed, clarity, and effortless management of your Minecraft: Java Edition instances.",
      items: [
        {
          title: "Microsoft Sign-In",
          description:
            "Secure Device Code → Xbox Live SISU/XAL → XSTS → Minecraft Services flow with automatic session refresh.",
        },
        {
          title: "Isolated Profiles",
          description:
            "Dedicated game directory, Minecraft version, loader, RAM allocation, and mod list for every profile.",
        },
        {
          title: "Modrinth Mods & Modpacks",
          description:
            "Search and install mods matched to your profile's version and loader, or import .mrpack modpacks in one click.",
        },
        {
          title: "Built-in Astra Client",
          description:
            "Lightweight Fabric mod with a clean menu, configurable HUD modules, armor durability, and fullbright.",
        },
        {
          title: "Fast Rust Backend",
          description:
            "Lightweight Tauri 2 desktop app handling libraries, natives, and assets with full SHA-1 checksum verification.",
        },
        {
          title: "Live Console & Logs",
          description:
            "Real-time install progress bar and live stdout/stderr viewer. Full logs are saved inside each profile folder.",
        },
      ],
    },
    client: {
      eyebrow: "Astra Client",
      badge: "Multiversion: {mcSupport}",
      title: "Built-in Fabric mod, ready out of the box",
      description:
        "Astra Client adds a minimal in-game menu, fullbright mode, and a set of lightweight HUD modules you can tailor to your playstyle. Supports Fabric profiles for {mcSupport}.",
      hud: [
        "FPS Counter",
        "Server Ping",
        "XYZ Coordinates",
        "Armor Durability",
        "Compass Direction",
        "In-Game Clock",
        "Movement Speed",
        "Server Info",
      ],
    },
    profiles: {
      eyebrow: "Profiles & Loaders",
      title: "One place for every version",
      subtitle:
        "Switch between clean Vanilla, optimized Fabric, and modpacks without mixing files or settings.",
      ready: "Ready",
      soon: "Soon",
      items: [
        {
          name: "Vanilla",
          description:
            "Clean Minecraft downloaded straight from official Mojang servers with SHA-1 verification.",
        },
        {
          name: "Fabric",
          description:
            "Full Fabric Loader support with automatic integration for the built-in Astra Client mod.",
        },
        {
          name: "Forge",
          description:
            "Visible in the profile creator — a dedicated loader installer is planned for a future update.",
        },
        {
          name: "NeoForge",
          description:
            "Modern modding branch. Installer support will arrive in upcoming releases.",
        },
      ],
    },
    banners: {
      modrinthEyebrow: "Modrinth",
      modrinthTitle: "Mods & .mrpack modpacks",
      modrinthDescPrefix:
        "Browse recommended mods tailored to your active profile, or import your own ",
      modrinthDescMid: " files and ",
      modrinthDescSuffix: " packs without manually copying folders.",
      modrinthCta: "Try it in the launcher",
      updatesEyebrow: "Auto Updates",
      updatesTitle: "Always up to date",
      updatesDesc:
        "Astra Launcher checks GitHub Releases automatically so you get fixes and new features right away.",
      updatesChecking: "Checking latest release…",
      updatesLatest: "Latest: {version}",
      updatesDate: "Released {date}",
      updatesCta: "Download {version}",
      updatesFallbackCta: "View releases",
    },
    download: {
      eyebrow: "Download",
      title: "Start playing with Astra Launcher",
      subtitle:
        "Grab the latest Windows release from GitHub Releases or build from source. Open source and ad-free.",
      ctaRelease: "Download latest release",
      ctaGithub: "View on GitHub",
      reqOs: "Windows 10/11 + WebView2",
      reqJava: "Java 21 (for playing)",
      reqAccount: "Microsoft Account / Java Edition",
    },
    footer: {
      note: "Not affiliated with Mojang Studios or Microsoft Corporation.",
      github: "GitHub",
      releases: "Releases",
      issues: "Report an issue",
    },
  },
  pl: {
    meta: {
      title: "Astra Launcher — Nowoczesny launcher Minecraft: Java Edition",
      description:
        "Szybki i dopracowany launcher Minecraft: Java Edition zbudowany w Rust, Tauri 2 i Svelte. Logowanie Microsoft, profile Vanilla i Fabric, modpacki i mody z Modrinth oraz wbudowany Astra Client.",
    },
    nav: {
      features: "Funkcje",
      client: "Astra Client",
      profiles: "Profile",
      download: "Pobierz",
      github: "GitHub",
      openMenu: "Otwórz menu",
      closeMenu: "Zamknij menu",
      mainNav: "Główna nawigacja",
      mobileNav: "Menu mobilne",
    },
    hero: {
      badge: "Wersja {version} · Minecraft {mcSupport}",
      toDay: "Dzień",
      toNight: "Noc",
      toDayLabel: "Przełącz scenę na dzień",
      toNightLabel: "Przełącz scenę na noc",
      titleStart: "Minecraft na Twoich zasadach. ",
      titleAccent: "Szybko i czysto.",
      lead:
        "Szybki i dopracowany launcher Minecraft: Java Edition zbudowany w Rust, Tauri 2 i Svelte. Logowanie Microsoft, profile Vanilla i Fabric, modpacki i mody z Modrinth oraz wbudowany Astra Client.",
      ctaDownload: "Pobierz dla Windows",
      ctaSource: "Kod źródłowy",
      metaAuth: "Logowanie Microsoft (XAL)",
      metaStack: "Rust + Tauri 2 + Svelte",
      metaHash: "Weryfikacja SHA-1",
    },
    features: {
      eyebrow: "Możliwości",
      title: "Wszystko, czego potrzebujesz do gry",
      subtitle:
        "Zaprojektowany z myślą o szybkości, przejrzystości i wygodnym zarządzaniu instalacjami Minecraft: Java Edition.",
      items: [
        {
          title: "Logowanie Microsoft",
          description:
            "Bezpieczny przepływ Device Code → Xbox Live SISU/XAL → XSTS → Minecraft Services z automatycznym odświeżaniem sesji.",
        },
        {
          title: "Izolowane profile",
          description:
            "Osobny katalog gry, wersja Minecrafta, loader, ilość RAM i lista modów dla każdego profilu.",
        },
        {
          title: "Mody i modpacki Modrinth",
          description:
            "Wyszukuj i instaluj mody bezpośrednio pod wersję i loader profilu albo importuj paczki .mrpack jednym kliknięciem.",
        },
        {
          title: "Wbudowany Astra Client",
          description:
            "Lekki mod Fabric z eleganckim menu, konfigurowalnym HUD-em, trwałością zbroi i pełną jasnością.",
        },
        {
          title: "Szybki backend Rust",
          description:
            "Lekka aplikacja Tauri 2 z pobieraniem bibliotek, natives i assetów oraz pełną weryfikacją sum SHA-1.",
        },
        {
          title: "Konsola i logi gry",
          description:
            "Pasek postępu instalacji oraz podgląd stdout/stderr na żywo. Pełny log zapisuje się w katalogu profilu.",
        },
      ],
    },
    client: {
      eyebrow: "Astra Client",
      badge: "Wielowersyjny: {mcSupport}",
      title: "Wbudowany mod Fabric, gotowy po instalacji",
      description:
        "Astra Client dodaje stonowane menu, tryb pełnej jasności i zestaw lekkich modułów HUD, które dopasujesz do własnego stylu gry. Obsługuje profile Fabric dla wersji {mcSupport}.",
      hud: [
        "Licznik FPS",
        "Ping serwera",
        "Koordynaty XYZ",
        "Trwałość zbroi",
        "Kierunek świata",
        "Zegar w grze",
        "Prędkość ruchu",
        "Info o serwerze",
      ],
    },
    profiles: {
      eyebrow: "Profile i loadery",
      title: "Jedno miejsce na każdą wersję",
      subtitle:
        "Przełączaj się między czystym Vanilla, zoptymalizowanym Fabric i paczkami modów bez mieszania plików i ustawień.",
      ready: "Gotowe",
      soon: "Wkrótce",
      items: [
        {
          name: "Vanilla",
          description:
            "Czysty Minecraft pobierany prosto z oficjalnych serwerów Mojang z weryfikacją SHA-1.",
        },
        {
          name: "Fabric",
          description:
            "Pełna obsługa Fabric Loader oraz automatyczna integracja wbudowanego moda Astra Client.",
        },
        {
          name: "Forge",
          description:
            "Widoczny w kreatorze profili — dedykowany instalator loadera jest w trakcie przygotowania.",
        },
        {
          name: "NeoForge",
          description:
            "Nowoczesna gałąź dla modów. Wsparcie instalatora pojawi się w kolejnych wydaniach.",
        },
      ],
    },
    banners: {
      modrinthEyebrow: "Modrinth",
      modrinthTitle: "Mody i paczki .mrpack",
      modrinthDescPrefix:
        "Wyszukuj polecane mody dopasowane do aktywnego profilu albo importuj własne pliki ",
      modrinthDescMid: " i paczki ",
      modrinthDescSuffix: " bez ręcznego kopiowania folderów.",
      modrinthCta: "Wypróbuj w launcherze",
      updatesEyebrow: "Aktualizacje",
      updatesTitle: "Zawsze aktualny",
      updatesDesc:
        "Astra Launcher automatycznie sprawdza GitHub Releases, więc od razu dostajesz poprawki i nowości.",
      updatesChecking: "Sprawdzam najnowsze wydanie…",
      updatesLatest: "Najnowsza: {version}",
      updatesDate: "Wydano {date}",
      updatesCta: "Pobierz {version}",
      updatesFallbackCta: "Zobacz wydania",
    },
    download: {
      eyebrow: "Pobieranie",
      title: "Zacznij grać z Astra Launcher",
      subtitle:
        "Pobierz najnowsze wydanie dla Windows z GitHub Releases lub zbuduj aplikację ze źródeł. Open source i bez reklam.",
      ctaRelease: "Pobierz najnowszą wersję",
      ctaGithub: "Zobacz na GitHubie",
      reqOs: "Windows 10/11 + WebView2",
      reqJava: "Java 21 (do gry)",
      reqAccount: "Konto Microsoft / Java Edition",
    },
    footer: {
      note: "Projekt nie jest powiązany z Mojang Studios ani Microsoft Corporation.",
      github: "GitHub",
      releases: "Wydania",
      issues: "Zgłoś błąd",
    },
  },
} as const;

export function interpolate(
  template: string,
  values: Record<string, string>,
): string {
  return template.replace(/\{(\w+)\}/g, (_, key: string) => values[key] ?? "");
}
