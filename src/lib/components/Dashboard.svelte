<script lang="ts">
  import { tick } from 'svelte';
  import Avatar from './Avatar.svelte';
  import Icon from './Icon.svelte';
  import HeroScene from './HeroScene.svelte';
  import { loaderIcon, profileBackground } from '../art';
  import astraWordmark from '../../assets/astra-wordmark.webp';
  import astraIcon from '../../assets/astra-icon-256.webp';
  import { pinnedServers, type DeviceCodeInfo, type LaunchLog, type LaunchProgress, type Profile } from '../types';

  export let username: string;
  export let skinUrl: string | null = null;
  export let authenticated: boolean;
  export let selectedProfile: Profile;
  export let profiles: Profile[];
  export let isLaunching = false;
  export let authBusy = false;
  export let deviceCode: DeviceCodeInfo | null = null;
  export let launchProgress: LaunchProgress | null = null;
  export let launchLogs: LaunchLog[] = [];
  export let launchConsoleOpen = false;
  export let onToggleConsole: () => void = () => undefined;
  export let onClearConsole: () => void = () => undefined;
  export let onPlay: () => void = () => undefined;
  export let onLogin: () => void = () => undefined;
  export let onOpenProfiles: () => void = () => undefined;
  export let onOpenMods: () => void = () => undefined;
  export let onSelectProfile: (id: string) => void = () => undefined;
  export let onOpenServers: () => void = () => undefined;
  export let onJoinServer: (address: string) => void = () => undefined;

  let consoleOutput: HTMLDivElement;

  $: orderedProfiles = [selectedProfile, ...profiles.filter((profile) => profile.id !== selectedProfile.id)];

  async function playProfile(id: string) {
    if (!authenticated) return onLogin();
    if (id !== selectedProfile.id) {
      onSelectProfile(id);
      await tick();
    }
    onPlay();
  }

  $: activeMods = selectedProfile.mods.filter((mod) => mod.enabled).length;
  $: if (launchConsoleOpen && launchLogs.length) {
    void tick().then(() => consoleOutput?.scrollTo({ top: consoleOutput.scrollHeight, behavior: 'smooth' }));
  }

  async function copyConsole() {
    const content = launchLogs.map((log) => `[${log.level.toUpperCase()}] ${log.message}`).join('\n');
    if (content && navigator.clipboard) await navigator.clipboard.writeText(content);
  }
</script>

