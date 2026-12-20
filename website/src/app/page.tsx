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
import { Navbar } from "@/components/Navbar";
import { assetPath, SITE } from "@/lib/site";

const FEATURES = [
  {
    icon: ShieldCheck,
    title: "Logowanie Microsoft",
    description:
      "Bezpieczny przepływ Device Code → Xbox Live SISU/XAL → XSTS → Minecraft Services z automatycznym odświeżaniem sesji.",
    bg: "/assets/card-bg-1.webp",
  },
  {
    icon: Boxes,
    title: "Izolowane profile",
    description:
      "Osobny katalog gry, wersja Minecrafta, loader, ilość RAM i lista modów dla każdego profilu.",
    bg: "/assets/card-bg-2.webp",
  },
  {
    icon: Package,
    title: "Mody i modpacki Modrinth",
    description:
      "Wyszukuj i instaluj mody bezpośrednio pod wersję i loader profilu albo importuj paczki .mrpack jednym kliknięciem.",
    bg: "/assets/card-bg-3.webp",
  },
  {
    icon: Sparkles,
    title: "Wbudowany Astra Client",
    description:
      "Lekki mod Fabric z eleganckim menu, konfigurowalnym HUD-em, trwałością zbroi i pełną jasnością.",
    bg: "/assets/card-bg-4.webp",
  },
  {
    icon: Cpu,
    title: "Szybki backend Rust",
    description:
      "Lekka aplikacja Tauri 2 z pobieraniem bibliotek, natives i assetów oraz pełną weryfikacją sum SHA-1.",
    bg: "/assets/card-bg-5.webp",
  },
  {
    icon: Terminal,
    title: "Konsola i logi gry",
    description:
      "Pasek postępu instalacji oraz podgląd stdout/stderr na żywo. Pełny log zapisuje się w katalogu profilu.",
    bg: "/assets/card-bg-6.webp",
  },
];

const HUD_MODULES = [
  { icon: "/assets/hud-fps.png", label: "Licznik FPS" },
  { icon: "/assets/hud-ping.png", label: "Ping serwera" },
  { icon: "/assets/hud-coords.png", label: "Koordynaty XYZ" },
  { icon: "/assets/hud-armor.png", label: "Trwałość zbroi" },
  { icon: "/assets/hud-compass.png", label: "Kierunek świata" },
  { icon: "/assets/hud-clock.png", label: "Zegar w grze" },
  { icon: "/assets/hud-speed.png", label: "Prędkość ruchu" },
  { icon: "/assets/hud-server.png", label: "Info o serwerze" },
];

const PROFILES = [
  {
    name: "Vanilla",
    description: "Czysty Minecraft pobierany prosto z oficjalnych serwerów Mojang z weryfikacją SHA-1.",
    image: "/assets/profile-vanilla.webp",
    status: "Gotowe",
    ready: true,
  },
  {
    name: "Fabric",
    description: "Pełna obsługa Fabric Loader oraz automatyczna integracja wbudowanego moda Astra Client.",
    image: "/assets/profile-fabric.webp",
    status: "Gotowe",
    ready: true,
  },
  {
    name: "Forge",
    description: "Widoczny w kreatorze profili — dedykowany instalator loadera jest w trakcie przygotowania.",
    image: "/assets/profile-forge.webp",
    status: "Wkrótce",
    ready: false,
  },
  {
    name: "NeoForge",
    description: "Nowoczesna gałąź dla modów. Wsparcie instalatora pojawi się w kolejnych wydaniach.",
    image: "/assets/profile-neoforge.webp",
    status: "Wkrótce",
    ready: false,
  },
];

