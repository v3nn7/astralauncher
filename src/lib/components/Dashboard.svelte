<script lang="ts">
  import { tick } from 'svelte';
  import Avatar from './Avatar.svelte';
  import Icon from './Icon.svelte';
  import type { DeviceCodeInfo, LaunchLog, LaunchProgress, Profile } from '../types';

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

  let consoleOutput: HTMLDivElement;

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
  {#if !authenticated}
    <section class="auth-banner">
      <div class="auth-banner-icon"><Icon name="shield" size={19} /></div>
      <div class="auth-banner-copy">
        <strong>Połącz konto Microsoft</strong>
        <span>Zaloguj się, aby uruchamiać Minecraft Java Edition i synchronizować swój awatar.</span>
      </div>
      <button class="auth-banner-button" on:click={onLogin} disabled={authBusy}>
        <Icon name="link" size={15} />
        {authBusy ? 'Łączenie…' : 'Zaloguj się'}
      </button>
    </section>
  {/if}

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

  <section class="hero-card">
    <div class="hero-glow hero-glow-one"></div>
    <div class="hero-glow hero-glow-two"></div>
    <div class="hero-copy">
      <div class="eyebrow"><span class="eyebrow-dot"></span> GOTOWY DO GRY</div>
      <h1>Witaj ponownie,<br /><span>{username}.</span></h1>
      <p class="hero-description">Twoja przygoda zaczyna się tutaj.<br />Wybierz profil i wejdź do świata.</p>

      <div class="selected-instance">
        <div class="instance-icon" style={`--accent: ${selectedProfile.color}`}><Icon name="gamepad" size={19} /></div>
        <div class="instance-copy">
          <span>AKTYWNA INSTANCJA</span>
          <strong>{selectedProfile.name}</strong>
        </div>
        <button class="instance-change" on:click={onOpenProfiles} aria-label="Zmień instancję">
          <Icon name="chevron-down" size={16} />
        </button>
      </div>

      <button class="launch-button" on:click={onPlay} disabled={isLaunching}>
        <span class="launch-icon"><Icon name={isLaunching ? 'refresh' : 'play'} size={18} /></span>
        <span>{isLaunching ? 'PRZYGOTOWYWANIE…' : 'GRAJ TERAZ'}</span>
        <span class="launch-arrow"><Icon name="chevron-right" size={17} /></span>
      </button>
      <span class="launch-hint">
        {#if authenticated}Microsoft: {username} <span>•</span> {selectedProfile.loader} {selectedProfile.version}{:else}Tryb podglądu — wymagane logowanie Microsoft{/if}
      </span>
    </div>

    <div class="hero-visual">
      <div class="orbit orbit-one"></div>
      <div class="orbit orbit-two"></div>
      <div class="orbit-dot dot-one"></div>
      <div class="orbit-dot dot-two"></div>
      <Avatar username={username} skinUrl={skinUrl} size="large" />
      <div class="avatar-tag"><span class="tag-dot"></span><span>{authenticated ? 'ONLINE' : 'GUEST'}</span></div>
    </div>

    <div class="hero-bottom-line">
      <div class="mini-stat"><span class="mini-stat-icon"><Icon name="layers" size={15} /></span><span><strong>{profiles.length}</strong> profile</span></div>
      <div class="mini-stat"><span class="mini-stat-icon mint"><Icon name="package" size={15} /></span><span><strong>{activeMods}</strong> aktywne mody</span></div>
      <div class="mini-stat"><span class="mini-stat-icon orange"><Icon name="shield" size={15} /></span><span><strong>0</strong> ostrzeżeń</span></div>
    </div>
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

  <div class="section-heading">
    <div>
      <span class="section-kicker">SZYBKI DOSTĘP</span>
      <h2>Twoje światy</h2>
    </div>
    <button class="text-button" on:click={onOpenProfiles}>Zarządzaj profilami <Icon name="chevron-right" size={14} /></button>
  </div>

  <section class="world-grid">
    {#each profiles as profile}
      <button class:current={profile.id === selectedProfile.id} class="world-card" on:click={() => onSelectProfile(profile.id)}>
        <span class="world-color" style={`--accent: ${profile.color}`}></span>
        <span class="world-card-top"><Icon name="layers" size={17} /><span>{profile.loader}</span><Icon name="chevron-right" size={14} /></span>
        <strong>{profile.name}</strong>
        <span class="world-meta"><span>{profile.version}</span><span>•</span><span>{profile.mods.filter((mod) => mod.enabled).length} modów</span></span>
        {#if profile.id === selectedProfile.id}<span class="current-label"><Icon name="check" size={12} /> WYBRANE</span>{/if}
      </button>
    {/each}
    <button class="world-card add-world" on:click={onOpenProfiles}>
      <span class="add-world-icon"><Icon name="plus" size={20} /></span>
      <strong>Utwórz nowy profil</strong>
      <span>Własna wersja i mody</span>
    </button>
  </section>

  <div class="bottom-actions">
    <button on:click={onOpenMods}><Icon name="package" size={16} /> Otwórz menedżer modów <Icon name="chevron-right" size={14} /></button>
    <span class="sync-status"><span class="sync-dot"></span> Wszystko zsynchronizowane</span>
  </div>
</div>

<style>
  .dashboard { display: flex; flex-direction: column; gap: 18px; }
  .page-enter { animation: page-enter 360ms ease both; }
  @keyframes page-enter { from { opacity: 0; transform: translateY(7px); } to { opacity: 1; transform: translateY(0); } }

  .auth-banner, .device-card { display: flex; align-items: center; gap: 14px; padding: 14px 17px; border: 1px solid rgba(155, 140, 255, 0.2); border-radius: 16px; background: linear-gradient(105deg, rgba(155, 140, 255, 0.12), rgba(155, 140, 255, 0.035)); }
  .auth-banner-icon, .device-card-icon { display: grid; place-items: center; width: 38px; height: 38px; flex: 0 0 auto; border-radius: 12px; color: #c9c1ff; background: rgba(155, 140, 255, 0.14); }
  .auth-banner-copy, .device-card-copy { flex: 1; min-width: 0; }
  .auth-banner-copy strong, .device-card-copy strong { display: block; margin-bottom: 3px; color: #eeeaff; font-size: 12px; }
  .auth-banner-copy span, .device-card-copy span { display: block; color: #9295af; font-size: 11px; }
  .auth-banner-button { display: inline-flex; align-items: center; gap: 8px; flex: 0 0 auto; height: 35px; padding: 0 14px; border: 1px solid rgba(183, 170, 255, 0.32); border-radius: 9px; color: #e9e5ff; background: rgba(155, 140, 255, 0.17); font-size: 11px; font-weight: 700; transition: 180ms ease; }
  .auth-banner-button:hover { border-color: rgba(183, 170, 255, 0.6); background: rgba(155, 140, 255, 0.27); }
  .auth-banner-button:disabled { cursor: wait; opacity: 0.6; }
  .device-card { border-color: rgba(84, 224, 187, 0.2); background: linear-gradient(105deg, rgba(84, 224, 187, 0.1), rgba(84, 224, 187, 0.025)); }
  .device-card-icon { color: var(--mint); background: rgba(84, 224, 187, 0.12); }
  .device-card-copy a { display: inline-flex; align-items: center; gap: 2px; margin-top: 6px; color: #9cebd7; font-size: 10px; text-decoration: none; }
  .device-card-copy a:hover { color: #d8fff5; }
  .device-code { min-width: 138px; padding: 8px 12px; border: 1px solid rgba(84, 224, 187, 0.22); border-radius: 10px; background: rgba(4, 12, 14, 0.25); text-align: center; }
  .device-code span, .device-code small { display: block; color: #75968f; font-size: 8px; font-weight: 800; letter-spacing: 0.1em; }
  .device-code strong { display: block; margin: 3px 0; color: #b6f5e6; font-size: 17px; letter-spacing: 0.12em; }
  .device-code small { letter-spacing: 0; font-weight: 500; }

  .hero-card { position: relative; display: grid; grid-template-columns: minmax(360px, 1fr) 310px; min-height: 365px; overflow: hidden; border: 1px solid rgba(255, 255, 255, 0.09); border-radius: 22px; background: linear-gradient(112deg, #17172a 0%, #15162a 53%, #12152a 100%); box-shadow: 0 24px 70px rgba(0, 0, 0, 0.19); }
  .hero-copy { position: relative; z-index: 2; padding: 45px 0 60px 44px; }
  .hero-glow { position: absolute; border-radius: 50%; pointer-events: none; }
  .hero-glow-one { top: -180px; left: -120px; width: 500px; height: 400px; background: radial-gradient(ellipse, rgba(155, 140, 255, 0.14), transparent 70%); }
  .hero-glow-two { right: -40px; bottom: -230px; width: 450px; height: 450px; background: radial-gradient(ellipse, rgba(84, 224, 187, 0.08), transparent 70%); }
  .eyebrow { display: flex; align-items: center; gap: 8px; color: #7e82a3; font-size: 9px; font-weight: 800; letter-spacing: 0.17em; }
  .eyebrow-dot { width: 6px; height: 6px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 12px var(--mint); }
  h1 { margin: 15px 0 12px; color: #f8f7ff; font-size: clamp(31px, 4vw, 44px); font-weight: 700; letter-spacing: -0.055em; line-height: 1.03; }
  h1 span { color: var(--purple-bright); }
  .hero-description { margin: 0 0 25px; color: #8f92ab; font-size: 12px; line-height: 1.55; }
  .selected-instance { display: flex; align-items: center; gap: 10px; width: min(320px, 100%); margin-bottom: 19px; padding: 9px 11px; border: 1px solid rgba(255, 255, 255, 0.085); border-radius: 12px; background: rgba(255, 255, 255, 0.035); }
  .instance-icon { display: grid; place-items: center; width: 34px; height: 34px; border-radius: 10px; color: var(--accent); background: color-mix(in srgb, var(--accent) 14%, transparent); }
  .instance-copy { min-width: 0; flex: 1; }
  .instance-copy span { display: block; margin-bottom: 3px; color: #6d718b; font-size: 8px; font-weight: 800; letter-spacing: 0.13em; }
  .instance-copy strong { display: block; overflow: hidden; color: #ddddeb; font-size: 11px; text-overflow: ellipsis; white-space: nowrap; }
  .instance-change { display: grid; place-items: center; width: 28px; height: 28px; border: 0; border-radius: 7px; color: #8589a1; background: transparent; }
  .instance-change:hover { color: #fff; background: rgba(255, 255, 255, 0.08); }
  .launch-button { display: flex; align-items: center; gap: 11px; min-width: 176px; height: 49px; padding: 0 11px 0 9px; border: 0; border-radius: 13px; color: #fff; background: linear-gradient(105deg, #9b8cff, #7061d5); box-shadow: 0 9px 23px rgba(111, 95, 214, 0.29); font-size: 11px; font-weight: 850; letter-spacing: 0.08em; transition: transform 180ms ease, box-shadow 180ms ease, filter 180ms ease; }
  .launch-button:hover:not(:disabled) { filter: brightness(1.08); box-shadow: 0 13px 30px rgba(111, 95, 214, 0.43); transform: translateY(-2px); }
  .launch-button:disabled { cursor: wait; opacity: 0.7; }
  .launch-button:disabled .launch-icon { animation: spin 900ms linear infinite; }
  @keyframes spin { to { transform: rotate(360deg); } }
  .launch-icon { display: grid; place-items: center; width: 31px; height: 31px; border-radius: 10px; color: #a398ff; background: rgba(255, 255, 255, 0.94); }
  .launch-arrow { display: grid; place-items: center; margin-left: auto; color: #d4cffd; }
  .launch-hint { display: block; margin-top: 9px; color: #666b88; font-size: 9px; }
  .launch-hint span { margin: 0 4px; color: #4e536e; }

  .hero-visual { position: relative; display: grid; place-items: end center; min-height: 100%; padding-bottom: 33px; }
  .hero-visual::before { content: ''; position: absolute; top: 37px; width: 220px; height: 220px; border-radius: 50%; background: radial-gradient(circle, rgba(155, 140, 255, 0.12), rgba(155, 140, 255, 0) 68%); }
  .hero-visual :global(.avatar) { margin-left: 30px; }
  .orbit { position: absolute; top: 67px; left: 50%; border: 1px solid rgba(155, 140, 255, 0.2); border-radius: 50%; transform: translateX(-34%) rotate(-26deg); }
  .orbit-one { width: 260px; height: 120px; }
  .orbit-two { width: 250px; height: 183px; border-color: rgba(84, 224, 187, 0.12); transform: translateX(-34%) rotate(50deg); }
  .orbit-dot { position: absolute; z-index: 2; width: 7px; height: 7px; border-radius: 50%; }
  .dot-one { top: 70px; right: 26px; background: var(--purple-bright); box-shadow: 0 0 13px var(--purple-bright); }
  .dot-two { top: 175px; left: 36px; width: 5px; height: 5px; background: var(--mint); box-shadow: 0 0 12px var(--mint); }
  .avatar-tag { position: absolute; right: 25px; bottom: 46px; display: flex; align-items: center; gap: 6px; padding: 6px 9px; border: 1px solid rgba(84, 224, 187, 0.16); border-radius: 8px; color: #8ce4ce; background: rgba(84, 224, 187, 0.07); font-size: 8px; font-weight: 800; letter-spacing: 0.1em; }
  .tag-dot { width: 5px; height: 5px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 7px var(--mint); }
  .hero-bottom-line { position: absolute; right: 32px; bottom: 20px; left: 44px; display: flex; gap: 28px; padding-top: 14px; border-top: 1px solid rgba(255, 255, 255, 0.07); }
  .mini-stat { display: flex; align-items: center; gap: 7px; color: #777b94; font-size: 9px; }
  .mini-stat strong { margin-right: 2px; color: #c5c6d4; font-size: 11px; }
  .mini-stat-icon { display: grid; place-items: center; width: 23px; height: 23px; border-radius: 7px; color: var(--purple-bright); background: rgba(155, 140, 255, 0.12); }
  .mini-stat-icon.mint { color: var(--mint); background: rgba(84, 224, 187, 0.1); }
  .mini-stat-icon.orange { color: #ffb078; background: rgba(255, 176, 120, 0.1); }

  .launch-console-card { display: flex; flex-direction: column; gap: 13px; padding: 14px; border: 1px solid rgba(84, 224, 187, 0.17); border-radius: 16px; background: linear-gradient(120deg, rgba(84, 224, 187, 0.07), rgba(18, 20, 34, 0.78) 55%); animation: console-enter 280ms ease both; }
  .launch-console-card.launch-console-error { border-color: rgba(255, 113, 134, 0.28); background: linear-gradient(120deg, rgba(255, 113, 134, 0.08), rgba(18, 20, 34, 0.82) 55%); }
  @keyframes console-enter { from { opacity: 0; transform: translateY(-5px); } to { opacity: 1; transform: translateY(0); } }
  .launch-console-header, .launch-console-title, .launch-console-actions, .launch-progress-info > div, .console-meta { display: flex; align-items: center; }
  .launch-console-header { justify-content: space-between; gap: 12px; }
  .launch-console-title { min-width: 0; gap: 9px; }
  .launch-console-title > div { display: flex; min-width: 0; flex-direction: column; gap: 4px; }
  .launch-console-title strong { overflow: hidden; color: #dcf1eb; font-size: 11px; text-overflow: ellipsis; white-space: nowrap; }
  .launch-console-error .launch-console-title strong { color: #ffd5db; }
  .launch-console-icon { display: grid; place-items: center; width: 31px; height: 31px; flex: 0 0 auto; border-radius: 9px; color: var(--mint); background: rgba(84, 224, 187, 0.13); }
  .launch-console-error .launch-console-icon { color: #ff91a2; background: rgba(255, 113, 134, 0.13); }
  .launch-console-actions { gap: 9px; }
  .launch-console-actions button { display: inline-flex; align-items: center; gap: 5px; padding: 4px 0; border: 0; color: #719991; background: transparent; font-size: 8px; }
  .launch-console-actions button:hover { color: #c0f8e9; }
  .launch-console-actions .console-toggle { padding: 6px 8px; border: 1px solid rgba(84, 224, 187, 0.19); border-radius: 7px; background: rgba(84, 224, 187, 0.07); }
  .launch-console-error .launch-console-actions .console-toggle { border-color: rgba(255, 113, 134, 0.2); background: rgba(255, 113, 134, 0.07); }
  .launch-progress-info { display: flex; flex-direction: column; gap: 7px; }
  .launch-progress-info > div:first-child { justify-content: space-between; gap: 12px; color: #8fa8a2; font-size: 9px; }
  .launch-progress-info > div:first-child span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .launch-progress-info strong { flex: 0 0 auto; color: #baf2e3; font-size: 10px; }
  .launch-console-error .launch-progress-info strong { color: #ffadba; }
  .launch-progress-track { position: relative; height: 6px; overflow: hidden; border-radius: 999px; background: rgba(255, 255, 255, 0.08); }
  .launch-progress-track::after { position: absolute; inset: 0; background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.18), transparent); content: ''; animation: progress-shimmer 1.6s linear infinite; }
  .launch-progress-track > span { display: block; height: 100%; border-radius: inherit; background: linear-gradient(90deg, #54e0bb, #9b8cff); box-shadow: 0 0 12px rgba(84, 224, 187, 0.4); transition: width 320ms ease; }
  .launch-console-error .launch-progress-track > span { background: linear-gradient(90deg, #ff7186, #ffad68); box-shadow: 0 0 12px rgba(255, 113, 134, 0.35); }
  @keyframes progress-shimmer { from { transform: translateX(-100%); } to { transform: translateX(100%); } }
  .console-meta { justify-content: space-between; gap: 10px; color: #5f9d8f; font-size: 7px; font-weight: 850; letter-spacing: 0.12em; }
  .console-meta span { display: inline-flex; align-items: center; gap: 6px; }
  .console-meta i { width: 5px; height: 5px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 8px var(--mint); animation: console-pulse 1.3s ease-in-out infinite; }
  .console-meta small { color: #617875; font-size: 8px; font-weight: 500; letter-spacing: 0; }
  @keyframes console-pulse { 50% { opacity: 0.35; } }
  .launch-console-output { height: 178px; overflow: auto; padding: 10px; border: 1px solid rgba(255, 255, 255, 0.07); border-radius: 10px; color: #a8c4bd; background: rgba(3, 7, 12, 0.78); font-family: Consolas, 'Cascadia Mono', monospace; font-size: 9px; line-height: 1.55; scrollbar-color: rgba(84, 224, 187, 0.35) transparent; scrollbar-width: thin; }
  .launch-console-output::-webkit-scrollbar { width: 6px; }
  .launch-console-output::-webkit-scrollbar-thumb { border-radius: 8px; background: rgba(84, 224, 187, 0.35); }
  .console-line { display: grid; grid-template-columns: 28px 55px minmax(0, 1fr); gap: 8px; min-width: max-content; }
  .console-line-error { color: #ffb1bd; }
  .console-index { color: #4b665f; user-select: none; }
  .console-level { color: #71b9a9; font-size: 8px; }
  .console-line-error .console-level { color: #ff8799; }
  .console-empty { color: #66807a; }

  .section-heading { display: flex; align-items: flex-end; justify-content: space-between; padding: 5px 3px 0; }
  .section-kicker { color: #686d87; font-size: 8px; font-weight: 800; letter-spacing: 0.17em; }
  h2 { margin: 5px 0 0; color: #e8e8f1; font-size: 18px; letter-spacing: -0.03em; }
  .text-button { display: inline-flex; align-items: center; gap: 5px; padding: 5px 0; border: 0; color: #9891dc; background: transparent; font-size: 10px; }
  .text-button:hover { color: #c5beff; }
  .world-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; }
  .world-card { position: relative; min-height: 116px; overflow: hidden; padding: 17px 17px 14px; border: 1px solid var(--line); border-radius: 15px; color: #e8e8f1; background: rgba(18, 20, 34, 0.66); text-align: left; transition: 180ms ease; }
  .world-card:hover { border-color: rgba(155, 140, 255, 0.34); background: rgba(27, 28, 47, 0.85); transform: translateY(-2px); }
  .world-card.current { border-color: rgba(155, 140, 255, 0.36); box-shadow: inset 0 0 0 1px rgba(155, 140, 255, 0.06); }
  .world-color { position: absolute; top: 0; left: 0; width: 100%; height: 2px; background: var(--accent); box-shadow: 0 0 15px var(--accent); }
  .world-card-top { display: flex; align-items: center; gap: 6px; margin-bottom: 13px; color: #8589a4; font-size: 9px; }
  .world-card-top :global(svg:last-child) { margin-left: auto; color: #5f637c; }
  .world-card > strong { display: block; overflow: hidden; font-size: 12px; font-weight: 650; text-overflow: ellipsis; white-space: nowrap; }
  .world-meta { display: flex; gap: 6px; margin-top: 8px; color: #747890; font-size: 9px; }
  .current-label { position: absolute; right: 13px; bottom: 13px; display: inline-flex; align-items: center; gap: 3px; color: #a9a0ff; font-size: 7px; font-weight: 800; letter-spacing: 0.1em; }
  .add-world { display: flex; flex-direction: column; align-items: flex-start; justify-content: center; min-height: 116px; border-style: dashed; color: #9a9db4; background: rgba(255, 255, 255, 0.012); }
  .add-world:hover { color: #d5d2ff; }
  .add-world-icon { display: grid; place-items: center; width: 28px; height: 28px; margin-bottom: 9px; border-radius: 8px; color: #a59dff; background: rgba(155, 140, 255, 0.12); }
  .add-world strong { color: inherit; }
  .add-world > span:last-child { margin-top: 5px; color: #666b84; font-size: 9px; }
  .bottom-actions { display: flex; align-items: center; justify-content: space-between; padding: 3px 3px 0; }
  .bottom-actions > button { display: inline-flex; align-items: center; gap: 7px; padding: 0; border: 0; color: #777b96; background: transparent; font-size: 10px; }
  .bottom-actions > button:hover { color: #b9b4f9; }
  .bottom-actions > button :global(svg:last-child) { margin-left: 1px; }
  .sync-status { display: inline-flex; align-items: center; gap: 6px; color: #5f6f78; font-size: 9px; }
  .sync-dot { width: 5px; height: 5px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 8px var(--mint); }

  @media (max-width: 900px) {
    .hero-card { grid-template-columns: minmax(320px, 1fr) 230px; }
    .hero-copy { padding-left: 28px; }
    .hero-bottom-line { left: 28px; gap: 14px; }
    .hero-visual :global(.avatar) { transform: scale(0.84); transform-origin: bottom center; }
    .world-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  }

  @media (max-width: 650px) {
    .auth-banner, .device-card { align-items: flex-start; flex-wrap: wrap; }
    .auth-banner-button { margin-left: 52px; }
    .device-code { margin-left: 52px; }
    .hero-card { display: block; min-height: 555px; }
    .hero-copy { padding: 32px 25px 0; }
    .hero-visual { position: absolute; right: 13px; bottom: 33px; width: 250px; height: 245px; min-height: 0; }
    .hero-bottom-line { right: 25px; bottom: 18px; left: 25px; gap: 11px; }
    .mini-stat { font-size: 8px; }
    .mini-stat-icon { display: none; }
    .world-grid { grid-template-columns: 1fr; }
    .bottom-actions { align-items: flex-start; flex-direction: column; gap: 10px; }
    .launch-console-header { align-items: flex-start; flex-direction: column; }
    .launch-console-actions { width: 100%; justify-content: flex-end; }
  }
</style>