<div class="dashboard page-enter">
  {#if deviceCode}
    <section class="device-card">
      <div class="device-card-icon"><Icon name="monitor" size={19} /></div>
      <div class="device-card-copy">
        <strong>Dokończ logowanie Microsoft</strong>
        <span>Otworzyliśmy stronę logowania. Wpisz kod pokazany poniżej.</span>
        <a href={deviceCode.full_verification_uri || deviceCode.verification_uri} target="_blank" rel="noreferrer">
          {deviceCode.verification_uri.replace('https://', '')}
          <Icon name="chevron-right" size={13} />
        </a>
      </div>
      <div class="device-code">
        <span>KOD URZĄDZENIA</span>
        <strong>{deviceCode.user_code}</strong>
        <small>Skopiowany do schowka</small>
      </div>
    </section>
  {/if}

  <header class="dash-header">
    <div class="dash-title">
      <img class="dash-logo" src={astraWordmark} alt="Astra" />
      <h1>Witamy ponownie, <span>{username}</span>!</h1>
    </div>
    <div class="dash-chips">
      <button class="chip" on:click={onOpenMods}><Icon name="package" size={15} /> Mody: {activeMods}</button>
      <span class="chip chip-accent"><span class:offline={!authenticated} class="chip-dot"></span>{authenticated ? 'Online' : 'Gość'}</span>
    </div>
  </header>

  <div class="dash-grid">
    <div class="dash-main">
      <section class="hero-banner">
        <HeroScene />

        <div class="hero-player">
          <span class="name-tag">{username}</span>
          <div class="hero-shadow"></div>
          <div class="hero-avatar"><Avatar username={username} skinUrl={skinUrl} size="large" /></div>
        </div>

        <div class="hero-badge">
          <Icon name="sparkles" size={16} />
          <div><strong>{authenticated ? 'Gotowy do gry' : 'Zaloguj się'}</strong><span>{selectedProfile.loader} {selectedProfile.version}</span></div>
        </div>

        <div class="account-dock">
          <button class="account-select" on:click={authenticated ? onOpenProfiles : onLogin} disabled={!authenticated && authBusy}>
            <Avatar username={username} skinUrl={skinUrl} size="small" />
            <span>{authenticated ? username : authBusy ? 'Łączenie…' : 'Zaloguj przez Microsoft'}</span>
            <Icon name={authenticated ? 'chevron-down' : 'link'} size={15} />
          </button>
        </div>
        <button class="hero-edit" on:click={onOpenProfiles} aria-label="Edytuj profil"><Icon name="sliders" size={16} /></button>
      </section>

  {#if launchProgress || isLaunching}
    <section class:launch-console-error={launchProgress?.status === 'error'} class="launch-console-card">
      <div class="launch-console-header">
        <div class="launch-console-title">
          <span class="launch-console-icon"><Icon name={launchProgress?.status === 'error' ? 'warning' : 'terminal'} size={16} /></span>
          <div><span class="section-kicker">START MINECRAFTA</span><strong>{launchProgress?.label ?? 'Uruchamianie Minecrafta…'}</strong></div>
        </div>
        <div class="launch-console-actions">
          {#if launchLogs.length > 0}<button on:click={() => void copyConsole()}><Icon name="copy" size={12} /> Kopiuj</button>{/if}
          {#if launchLogs.length > 0}<button on:click={onClearConsole}>Wyczyść</button>{/if}
          <button class="console-toggle" on:click={onToggleConsole}><Icon name={launchConsoleOpen ? 'chevron-up' : 'chevron-down'} size={13} /> {launchConsoleOpen ? 'Ukryj konsolę' : 'Pokaż konsolę'}</button>
        </div>
      </div>
      <div class="launch-progress-info">
        <div><span>{launchProgress?.detail ?? 'Czekam na informacje z procesu…'}</span><strong>{launchProgress ? `${Math.round(launchProgress.progress)}%` : '0%'}</strong></div>
        <div class="launch-progress-track"><span style={`width: ${Math.min(100, Math.max(0, launchProgress?.progress ?? 0))}%`}></span></div>
      </div>
      {#if launchConsoleOpen}
        <div class="console-meta"><span><i></i> KONSOLA URUCHOMIENIA</span><small>{launchLogs.length} wpisów • log na żywo</small></div>
        <div class="launch-console-output" bind:this={consoleOutput} aria-label="Konsola uruchomienia Minecrafta" aria-live="polite">
          {#if launchLogs.length === 0}<span class="console-empty">Oczekiwanie na logi procesu Minecrafta…</span>{/if}
          {#each launchLogs as log, index}
            <div class:console-line-error={log.level === 'error' || log.level === 'stderr'} class="console-line"><span class="console-index">{String(index + 1).padStart(3, '0')}</span><span class="console-level">{log.level.toUpperCase()}</span><span>{log.message}</span></div>
          {/each}
        </div>
      {/if}
    </section>
  {/if}

      <div class="recent-head">
        <span class="recent-title"><span class="clock"><Icon name="refresh" size={13} /></span> Ostatnio odtwarzane profile</span>
        <div class="edition-tabs"><span class="tab java">Java</span><span class="tab">{profiles.length} profili</span></div>
      </div>

      <section class="recent-list">
        {#each orderedProfiles as profile, index (profile.id)}
          <article class:featured={index === 0} class="recent-card" style={`--accent: ${profile.color}; --i: ${index}`}>
            {#if index === 0}<div class="recent-bg" style={`background-image: url(${profileBackground(profile)})`}></div><div class="recent-shade"></div>{/if}
            <img class="recent-icon" src={loaderIcon(profile.loader)} alt={profile.loader} />
            <div class="recent-copy">
              <strong>{profile.name}</strong>
              <span><Icon name="package" size={12} /> {profile.loader} {profile.version} · {profile.lastPlayed || 'Nigdy nie grano'} · {profile.mods.filter((mod) => mod.enabled).length} modów</span>
            </div>
            <button class="play-btn" on:click={() => void playProfile(profile.id)} disabled={isLaunching || (!authenticated && authBusy)}>
              <Icon name={isLaunching && profile.id === selectedProfile.id ? 'refresh' : 'play'} size={index === 0 ? 20 : 16} strokeWidth={2.4} />
              <span>{isLaunching && profile.id === selectedProfile.id ? 'Start…' : authenticated ? 'Graj' : 'Zaloguj'}</span>
            </button>
            <button class="gear-btn" on:click={() => { onSelectProfile(profile.id); onOpenProfiles(); }} aria-label="Ustawienia profilu"><Icon name="settings" size={17} /></button>
          </article>
        {/each}
      </section>

      <div class="dash-actions">
        <button class="action-primary" on:click={onOpenProfiles}><Icon name="layers" size={16} /> Zarządzaj wszystkimi profilami</button>
        <button class="action-secondary" on:click={onOpenMods}><Icon name="plus" size={16} /> Dodaj mody</button>
      </div>
    </div>

    <aside class="dash-side">
      <div class="brand-card astra"><img src={astraIcon} alt="" /><strong>ASTRA</strong><div class="shine"></div></div>
      {#each pinnedServers as server, index}
        <button class="brand-card server" style={`--accent: ${server.color}; --i: ${index + 1}`} disabled={isLaunching} on:click={() => onJoinServer(server.address)} title={`Kliknij, żeby grać na ${server.address}`}>
          <strong>{server.name.toUpperCase()}</strong><span>{server.address}</span><span class="brand-play"><Icon name="play" size={13} strokeWidth={2.6} /> KLIKNIJ, ABY GRAĆ</span><div class="shine"></div>
        </button>
      {/each}
      <div class="side-panel">
        <div class="side-panel-head"><Icon name="server" size={15} /> Serwery</div>
        {#each pinnedServers as server}
          <div class="side-row"><span class="side-dot"></span><span>{server.address}</span><button class="side-join" disabled={isLaunching} on:click={() => onJoinServer(server.address)} title={`Graj na ${server.address}`}><Icon name="play" size={12} strokeWidth={2.6} /> Graj</button></div>
        {/each}
        <div class="side-fill"></div>
        <button class="side-button" on:click={onOpenServers}>Zarządzaj serwerami</button>
      </div>
    </aside>
  </div>
</div>

<style>
  .dashboard { display: flex; flex-direction: column; }
  .page-enter { animation: page-enter 360ms ease both; }
  @keyframes page-enter { from { opacity: 0; transform: translateY(7px); } to { opacity: 1; transform: translateY(0); } }

  .device-card { display: flex; align-items: center; gap: 14px; padding: 14px 17px; border: 1px solid rgba(232, 121, 32, 0.2); border-radius: 13px; background: linear-gradient(105deg, rgba(232, 121, 32, 0.075), #191c1e 72%); }
  .device-card-icon { display: grid; place-items: center; width: 38px; height: 38px; flex: 0 0 auto; border-radius: 10px; color: var(--accent-bright); background: var(--accent-soft); }
  .device-card-copy { flex: 1; min-width: 0; }
  .device-card-copy strong { display: block; margin-bottom: 4px; color: #e5e7e8; font-size: 14px; }
  .device-card-copy span { display: block; color: #a1a6aa; font-size: 12px; }
  .device-card-copy a { display: inline-flex; align-items: center; gap: 2px; margin-top: 6px; color: #d1a575; font-size: 11px; text-decoration: none; }
  .device-card-copy a:hover { color: #f0bf8e; }
  .device-code { min-width: 148px; padding: 9px 13px; border: 1px solid rgba(232, 121, 32, 0.22); border-radius: 9px; background: rgba(12, 13, 14, 0.52); text-align: center; }
  .device-code span, .device-code small { display: block; color: #aa8c70; font-size: 9px; font-weight: 700; letter-spacing: 0.09em; }
  .device-code strong { display: block; margin: 4px 0; color: #f0c395; font-size: 18px; letter-spacing: 0.12em; }
  .device-code small { letter-spacing: 0; font-weight: 500; }

  .launch-console-card { display: flex; flex-direction: column; gap: 13px; padding: 14px; border: 1px solid rgba(157, 175, 159, 0.17); border-radius: 16px; background: linear-gradient(120deg, rgba(157, 175, 159, 0.07), rgba(28, 31, 32, 0.78) 55%); animation: console-enter 280ms ease both; }
  .launch-console-card.launch-console-error { border-color: rgba(199, 127, 135, 0.28); background: linear-gradient(120deg, rgba(199, 127, 135, 0.08), rgba(28, 31, 32, 0.82) 55%); }
  @keyframes console-enter { from { opacity: 0; transform: translateY(-5px); } to { opacity: 1; transform: translateY(0); } }
  .launch-console-header, .launch-console-title, .launch-console-actions, .launch-progress-info > div, .console-meta { display: flex; align-items: center; }
  .launch-console-header { justify-content: space-between; gap: 12px; }
  .launch-console-title { min-width: 0; gap: 9px; }
  .launch-console-title > div { display: flex; min-width: 0; flex-direction: column; gap: 4px; }
  .launch-console-title strong { overflow: hidden; color: #dcf1eb; font-size: 11px; text-overflow: ellipsis; white-space: nowrap; }
  .launch-console-error .launch-console-title strong { color: #ffd5db; }
  .launch-console-icon { display: grid; place-items: center; width: 31px; height: 31px; flex: 0 0 auto; border-radius: 9px; color: var(--success); background: rgba(157, 175, 159, 0.13); }
  .launch-console-error .launch-console-icon { color: #ff91a2; background: rgba(199, 127, 135, 0.13); }
  .launch-console-actions { gap: 9px; }
  .launch-console-actions button { display: inline-flex; align-items: center; gap: 5px; padding: 4px 0; border: 0; color: #719991; background: transparent; font-size: 8px; }
  .launch-console-actions button:hover { color: #aeb9af; }
  .launch-console-actions .console-toggle { padding: 6px 8px; border: 1px solid rgba(157, 175, 159, 0.19); border-radius: 7px; background: rgba(157, 175, 159, 0.07); }
  .launch-console-error .launch-console-actions .console-toggle { border-color: rgba(199, 127, 135, 0.2); background: rgba(199, 127, 135, 0.07); }
  .launch-progress-info { display: flex; flex-direction: column; gap: 7px; }
  .launch-progress-info > div:first-child { justify-content: space-between; gap: 12px; color: #8fa8a2; font-size: 9px; }
  .launch-progress-info > div:first-child span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .launch-progress-info strong { flex: 0 0 auto; color: #aeb9af; font-size: 10px; }
  .launch-console-error .launch-progress-info strong { color: #ffadba; }
  .launch-progress-track { position: relative; height: 6px; overflow: hidden; border-radius: 999px; background: rgba(255, 255, 255, 0.08); }
  .launch-progress-track::after { position: absolute; inset: 0; background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.18), transparent); content: ''; animation: progress-shimmer 1.6s linear infinite; }
  .launch-progress-track > span { display: block; height: 100%; border-radius: inherit; background: #9daf9f; transition: width 320ms ease; }
  .launch-console-error .launch-progress-track > span { background: linear-gradient(90deg, #c77f87, #ad997d); box-shadow: 0 0 12px rgba(199, 127, 135, 0.35); }
  @keyframes progress-shimmer { from { transform: translateX(-100%); } to { transform: translateX(100%); } }
  .console-meta { justify-content: space-between; gap: 10px; color: #5f9d8f; font-size: 7px; font-weight: 850; letter-spacing: 0.12em; }
  .console-meta span { display: inline-flex; align-items: center; gap: 6px; }
  .console-meta i { width: 5px; height: 5px; border-radius: 50%; background: var(--success); }
  .console-meta small { color: #617875; font-size: 8px; font-weight: 500; letter-spacing: 0; }
  @keyframes console-pulse { 50% { opacity: 0.35; } }
  .launch-console-output { height: 178px; overflow: auto; padding: 10px; border: 1px solid rgba(255, 255, 255, 0.07); border-radius: 10px; color: #a8c4bd; background: rgba(3, 7, 12, 0.78); font-family: Consolas, 'Cascadia Mono', monospace; font-size: 9px; line-height: 1.55; scrollbar-color: rgba(157, 175, 159, 0.35) transparent; scrollbar-width: thin; }
  .launch-console-output::-webkit-scrollbar { width: 6px; }
  .launch-console-output::-webkit-scrollbar-thumb { border-radius: 8px; background: rgba(157, 175, 159, 0.35); }
  .console-line { display: grid; grid-template-columns: 28px 55px minmax(0, 1fr); gap: 8px; min-width: max-content; }
  .console-line-error { color: #ffb1bd; }
  .console-index { color: #4b665f; user-select: none; }
  .console-level { color: #71b9a9; font-size: 8px; }
  .console-line-error .console-level { color: #ff8799; }
  .console-empty { color: #66807a; }


  .dashboard { gap: 20px; }
  .dash-header { display: flex; align-items: center; justify-content: space-between; gap: 16px; animation: slide-down 480ms cubic-bezier(.2,.9,.3,1) both; }
  .dash-title { display: flex; align-items: center; gap: 14px; min-width: 0; }
  .dash-logo { height: 34px; width: auto; object-fit: contain; image-rendering: pixelated; filter: drop-shadow(0 0 10px rgba(232, 121, 32, 0.5)); animation: logo-bob 3.4s ease-in-out infinite; }
  .dash-title h1 { margin: 0; overflow: hidden; color: #fff; font-size: clamp(20px, 2.4vw, 28px); font-weight: 800; letter-spacing: -0.02em; text-overflow: ellipsis; white-space: nowrap; }
  .dash-title h1 span { background: linear-gradient(90deg, #ffb066, var(--accent-bright), #ffd29e, var(--accent-bright)); background-size: 300% 100%; -webkit-background-clip: text; background-clip: text; color: transparent; animation: text-flow 6s linear infinite; }
  .dash-chips { display: flex; gap: 10px; }
  .chip { display: inline-flex; align-items: center; gap: 8px; height: 42px; padding: 0 18px; border: 2px solid #2b2f32; border-radius: 10px; color: #fff; background: #17191b; font-size: 13px; font-weight: 750; transition: 160ms ease; }
  button.chip:hover { border-color: #4a4f53; transform: translateY(-2px); }
  .chip-accent { color: var(--accent-bright); }
  .chip-dot { width: 8px; height: 8px; border-radius: 50%; background: #3ddc6a; box-shadow: 0 0 10px #3ddc6a; animation: blink 1.8s ease-in-out infinite; }
  .chip-dot.offline { background: #8b9094; box-shadow: none; animation: none; }

  .dash-grid { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 22px; }
  .dash-main { display: flex; min-width: 0; flex-direction: column; gap: 16px; }

  /* Pixel sunset banner */
  .hero-banner { position: relative; height: 350px; overflow: hidden; border: 2px solid #2b2f32; border-radius: 16px; animation: pop-in 560ms cubic-bezier(.2,.9,.3,1.15) both; }
  .hero-shadow { position: absolute; bottom: 2px; left: 50%; width: 90px; height: 12px; border-radius: 50%; background: rgba(40, 20, 10, 0.35); filter: blur(3px); transform: translateX(-50%); }
  .hero-player { position: absolute; z-index: 2; bottom: 17%; left: 50%; display: flex; flex-direction: column; align-items: center; transform: translateX(-50%); }
  .name-tag { position: relative; z-index: 2; margin-bottom: -4px; padding: 3px 9px; color: #fff; background: rgba(0, 0, 0, 0.42); font-family: Consolas, 'Cascadia Mono', monospace; font-size: 15px; font-weight: 700; letter-spacing: 0.04em; animation: slide-down 600ms 200ms both; }
  .hero-avatar { animation: breathe 4s ease-in-out infinite; filter: drop-shadow(0 12px 10px rgba(0, 0, 0, 0.35)); }
  .hero-badge { position: absolute; bottom: 22px; left: 18px; display: flex; align-items: center; gap: 10px; padding: 10px 14px; border: 2px solid #7a4cff; border-radius: 6px; color: #d9c8ff; background: rgba(24, 14, 52, 0.85); box-shadow: 0 0 18px rgba(122, 76, 255, 0.35); animation: pop-in 600ms 300ms both; }
  .hero-badge strong { display: block; color: #fff; font-size: 12px; }
  .hero-badge span { font-size: 10px; }
  .account-dock { position: absolute; bottom: -2px; left: 50%; z-index: 3; padding: 12px 16px; border-radius: 22px 22px 0 0; background: #0f1011; transform: translateX(-50%); }
  .account-select { display: flex; align-items: center; gap: 12px; width: 280px; height: 42px; padding: 0 12px 0 6px; overflow: hidden; border: 1px solid #34383b; border-radius: 10px; color: #fff; background: #17191b; font-size: 13px; font-weight: 700; transition: 160ms ease; }
  .account-select:hover { border-color: var(--accent); }
  .account-select > span { flex: 1; overflow: hidden; text-align: center; text-overflow: ellipsis; white-space: nowrap; }
  .hero-edit { position: absolute; right: 14px; bottom: 14px; z-index: 3; display: grid; place-items: center; width: 36px; height: 36px; border: 1px solid rgba(255, 255, 255, 0.3); border-radius: 9px; color: #fff; background: rgba(0, 0, 0, 0.45); transition: 160ms ease; }
  .hero-edit:hover { background: rgba(0, 0, 0, 0.7); transform: rotate(-8deg) scale(1.08); }

  /* Recent profiles */
  .recent-head { display: flex; align-items: center; justify-content: space-between; }
  .recent-title { display: flex; align-items: center; gap: 10px; color: #fff; font-size: 15px; font-weight: 750; }
  .clock { display: grid; place-items: center; width: 26px; height: 26px; border: 1px solid #34383b; border-radius: 50%; color: #9aa0a4; }
  .edition-tabs { display: flex; gap: 8px; }
  .tab { padding: 6px 18px; border-radius: 6px; color: #fff; background: #26292c; font-size: 12px; font-weight: 750; }
  .tab.java { background: linear-gradient(180deg, #7d8f4c, #5d6d36); box-shadow: inset 0 -3px 0 #4a5a2a; }
  .recent-list { display: flex; flex-direction: column; gap: 14px; }
  .recent-card { position: relative; display: flex; align-items: center; gap: 16px; padding: 16px 20px; overflow: hidden; border: 1px solid #2a2d30; border-radius: 14px; background: #141617; transition: transform 200ms ease, border-color 200ms ease; animation: rise 480ms cubic-bezier(.2,.9,.3,1.1) both; animation-delay: calc(120ms + var(--i) * 80ms); }
  .recent-card:hover { border-color: color-mix(in srgb, var(--accent) 60%, #2a2d30); transform: translateY(-2px); }
  .recent-card.featured { min-height: 140px; padding: 26px; }
  .recent-bg { position: absolute; inset: -6px; background-position: center; background-size: cover; image-rendering: pixelated; transform: scale(1.02); transition: transform 1.2s var(--ease-out); }
  .recent-card:hover .recent-bg { transform: scale(1.08); }
  .recent-shade { position: absolute; inset: 0; background: linear-gradient(90deg, rgba(12, 13, 14, 0.94) 0%, rgba(12, 13, 14, 0.7) 45%, rgba(12, 13, 14, 0.25) 100%); }
  .recent-icon { position: relative; width: 52px; height: 52px; flex: 0 0 auto; object-fit: contain; image-rendering: pixelated; filter: drop-shadow(0 6px 8px rgba(0, 0, 0, 0.45)); transform: rotate(-4deg); transition: transform 300ms var(--ease-spring); }
  .recent-card:hover .recent-icon { transform: rotate(4deg) scale(1.1) translateY(-3px); }
  .featured .recent-icon { width: 84px; height: 84px; }
  .recent-copy { position: relative; min-width: 0; flex: 1; }
  .recent-copy strong { display: block; overflow: hidden; color: #fff; font-size: 16px; font-weight: 750; text-overflow: ellipsis; white-space: nowrap; }
  .featured .recent-copy strong { font-size: 24px; }
  .recent-copy span { display: flex; align-items: center; gap: 6px; margin-top: 5px; color: #a0a5a9; font-size: 12px; }
  .play-btn { position: relative; display: inline-flex; align-items: center; gap: 8px; height: 40px; padding: 0 20px; border: 2px solid #5ee27f; border-radius: 8px; color: #fff; background: linear-gradient(180deg, #2fcf5a, #1c9b3f); box-shadow: 0 4px 0 #11692a; font-size: 15px; font-weight: 800; transition: transform 120ms ease, box-shadow 120ms ease, filter 160ms ease; }
  .featured .play-btn { height: 50px; padding: 0 26px; font-size: 19px; }
  .play-btn:hover:not(:disabled) { filter: brightness(1.12); transform: translateY(-2px); box-shadow: 0 6px 0 #11692a, 0 0 22px rgba(47, 207, 90, 0.45); }
  .play-btn:active:not(:disabled) { transform: translateY(3px); box-shadow: 0 1px 0 #11692a; }
  .play-btn:disabled { cursor: wait; opacity: 0.7; }
  .gear-btn { position: relative; display: grid; place-items: center; width: 40px; height: 40px; border: 1px solid #34383b; border-radius: 10px; color: #cfd2d4; background: #1b1d1f; transition: 200ms ease; }
  .gear-btn:hover { color: #fff; border-color: #55595c; }
  .gear-btn :global(svg) { transition: transform 360ms ease; }
  .gear-btn:hover :global(svg) { transform: rotate(90deg); }
  .dash-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
  .dash-actions button { display: flex; align-items: center; justify-content: center; gap: 9px; height: 42px; border-radius: 10px; color: #fff; font-size: 13px; font-weight: 750; transition: 160ms ease; }
  .action-primary { border: 2px solid #ffae5e; background: linear-gradient(90deg, #f07a1c, #ff9a3c, #f07a1c); background-size: 200% 100%; box-shadow: 0 4px 0 #a14a0b; animation: bg-slide 5s linear infinite; }
  .action-primary:hover { transform: translateY(-2px); box-shadow: 0 6px 0 #a14a0b, 0 0 20px rgba(240, 122, 28, 0.45); }
  .action-secondary { border: 2px solid #2d3134; background: #17191b; }
  .action-secondary:hover { border-color: #50555a; transform: translateY(-2px); }

  /* Right column */
  .dash-side { display: flex; flex-direction: column; gap: 14px; }
  .brand-card { position: relative; display: flex; flex-direction: column; align-items: center; justify-content: center; height: 104px; overflow: hidden; border-radius: 12px; color: #fff; animation: rise 520ms cubic-bezier(.2,.9,.3,1.1) both; animation-delay: calc(200ms + var(--i, 0) * 90ms); transition: transform 220ms ease; }
  .brand-card:hover { transform: translateY(-3px) scale(1.015); }
  button.brand-card { width: 100%; padding: 0; font: inherit; cursor: pointer; }
  button.brand-card:disabled { cursor: wait; }
  .brand-play { display: inline-flex; align-items: center; gap: 5px; max-height: 0; margin-top: 0; overflow: hidden; font-size: 10px; font-weight: 900; letter-spacing: 0.08em; opacity: 0; transition: max-height 220ms ease, opacity 220ms ease, margin 220ms ease; }
  .brand-card:hover .brand-play { max-height: 20px; margin-top: 6px; opacity: 1; }
  .brand-card strong { position: relative; font-size: 30px; font-weight: 900; letter-spacing: 0.04em; text-shadow: 0 3px 0 rgba(0, 0, 0, 0.35); }
  .brand-card span { position: relative; margin-top: 2px; font-size: 11px; font-weight: 700; opacity: 0.85; }
  .brand-card.astra { flex-direction: row; gap: 10px; border: 2px solid #ffb56b; background: linear-gradient(90deg, #d85f08, #f38b2f, #ffa24a); }
  .brand-card.astra img { position: relative; width: 58px; height: 58px; object-fit: contain; image-rendering: pixelated; filter: drop-shadow(0 4px 0 rgba(0, 0, 0, 0.3)); transition: transform 300ms var(--ease-spring); }
  .brand-card.astra:hover img { transform: rotate(-8deg) scale(1.08); }
  .brand-card.server { border: 2px solid color-mix(in srgb, var(--accent) 70%, #fff); background: linear-gradient(135deg, color-mix(in srgb, var(--accent) 60%, #000), var(--accent)); }
  .brand-card::before { position: absolute; inset: 0; background: repeating-conic-gradient(rgba(255, 255, 255, 0.07) 0 25%, transparent 0 50%) 0 0 / 28px 28px; content: ''; }
  .shine { position: absolute; top: 0; left: -60%; width: 40%; height: 100%; background: linear-gradient(100deg, transparent, rgba(255, 255, 255, 0.35), transparent); transform: skewX(-18deg); animation: shine 4.5s ease-in-out infinite; }
  .side-panel { display: flex; flex: 1; flex-direction: column; gap: 10px; min-height: 220px; padding: 14px; border: 1px solid #25282b; border-radius: 12px; background: #121415; animation: rise 520ms 420ms both; }
  .side-panel-head { display: flex; align-items: center; gap: 8px; color: #fff; font-size: 13px; font-weight: 750; }
  .side-row { display: flex; align-items: center; gap: 9px; padding: 9px 11px; border: 1px solid #2a2d30; border-radius: 9px; color: #d7dadc; background: #17191b; font-size: 12px; text-align: left; transition: 160ms ease; }
  .side-row span:nth-child(2) { flex: 1; }
  .side-row:hover { border-color: var(--accent); }
  .side-join { display: inline-flex; align-items: center; gap: 4px; height: 26px; padding: 0 10px; border: 2px solid var(--green-light); border-radius: 6px; color: #fff; background: linear-gradient(180deg, #2fcf5a, #1c9b3f); box-shadow: 0 2px 0 var(--green-dark); font-size: 11px; font-weight: 800; transition: transform 120ms ease, filter 120ms ease; }
  .side-join:hover:not(:disabled) { filter: brightness(1.12); transform: translateY(-1px); }
  .side-join:active:not(:disabled) { transform: translateY(2px); box-shadow: none; }
  .side-join:disabled { cursor: wait; opacity: 0.6; }
  .side-dot { width: 7px; height: 7px; border-radius: 50%; background: #3ddc6a; box-shadow: 0 0 8px #3ddc6a; animation: blink 2s infinite; }
  .side-fill { flex: 1; }
  .side-button { height: 38px; border: 2px solid #2d3134; border-radius: 9px; color: #fff; background: #17191b; font-size: 13px; font-weight: 750; transition: 160ms ease; }
  .side-button:hover { border-color: #50555a; }

  @keyframes slide-down { from { opacity: 0; transform: translateY(-10px); } }
  @keyframes rise { from { opacity: 0; transform: translateY(16px); } }
  @keyframes pop-in { from { opacity: 0; transform: scale(0.96); } }
  @keyframes logo-bob { 50% { transform: translateY(-3px) rotate(-4deg); } }
  @keyframes text-flow { to { background-position: 300% 0; } }
  @keyframes blink { 50% { opacity: 0.45; } }
  @keyframes sky-shift { to { filter: hue-rotate(-12deg) saturate(1.15); } }
  @keyframes sun-glow { 50% { transform: scale(1.08); opacity: 0.9; } }
  @keyframes drift { from { left: -120px; } to { left: 110%; } }
  @keyframes parallax { to { background-position: -400px 0; } }
  @keyframes sway { 50% { transform: skewX(2deg); } }
  @keyframes float-up { 0% { opacity: 0; transform: translateY(0); } 20% { opacity: 1; } 100% { opacity: 0; transform: translate(20px, -200px); } }
  @keyframes breathe { 50% { transform: translateY(-4px); } }
  @keyframes bg-pan { to { background-position: 0 0, 51px 0; } }
  @keyframes bg-slide { to { background-position: 200% 0; } }
  @keyframes shine { 0%, 60% { left: -60%; } 100% { left: 130%; } }

  @media (max-width: 1100px) {
    .dash-grid { grid-template-columns: 1fr; }
    .dash-side { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); }
    .side-panel { min-height: 0; }
  }
  @media (max-width: 650px) {
    .device-card { align-items: flex-start; flex-wrap: wrap; }
    .dash-header { flex-direction: column; align-items: flex-start; }
    .hero-banner { height: 280px; }
    .hero-badge { display: none; }
    .account-select { width: 220px; }
    .recent-card { flex-wrap: wrap; }
    .dash-actions { grid-template-columns: 1fr; }
    .launch-console-header { align-items: flex-start; flex-direction: column; }
  }
  @media (prefers-reduced-motion: reduce) { .dashboard :global(*), .dashboard { animation: none !important; } }
</style>
