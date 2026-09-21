<script lang="ts">
  import Icon from './Icon.svelte';
  import SelectMenu from './SelectMenu.svelte';
  import type { Preferences } from '../types';

  export let preferences: Preferences;
  export let username: string;
  export let authenticated: boolean;
  export let onUpdatePreferences: (patch: Partial<Preferences>) => void = () => undefined;
  export let onLogin: () => void = () => undefined;
  export let onLogout: () => void = () => undefined;

  const memoryOptions = [4096, 6144, 8192, 12288, 16384];
  const memoryLabels = memoryOptions.map((memory) => `${memory / 1024} GB`);
</script>

<div class="settings-view page-enter">
  <div class="view-heading"><div><span class="section-kicker">PREFERENCJE</span><h1>Ustawienia</h1><p>Dopasuj Astrę do swojego komputera i sposobu grania.</p></div></div>

  <div class="settings-layout">
    <div class="settings-main">
      <section class="settings-card account-card">
        <div class="card-heading"><span class="heading-icon purple"><Icon name="user" size={17} /></span><div><h2>Konto Microsoft</h2><p>To konto będzie używane do uruchamiania Minecraft Java Edition.</p></div></div>
        <div class="account-row"><div class="account-avatar"><span></span></div><div class="account-row-copy"><strong>{authenticated ? username : 'Brak zalogowanego konta'}</strong><span>{authenticated ? 'Sesja Microsoft aktywna' : 'Zaloguj się, aby grać online'}</span></div>{#if authenticated}<button class="secondary-button" on:click={onLogout}>Wyloguj</button>{:else}<button class="primary-button small" on:click={onLogin}>Zaloguj Microsoft</button>{/if}</div>
      </section>

      <section class="settings-card">
        <div class="card-heading"><span class="heading-icon mint"><Icon name="cpu" size={17} /></span><div><h2>Wydajność Minecrafta</h2><p>Ustawienia JVM używane przez wybrany profil.</p></div></div>
        <div class="setting-row"><span><strong>Pamięć RAM</strong><small>Ilość pamięci przekazana grze</small></span><SelectMenu value={`${preferences.memory / 1024} GB`} options={memoryLabels} ariaLabel="Pamięć RAM" onChange={(next) => onUpdatePreferences({ memory: Number.parseFloat(next) * 1024 })} /></div>
        <div class="setting-row"><span><strong>Ścieżka Java</strong><small>{preferences.javaPath}</small></span><button class="outline-button"><Icon name="folder" size={14} /> Wybierz</button></div>
      </section>

      <section class="settings-card">
        <div class="card-heading"><span class="heading-icon orange"><Icon name="settings" size={17} /></span><div><h2>Zachowanie launchera</h2><p>Automatyzacje i wygląd aplikacji.</p></div></div>
        <label class="setting-row toggle-row"><span><strong>Automatyczne aktualizacje</strong><small>Sprawdzaj nowe wersje Astry przy starcie</small></span><button class:checked={preferences.autoUpdate} class="toggle" on:click={() => onUpdatePreferences({ autoUpdate: !preferences.autoUpdate })} aria-label="Automatyczne aktualizacje"><span></span></button></label>
        <label class="setting-row toggle-row"><span><strong>Zamykaj do traya</strong><small>Minimalizuj zamiast zamykać okno</small></span><button class:checked={preferences.closeToTray} class="toggle" on:click={() => onUpdatePreferences({ closeToTray: !preferences.closeToTray })} aria-label="Zamykaj do traya"><span></span></button></label>
        <label class="setting-row toggle-row"><span><strong>Płynne animacje</strong><small>Efekty przejścia interfejsu</small></span><button class:checked={preferences.animations} class="toggle" on:click={() => onUpdatePreferences({ animations: !preferences.animations })} aria-label="Płynne animacje"><span></span></button></label>
      </section>
    </div>

    <aside class="settings-side">
      <div class="about-card"><div class="about-logo"><span></span><span></span><span></span></div><strong>Astra Launcher</strong><span>Wersja 0.1.0 • Beta</span><p>Nowoczesny launcher Minecraft Java z profilami, modami i bezpiecznym logowaniem Microsoft.</p><button class="outline-button full"><Icon name="link" size={14} /> Dokumentacja projektu</button></div>
      <div class="privacy-card"><Icon name="shield" size={17} /><div><strong>Twoje dane są lokalne</strong><p>Tokeny logowania są przechowywane w katalogu danych Astry i nie trafiają do naszego serwera.</p></div></div>
    </aside>
  </div>
</div>

<style>
  .settings-view { display: flex; flex-direction: column; gap: 23px; }
  .page-enter { animation: page-enter 360ms ease both; }
  @keyframes page-enter { from { opacity: 0; transform: translateY(7px); } to { opacity: 1; transform: translateY(0); } }
  .view-heading h1 { margin: 7px 0; color: #f3f2fb; font-size: 29px; letter-spacing: -0.055em; }
  .section-kicker { color: #686d87; font-size: 8px; font-weight: 800; letter-spacing: 0.17em; }
  .view-heading p { margin: 0; color: #81859f; font-size: 11px; }
  .settings-layout { display: grid; grid-template-columns: minmax(0, 1fr) 258px; align-items: start; gap: 16px; }
  .settings-main { display: flex; flex-direction: column; gap: 13px; }
  .settings-card { padding: 18px; border: 1px solid var(--line); border-radius: 15px; background: rgba(18, 20, 34, 0.68); }
  .card-heading { display: flex; align-items: flex-start; gap: 11px; padding-bottom: 16px; border-bottom: 1px solid var(--line); }
  .heading-icon { display: grid; place-items: center; width: 34px; height: 34px; flex: 0 0 auto; border-radius: 10px; }
  .heading-icon.purple { color: var(--purple-bright); background: rgba(155, 140, 255, 0.13); }
  .heading-icon.mint { color: var(--mint); background: rgba(84, 224, 187, 0.11); }
  .heading-icon.orange { color: #ffb078; background: rgba(255, 176, 120, 0.11); }
  .card-heading h2 { margin: 1px 0 4px; color: #e5e4ef; font-size: 13px; }
  .card-heading p { margin: 0; color: #747991; font-size: 10px; }
  .account-row { display: flex; align-items: center; gap: 10px; padding-top: 16px; }
  .account-avatar { display: grid; place-items: center; width: 38px; height: 38px; border: 1px solid rgba(155, 140, 255, 0.3); border-radius: 11px; background: linear-gradient(145deg, #6357cc, #302b68); }
  .account-avatar span { width: 13px; height: 13px; border: 2px solid #c7c1ff; border-radius: 3px; box-shadow: 0 8px 0 -3px #c7c1ff; }
  .account-row-copy { flex: 1; min-width: 0; }
  .account-row-copy strong, .account-row-copy span { display: block; }
  .account-row-copy strong { color: #d9d9e7; font-size: 11px; }
  .account-row-copy span { margin-top: 4px; color: #747991; font-size: 9px; }
  .primary-button, .secondary-button, .outline-button { display: inline-flex; align-items: center; justify-content: center; gap: 7px; height: 35px; padding: 0 12px; border-radius: 9px; font-size: 10px; font-weight: 700; transition: 180ms ease; }
  .primary-button { border: 1px solid rgba(183, 170, 255, 0.35); color: #fff; background: linear-gradient(105deg, #9b8cff, #7061d5); }
  .primary-button:hover { filter: brightness(1.08); transform: translateY(-1px); }
  .primary-button.small { height: 32px; font-size: 9px; }
  .secondary-button, .outline-button { border: 1px solid var(--line); color: #a9adc3; background: rgba(255, 255, 255, 0.04); }
  .secondary-button:hover, .outline-button:hover { color: #fff; background: rgba(255, 255, 255, 0.08); }
  .setting-row { display: flex; align-items: center; justify-content: space-between; gap: 15px; min-height: 58px; border-bottom: 1px solid rgba(255, 255, 255, 0.055); }
  .setting-row:last-child { border-bottom: 0; }
  .setting-row > span:first-child { min-width: 0; }
  .setting-row strong, .setting-row small { display: block; }
  .setting-row strong { color: #d4d4e1; font-size: 11px; font-weight: 600; }
  .setting-row small { margin-top: 4px; color: #737790; font-size: 9px; }
  .setting-row :global(.select-menu) { width: 96px; flex: 0 0 auto; }
  .setting-row :global(.select-trigger) { height: 30px; margin-top: 0; color: #bcb9e9; background: rgba(155, 140, 255, 0.09); font-size: 10px; }
  .setting-row :global(.select-options) { top: 36px; }
  .toggle { position: relative; width: 34px; height: 19px; flex: 0 0 auto; padding: 0; border: 0; border-radius: 10px; background: #303349; transition: 180ms ease; }
  .toggle span { position: absolute; top: 3px; left: 3px; width: 13px; height: 13px; border-radius: 50%; background: #888ca3; transition: 180ms ease; }
  .toggle.checked { background: rgba(84, 224, 187, 0.35); }
  .toggle.checked span { left: 18px; background: var(--mint); box-shadow: 0 0 8px rgba(84, 224, 187, 0.65); }
  .outline-button { height: 30px; font-size: 9px; }
  .settings-side { display: flex; flex-direction: column; gap: 13px; }
  .about-card { display: flex; flex-direction: column; align-items: center; padding: 25px 19px 20px; border: 1px solid rgba(155, 140, 255, 0.17); border-radius: 15px; background: linear-gradient(155deg, rgba(155, 140, 255, 0.1), rgba(18, 20, 34, 0.75)); text-align: center; }
  .about-logo { display: grid; grid-template-columns: repeat(3, 6px); align-items: end; gap: 4px; width: 44px; height: 44px; margin-bottom: 15px; padding: 10px; border: 1px solid rgba(255, 255, 255, 0.2); border-radius: 13px; background: linear-gradient(145deg, #9b8cff, #54e0bb); box-shadow: 0 9px 25px rgba(155, 140, 255, 0.2); transform: rotate(45deg); }
  .about-logo span { display: block; width: 6px; border-radius: 2px; background: #fff; transform: rotate(-45deg); }
  .about-logo span:nth-child(1) { height: 11px; } .about-logo span:nth-child(2) { height: 17px; } .about-logo span:nth-child(3) { height: 22px; }
  .about-card > strong { color: #e5e3f6; font-size: 13px; }
  .about-card > span { margin-top: 5px; color: #777b96; font-size: 9px; }
  .about-card p { margin: 16px 0; color: #878ba5; font-size: 10px; line-height: 1.55; }
  .outline-button.full { width: 100%; }
  .privacy-card { display: flex; align-items: flex-start; gap: 10px; padding: 14px; border: 1px solid rgba(84, 224, 187, 0.15); border-radius: 13px; color: var(--mint); background: rgba(84, 224, 187, 0.05); }
  .privacy-card strong { display: block; margin-bottom: 5px; color: #a5ead8; font-size: 10px; }
  .privacy-card p { margin: 0; color: #738e8b; font-size: 9px; line-height: 1.5; }
  @media (max-width: 850px) { .settings-layout { grid-template-columns: 1fr; } .settings-side { display: grid; grid-template-columns: 1fr 1fr; } }
  @media (max-width: 600px) { .settings-side { display: flex; } .account-row { align-items: flex-start; flex-wrap: wrap; } .account-row .primary-button, .account-row .secondary-button { margin-left: 48px; } }
</style>
