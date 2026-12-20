<script lang="ts">
  import { checkLauncherUpdate, installLauncherUpdate, type LauncherUpdateInfo } from '../api';
  import Icon from './Icon.svelte';
  import SelectMenu from './SelectMenu.svelte';
  import type { Preferences } from '../types';

  export let preferences: Preferences;
  export let username: string;
  export let authenticated: boolean;
  export let onUpdatePreferences: (patch: Partial<Preferences>) => void = () => undefined;
  export let onChooseJava: () => void = () => undefined;
  export let onLogin: () => void = () => undefined;
  export let onLogout: () => void = () => undefined;

  const memoryOptions = [4096, 6144, 8192, 12288, 16384];
  const memoryLabels = memoryOptions.map((memory) => `${memory / 1024} GB`);

  let updateInfo: LauncherUpdateInfo | null = null;
  let updateStatus = '';
  let checkingUpdate = false;
  let installingUpdate = false;

  async function handleCheckUpdate() {
    checkingUpdate = true;
    updateStatus = '';
    try {
      updateInfo = await checkLauncherUpdate();
      updateStatus = updateInfo.updateAvailable
        ? `Dostępna nowa wersja ${updateInfo.tag}!`
        : `Masz najnowszą wersję (${updateInfo.currentVersion}).`;
    } catch (error) {
      updateStatus = String(error);
    } finally {
      checkingUpdate = false;
    }
  }

  async function handleInstallUpdate() {
    installingUpdate = true;
    updateStatus = 'Pobieranie instalatora…';
    try {
      updateStatus = await installLauncherUpdate();
    } catch (error) {
      updateStatus = String(error);
    } finally {
      installingUpdate = false;
    }
  }
</script>