export default function HomePage() {
  return (
    <>
      <Navbar />

      <main>
        <Hero />

        {/* Funkcje */}
        <section id="funkcje" className="section">
          <div className="container">
            <div className="section-head">
              <div className="eyebrow">Możliwości</div>
              <h2>Wszystko, czego potrzebujesz do gry</h2>
              <p>
                Zaprojektowany z myślą o szybkości, przejrzystości i wygodnym zarządzaniu instalacjami
                Minecraft: Java Edition.
              </p>
            </div>

            <div className="features-grid">
              {FEATURES.map((feature) => {
                const Icon = feature.icon;
                return (
                  <article key={feature.title} className="feature-card">
                    <img
                      src={assetPath(feature.bg)}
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
                alt="Astra Client — wbudowany mod Fabric"
              />
              <div className="client-visual-badge">
                <Sparkles size={15} color="#ffae5e" />
                Wielowersyjny: {SITE.mcSupport}
              </div>
            </div>

            <div className="client-copy">
              <div className="eyebrow">Astra Client</div>
              <h2>Wbudowany mod Fabric, gotowy po instalacji</h2>
              <p>
                Astra Client dodaje stonowane menu, tryb pełnej jasności i zestaw lekkich modułów
                HUD, które dopasujesz do własnego stylu gry. Obsługuje profile Fabric dla wersji{" "}
                {SITE.mcSupport}.
              </p>

              <div className="hud-grid">
                {HUD_MODULES.map((mod) => (
                  <div key={mod.label} className="hud-chip">
                    <img src={assetPath(mod.icon)} alt="" width={24} height={24} />
                    <span>{mod.label}</span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </section>

        {/* Profile */}
        <section id="profile" className="section">
          <div className="container">
            <div className="section-head">
              <div className="eyebrow">Profile i loadery</div>
              <h2>Jedno miejsce na każdą wersję</h2>
              <p>
                Przełączaj się między czystym Vanilla, zoptymalizowanym Fabric i paczkami modów bez
                mieszania plików i ustawień.
              </p>
            </div>

            <div className="profiles-grid">
              {PROFILES.map((profile) => (
                <article key={profile.name} className="profile-card">
                  <div className="profile-art">
                    <img src={assetPath(profile.image)} alt={profile.name} />
                    <span className={`profile-status ${profile.ready ? "ready" : "soon"}`}>
                      {profile.status}
                    </span>
                  </div>
                  <div className="profile-body">
                    <h3>{profile.name}</h3>
                    <p>{profile.description}</p>
                  </div>
                </article>
              ))}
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
                <div className="eyebrow">Modrinth</div>
                <h3>Mody i paczki .mrpack</h3>
                <p>
                  Wyszukuj polecane mody dopasowane do aktywnego profilu albo importuj własne pliki{" "}
                  <code>.jar</code> i paczki <code>.mrpack</code> bez ręcznego kopiowania folderów.
                </p>
              </div>
              <div className="banner-actions">
                <a href="#pobierz" className="btn btn-orange">
                  <Download size={16} />
                  Wypróbuj w launcherze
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
                <div className="eyebrow">Polecany serwer</div>
                <h3>Zagraj na {SITE.serverName}</h3>
                <p>
                  Skopiuj adres serwera i dołącz prosto z poziomu Astra Launchera na jednym kliknięciu.
                </p>
              </div>
              <div className="banner-actions">
                <CopyServerButton address={SITE.serverAddress} />
              </div>
            </article>
          </div>
        </section>

        {/* Pobierz */}
        <section id="pobierz" className="section">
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
                <div className="eyebrow">Pobieranie</div>
                <h2>Zacznij grać z Astra Launcher</h2>
                <p>
                  Pobierz najnowsze wydanie dla Windows z GitHub Releases lub zbuduj aplikację ze
                  źródeł. Open source i bez reklam.
                </p>

                <div className="download-actions">
                  <a
                    href={SITE.releasesUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="btn btn-lg btn-green"
                  >
                    <Download size={19} />
                    Pobierz najnowszą wersję
                  </a>
                  <a
                    href={SITE.githubUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="btn btn-lg btn-ghost"
                  >
                    <GitHubIcon size={18} />
                    Zobacz na GitHubie
                  </a>
                </div>

                <div className="req-row">
                  <span>
                    <Monitor size={15} />
                    Windows 10/11 + WebView2
                  </span>
                  <span>
                    <Wrench size={15} />
                    Java 21 (do gry)
                  </span>
                  <span>
                    <ShieldCheck size={15} />
                    Konto Microsoft / Java Edition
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
            <p className="footer-note">
              Projekt nie jest powiązany z Mojang Studios ani Microsoft Corporation.
            </p>
          </div>

          <div className="footer-links">
            <a href={SITE.githubUrl} target="_blank" rel="noreferrer">
              GitHub
            </a>
            <a href={SITE.releasesUrl} target="_blank" rel="noreferrer">
              Wydania
            </a>
            <a href={SITE.issuesUrl} target="_blank" rel="noreferrer">
              Zgłoś błąd
            </a>
          </div>
        </div>
      </footer>
    </>
  );
}