<div class="settings-view page-enter">
  <div class="view-heading"><div><span class="section-kicker">PREFERENCJE</span><h1>Ustawienia</h1><p>Dopasuj Astrę do swojego komputera i sposobu grania.</p></div></div>

  <div class="settings-layout">
    <div class="settings-main">
      <section class="settings-card account-card">
        <div class="card-heading"><span class="heading-icon accent"><Icon name="user" size={17} /></span><div><h2>Konto Microsoft</h2><p>To konto będzie używane do uruchamiania Minecraft Java Edition.</p></div></div>
        <div class="account-row"><div class="account-avatar"><span></span></div><div class="account-row-copy"><strong>{authenticated ? username : 'Brak zalogowanego konta'}</strong><span>{authenticated ? 'Sesja Microsoft aktywna' : 'Zaloguj się, aby grać online'}</span></div>{#if authenticated}<button class="secondary-button" on:click={onLogout}>Wyloguj</button>{:else}<button class="primary-button small" on:click={onLogin}>Zaloguj Microsoft</button>{/if}</div>
      </section>

      <section class="settings-card">
        <div class="card-heading"><span class="heading-icon mint"><Icon name="cpu" size={17} /></span><div><h2>Wydajność Minecrafta</h2><p>Ustawienia JVM używane przez wybrany profil.</p></div></div>
        <div class="setting-row"><span><strong>Pamięć RAM</strong><small>Ilość pamięci przekazana grze</small></span><SelectMenu value={`${preferences.memory / 1024} GB`} options={memoryLabels} ariaLabel="Pamięć RAM" onChange={(next) => onUpdatePreferences({ memory: Number.parseFloat(next) * 1024 })} /></div>
        <div class="setting-row"><span><strong>Ścieżka Java</strong><small>{preferences.javaPath}</small></span><button class="outline-button" on:click={onChooseJava}><Icon name="folder" size={14} /> Wybierz</button></div>
      </section>

      <section class="settings-card">
        <div class="card-heading"><span class="heading-icon orange"><Icon name="settings" size={17} /></span><div><h2>Zachowanie launchera</h2><p>Automatyzacje i wygląd aplikacji.</p></div></div>
        <label class="setting-row toggle-row"><span><strong>Automatyczne aktualizacje</strong><small>Sprawdzaj nowe wersje Astry przy starcie</small></span><button class:checked={preferences.autoUpdate} class="toggle" on:click={() => onUpdatePreferences({ autoUpdate: !preferences.autoUpdate })} aria-label="Automatyczne aktualizacje"><span></span></button></label>
        <label class="setting-row toggle-row"><span><strong>Zamykaj do traya</strong><small>Minimalizuj zamiast zamykać okno</small></span><button class:checked={preferences.closeToTray} class="toggle" on:click={() => onUpdatePreferences({ closeToTray: !preferences.closeToTray })} aria-label="Zamykaj do traya"><span></span></button></label>
        <label class="setting-row toggle-row"><span><strong>Płynne animacje</strong><small>Efekty przejścia interfejsu</small></span><button class:checked={preferences.animations} class="toggle" on:click={() => onUpdatePreferences({ animations: !preferences.animations })} aria-label="Płynne animacje"><span></span></button></label>
      </section>
    </div>

    <aside class="settings-side">
      <div class="about-card">
        <div class="about-logo" aria-hidden="true"><span>A</span><i></i></div>
        <strong>Astra Launcher</strong>
        <span>Wersja 0.1.1 • Beta</span>
        <p>Launcher Minecraft Java z profilami, modami i logowaniem Microsoft.</p>
        <div class="about-actions">
          {#if updateInfo?.updateAvailable}
            <button class="primary-button small full" on:click={handleInstallUpdate} disabled={installingUpdate}>
              <Icon name="download" size={14} /> {installingUpdate ? 'Pobieranie…' : `Zainstaluj ${updateInfo.tag}`}
            </button>
          {:else}
            <button class="outline-button full" on:click={handleCheckUpdate} disabled={checkingUpdate}>
              <Icon name="refresh" size={14} /> {checkingUpdate ? 'Sprawdzam…' : 'Sprawdź aktualizacje'}
            </button>
          {/if}
          {#if updateStatus}
            <small class="update-status">{updateStatus}</small>
          {/if}
          <a class="outline-button full" href="https://github.com/v3nn7/astralauncher" target="_blank" rel="noreferrer"><Icon name="link" size={14} /> Otwórz repozytorium</a>
        </div>
      </div>
      <div class="privacy-card"><Icon name="shield" size={17} /><div><strong>Twoje dane są lokalne</strong><p>Tokeny logowania są przechowywane w katalogu danych Astry i nie trafiają do naszego serwera.</p></div></div>
    </aside>
  </div>
</div>

<style>
  .settings-view { display: flex; flex-direction: column; gap: 23px; }
  .page-enter { animation: page-enter 360ms ease both; }
  @keyframes page-enter { from { opacity: 0; transform: translateY(7px); } to { opacity: 1; transform: translateY(0); } }
  .view-heading h1 { margin: 7px 0; color: #e5e7e8; font-size: 30px; letter-spacing: -0.055em; }
  .section-kicker { color: #969c9f; font-size: 9px; font-weight: 700; letter-spacing: 0.14em; }
  .view-heading p { margin: 0; color: #a5aaad; font-size: 12px; }
  .settings-layout { display: grid; grid-template-columns: minmax(0, 1fr) 270px; align-items: start; gap: 18px; }
  .settings-main { display: flex; flex-direction: column; gap: 14px; }
  .settings-card { padding: 19px; border: 1px solid var(--line); border-radius: 11px; background: var(--panel); }
  .card-heading { display: flex; align-items: flex-start; gap: 11px; padding-bottom: 16px; border-bottom: 1px solid var(--line); }
  .heading-icon { display: grid; place-items: center; width: 34px; height: 34px; flex: 0 0 auto; border-radius: 10px; }
  .heading-icon.accent { color: var(--accent-bright); background: var(--accent-soft); }
  .heading-icon.mint { color: #d5d8da; background: rgba(255,255,255,0.07); }
  .heading-icon.orange { color: var(--accent-bright); background: var(--accent-soft); }
  .card-heading h2 { margin: 1px 0 4px; color: #e4e6e7; font-size: 15px; }
  .card-heading p { margin: 0; color: #a1a6aa; font-size: 11px; }
  .account-row { display: flex; align-items: center; gap: 11px; padding-top: 17px; }
  .account-avatar { display: grid; place-items: center; width: 42px; height: 42px; border: 1px solid rgba(232, 121, 32, 0.24); border-radius: 9px; background: #25282a; }
  .account-avatar span { width: 13px; height: 13px; border: 2px solid #d5d8da; border-radius: 3px; box-shadow: 0 8px 0 -3px #d5d8da; }
  .account-row-copy { flex: 1; min-width: 0; }
  .account-row-copy strong, .account-row-copy span { display: block; }
  .account-row-copy strong { color: #e0e2e4; font-size: 13px; }
  .account-row-copy span { margin-top: 4px; color: #a1a6aa; font-size: 10px; }
  .primary-button, .secondary-button, .outline-button { display: inline-flex; align-items: center; justify-content: center; gap: 7px; height: 38px; padding: 0 14px; border-radius: 8px; font-size: 11px; font-weight: 650; text-decoration: none; transition: 160ms ease; }
  .primary-button { border: 1px solid rgba(255, 255, 255, 0.14); color: #fff; background: var(--accent); }
  .primary-button:hover { filter: brightness(1.08); transform: translateY(-1px); }
  .primary-button.small { height: 35px; font-size: 10px; }
  .secondary-button, .outline-button { border: 1px solid var(--line); color: #acb1b4; background: rgba(255, 255, 255, 0.04); }
  .secondary-button:hover, .outline-button:hover { color: #fff; background: rgba(255, 255, 255, 0.08); }
  .setting-row { display: flex; align-items: center; justify-content: space-between; gap: 15px; min-height: 64px; border-bottom: 1px solid rgba(255, 255, 255, 0.055); }
  .setting-row:last-child { border-bottom: 0; }
  .setting-row > span:first-child { min-width: 0; }
  .setting-row strong, .setting-row small { display: block; }
  .setting-row strong { color: #dfe1e3; font-size: 12px; font-weight: 600; }
  .setting-row small { margin-top: 4px; color: #a1a6aa; font-size: 10px; }
  .setting-row :global(.select-menu) { width: 108px; flex: 0 0 auto; }
  .setting-row :global(.select-trigger) { height: 34px; margin-top: 0; color: #d5d8da; background: rgba(255, 255, 255, 0.055); font-size: 11px; }
  .setting-row :global(.select-options) { top: 40px; }
  .toggle { position: relative; width: 38px; height: 22px; flex: 0 0 auto; padding: 0; border: 0; border-radius: 12px; background: #303437; transition: 160ms ease; }
  .toggle span { position: absolute; top: 3px; left: 3px; width: 16px; height: 16px; border-radius: 50%; background: #a0a5a8; transition: 160ms ease; }
  .toggle.checked { background: rgba(232, 121, 32, 0.48); }
  .toggle.checked span { left: 19px; background: #f5a053; }
  .outline-button { min-height: 35px; font-size: 10px; cursor: pointer; }
  .settings-side { display: flex; flex-direction: column; gap: 13px; }
  .about-card { display: flex; flex-direction: column; align-items: center; padding: 24px 19px 19px; border: 1px solid var(--line); border-radius: 11px; background: var(--panel); text-align: center; }
  .about-logo { position: relative; display: grid; place-items: center; width: 46px; height: 46px; margin-bottom: 14px; border: 1px solid rgba(232, 121, 32, 0.28); border-radius: 10px; color: #f1f2f3; background: #222426; }
  .about-logo span { font-size: 25px; font-weight: 750; line-height: 1; letter-spacing: -0.1em; transform: translateX(-2px); }
  .about-logo i { position: absolute; right: 8px; bottom: 8px; width: 6px; height: 6px; border-radius: 2px; background: var(--accent); }
  .about-card > strong { color: #e5e7e8; font-size: 15px; }
  .about-card > span { margin-top: 5px; color: #a1a6aa; font-size: 10px; }
  .about-card p { margin: 15px 0; color: #a1a6aa; font-size: 11px; line-height: 1.55; }
  .about-actions { display: flex; flex-direction: column; gap: 8px; width: 100%; }
  .update-status { color: #b7bdc1; font-size: 10px; line-height: 1.4; }
  .outline-button.full { width: 100%; }
  .privacy-card { display: flex; align-items: flex-start; gap: 10px; padding: 14px; border: 1px solid rgba(255,255,255,0.085); border-radius: 10px; color: #c1c5c7; background: var(--panel); }
  .privacy-card :global(svg) { flex: 0 0 auto; color: var(--accent-bright); }
  .privacy-card strong { display: block; margin-bottom: 5px; color: #dfe1e3; font-size: 11px; }
  .privacy-card p { margin: 0; color: #a1a6aa; font-size: 10px; line-height: 1.55; }
  @media (max-width: 850px) { .settings-layout { grid-template-columns: 1fr; } .settings-side { display: grid; grid-template-columns: 1fr 1fr; } }
  @media (max-width: 600px) { .settings-side { display: flex; } .account-row { align-items: flex-start; flex-wrap: wrap; } .account-row .primary-button, .account-row .secondary-button { margin-left: 48px; } }
</style>
