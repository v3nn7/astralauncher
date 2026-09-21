<script lang="ts">
  import { onMount } from 'svelte';
  import type { UnlistenFn } from '@tauri-apps/api/event';
  import Dashboard from './lib/components/Dashboard.svelte';
  import Icon from './lib/components/Icon.svelte';
  import ModsView from './lib/components/ModsView.svelte';
  import ProfilesView from './lib/components/ProfilesView.svelte';
  import SettingsView from './lib/components/SettingsView.svelte';
  import ServersView from './lib/components/ServersView.svelte';
  import Sidebar from './lib/components/Sidebar.svelte';
  import cosmosBackground from './assets/cosmos-background.png';
  import astraLogo from './assets/astra-logo.png';
  import {
    closeLauncher,
    chooseModFile,
    importModThroughRust,
    launchInstance,
    loadMinecraftVersions,
    listenForDeviceCode,
    listenForLaunchExit,
    listenForLaunchLog,
    listenForLaunchProgress,
    loadLauncherState,
    installModrinthMod,
    loginWithMicrosoft,
    logoutMicrosoft,
    restoreMicrosoftSession,
    saveLauncherState
  } from './lib/api';
  import { cloneInitialState, type AddModInput, type CreateProfileInput, type DeviceCodeInfo, type LauncherState, type LaunchLog, type LaunchProgress, type ModrinthProject, type Preferences, type Profile, type View } from './lib/types';

  const fallbackState = cloneInitialState();
  const fallbackProfile = fallbackState.profiles[0];

  let state: LauncherState = cloneInitialState();
  let activeView: View = 'home';
  let isLoading = true;
  let isLaunching = false;
  let authBusy = false;
  let deviceCode: DeviceCodeInfo | null = null;
  let toastMessage = '';
  let toastTone: 'success' | 'error' = 'success';
  let toastTimer: ReturnType<typeof setTimeout> | undefined;
  let deviceListener: UnlistenFn | null = null;
  let launchProgressListener: UnlistenFn | null = null;
  let launchLogListener: UnlistenFn | null = null;
  let launchExitListener: UnlistenFn | null = null;
  let launchProgress: LaunchProgress | null = null;
  let launchLogs: LaunchLog[] = [];
  let launchConsoleOpen = false;
  let availableVersions = ['1.21.11', '1.21.10', '1.21.9', '1.21.1', '1.20.6', '1.20.1', '1.19.4'];

  $: selectedProfile = state.profiles.find((profile) => profile.id === state.activeProfileId) ?? state.profiles[0] ?? fallbackProfile;
  $: pageTitle = activeView === 'home' ? 'Start' : activeView === 'profiles' ? 'Wersje i profile' : activeView === 'mods' ? 'Menedżer modów' : activeView === 'servers' ? 'Serwery' : 'Ustawienia';
  $: pageSubtitle = activeView === 'home' ? 'Twoje centrum gry' : activeView === 'profiles' ? 'Konfiguruj swoją instancję' : activeView === 'mods' ? 'Rozbuduj swój świat' : activeView === 'servers' ? 'Znajdź swoje miejsce w świecie' : 'Dopasuj Astrę do siebie';

  onMount(() => {
    let disposed = false;

    void (async () => {
      launchProgressListener = await listenForLaunchProgress((progress) => {
        if (disposed) return;
        launchProgress = progress;
        if (progress.status === 'error') launchConsoleOpen = true;
      });
      launchLogListener = await listenForLaunchLog((log) => {
        if (disposed) return;
        launchLogs = [...launchLogs, log].slice(-600);
        if (log.level === 'error') launchConsoleOpen = true;
      });
      launchExitListener = await listenForLaunchExit((exit) => {
        if (disposed) return;
        if (exit.success) {
          launchProgress = {
            phase: 'exit',
            label: 'Minecraft zakończył działanie',
            progress: 100,
            detail: 'Proces gry został zamknięty poprawnie.',
            status: 'success'
          };
        } else {
          launchProgress = {
            phase: 'crash',
            label: 'Minecraft zakończył się błędem',
            progress: 100,
            detail: `Proces zakończył się kodem ${exit.code ?? 'brak'}. Sprawdź konsolę uruchomienia.`,
            status: 'error'
          };
          launchConsoleOpen = true;
          showToast('Minecraft zakończył się błędem. Szczegóły są w konsoli uruchomienia.', 'error');
        }
      });
      const loadedState = await loadLauncherState();
      if (disposed) return;
      state = normalizeState(loadedState);
      isLoading = false;

      void loadMinecraftVersions().then((versions) => {
        if (versions?.length && !disposed) availableVersions = versions;
      }).catch(() => undefined);

      if (state.authenticated && state.accountId) {
        try {
          const restoredUser = await restoreMicrosoftSession();
          if (restoredUser) {
            state = { ...state, username: restoredUser.username, uuid: restoredUser.uuid, skinUrl: restoredUser.skinUrl ?? null, authenticated: true, accountId: restoredUser.uuid };
          }
        } catch (error) {
          state = { ...state, authenticated: false, accountId: null };
          showToast(`Sesja Microsoft wygasła: ${errorMessage(error)}`, 'error');
        }
      }

      deviceListener = await listenForDeviceCode((info) => {
        if (!disposed) {
          deviceCode = info;
          showToast('Kod Microsoft został skopiowany do schowka.');
        }
      });
    })();

    return () => {
      disposed = true;
      if (deviceListener) void deviceListener();
      if (launchProgressListener) void launchProgressListener();
      if (launchLogListener) void launchLogListener();
      if (launchExitListener) void launchExitListener();
    };
  });

  function normalizeState(value: LauncherState): LauncherState {
    return {
      ...fallbackState,
      ...value,
      username: !value.authenticated && (!value.username || value.username === 'Alex') ? 'Gracz' : value.username,
      uuid: !value.authenticated && (value.uuid === 'local-demo-user' || !value.uuid) ? '' : value.uuid,
      skinUrl: value.authenticated ? (value.skinUrl ?? null) : null,
      authenticated: Boolean(value.authenticated),
      accountId: value.accountId ?? null,
      profiles: value.profiles?.length ? value.profiles : fallbackState.profiles,
      preferences: { ...fallbackState.preferences, ...(value.preferences ?? {}) }
    };
  }

  function showToast(message: string, tone: 'success' | 'error' = 'success') {
    toastMessage = message;
    toastTone = tone;
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(() => (toastMessage = ''), 4300);
  }

  function persist() {
    void saveLauncherState(state);
  }

  function navigate(view: View) {
    activeView = view;
  }

  function selectProfile(id: string) {
    state = { ...state, activeProfileId: id };
    persist();
    const profile = state.profiles.find((item) => item.id === id);
    if (profile) showToast(`Wybrano profil „${profile.name}”.`);
  }

  async function play() {
    if (isLaunching) return;
    isLaunching = true;
    launchConsoleOpen = true;
    launchLogs = [];
    launchProgress = {
      phase: 'prepare',
      label: 'Przygotowywanie uruchomienia',
      progress: 1,
      detail: 'Sprawdzam konto, Javę i pliki Minecrafta…',
      status: 'running'
    };

    try {
      const result = await launchInstance(selectedProfile.id);

      if (result.status === 'needs-auth') {
        launchProgress = { ...launchProgress, phase: 'auth', label: 'Wymagane logowanie Microsoft', progress: 100, detail: result.message, status: 'error' };
        showToast(result.message, 'error');
        activeView = 'settings';
        return;
      }

      if (result.status === 'error') {
        launchProgress = { ...launchProgress, phase: 'error', label: 'Nie udało się uruchomić Minecrafta', progress: 100, detail: result.message, status: 'error' };
      } else if (launchProgress?.status !== 'error') {
        launchProgress = { ...launchProgress, phase: 'launch', label: 'Minecraft uruchomiony', progress: 100, detail: result.message, status: 'success' };
      }
      showToast(result.message, result.status === 'error' ? 'error' : 'success');
    } catch (error) {
      const message = errorMessage(error);
      launchProgress = { ...launchProgress, phase: 'error', label: 'Nie udało się uruchomić Minecrafta', progress: 100, detail: message, status: 'error' };
      launchLogs = [...launchLogs, { level: 'error', message }];
      showToast(message, 'error');
    } finally {
      isLaunching = false;
    }
  }

  async function login() {
    if (authBusy) return;
    authBusy = true;
    deviceCode = null;

    try {
      const user = await loginWithMicrosoft();
      state = { ...state, username: user.username, uuid: user.uuid, skinUrl: user.skinUrl ?? null, authenticated: true, accountId: user.uuid };
      persist();
      showToast(`Zalogowano jako ${user.username}.`);
    } catch (error) {
      showToast(errorMessage(error), 'error');
    } finally {
      authBusy = false;
      deviceCode = null;
    }
  }

  async function logout() {
    try {
      await logoutMicrosoft();
      state = { ...state, username: 'Gracz', uuid: '', skinUrl: null, authenticated: false, accountId: null };
      persist();
      showToast('Wylogowano konto Microsoft.');
    } catch (error) {
      showToast(errorMessage(error), 'error');
    }
  }

  function createProfile(input: CreateProfileInput) {
    const id = `profile-${Date.now()}`;
    const profile: Profile = { ...input, id, lastPlayed: 'Nigdy', mods: [] };
    state = { ...state, profiles: [...state.profiles, profile], activeProfileId: id };
    persist();
    showToast(`Utworzono profil „${profile.name}”.`);
  }

  function deleteProfile(id: string) {
    if (state.profiles.length <= 1) return;
    const profile = state.profiles.find((item) => item.id === id);
    if (!profile || !window.confirm(`Usunąć profil „${profile.name}” wraz z jego konfiguracją?`)) return;
    const profiles = state.profiles.filter((item) => item.id !== id);
    state = { ...state, profiles, activeProfileId: state.activeProfileId === id ? profiles[0].id : state.activeProfileId };
    persist();
    showToast(`Usunięto profil „${profile.name}”.`);
  }

  function addMod(input: AddModInput) {
    const mod = { id: `mod-${Date.now()}`, ...input, enabled: true };
    const profiles = state.profiles.map((profile) => profile.id === selectedProfile.id ? { ...profile, mods: [...profile.mods, mod] } : profile);
    state = { ...state, profiles };
    persist();
    showToast(`Dodano mod „${mod.name}” do profilu.`);
  }

  async function addModrinthProject(project: ModrinthProject) {
    try {
      const imported = await installModrinthMod(selectedProfile.id, project, selectedProfile.version, selectedProfile.loader);
      state = { ...state, profiles: state.profiles.map((profile) => profile.id === selectedProfile.id ? { ...profile, mods: [...profile.mods, imported] } : profile) };
      persist();
      showToast(`Pobrano „${project.title}” z Modrinth.`);
    } catch (error) {
      showToast(errorMessage(error), 'error');
    }
  }

  async function pickAndImportMod() {
    try {
      const path = await chooseModFile();
      if (!path) {
        showToast('Wybór pliku .jar jest dostępny po uruchomieniu aplikacji desktopowej.', 'error');
        return;
      }
      const imported = await importModThroughRust(selectedProfile.id, path);
      state = { ...state, profiles: state.profiles.map((profile) => profile.id === selectedProfile.id ? { ...profile, mods: [...profile.mods, imported] } : profile) };
      showToast(`Dodano plik „${imported.name}” do profilu.`);
    } catch (error) {
      showToast(errorMessage(error), 'error');
    }
  }

  function toggleMod(modId: string) {
    const profiles = state.profiles.map((profile) => profile.id === selectedProfile.id ? { ...profile, mods: profile.mods.map((mod) => mod.id === modId ? { ...mod, enabled: !mod.enabled } : mod) } : profile);
    state = { ...state, profiles };
    persist();
  }

  function removeMod(modId: string) {
    const profile = state.profiles.find((item) => item.id === selectedProfile.id);
    const mod = profile?.mods.find((item) => item.id === modId);
    if (!mod || !window.confirm(`Usunąć mod „${mod.name}” z profilu?`)) return;
    const profiles = state.profiles.map((item) => item.id === selectedProfile.id ? { ...item, mods: item.mods.filter((entry) => entry.id !== modId) } : item);
    state = { ...state, profiles };
    persist();
    showToast(`Usunięto mod „${mod.name}”.`);
  }

  function updatePreferences(patch: Partial<Preferences>) {
    state = { ...state, preferences: { ...state.preferences, ...patch } };
    persist();
  }

  function errorMessage(error: unknown): string {
    if (error instanceof Error) return error.message;
    return String(error);
  }
</script>

<svelte:head>
  <title>Astra Launcher 1.21.11</title>
</svelte:head>

<div class="app-shell">
  <div class="cosmos-background" style={`--cosmos-image: url("${cosmosBackground}")`}></div>
  <div class="background-grid"></div>
  <div class="background-glow glow-purple"></div>
  <div class="background-glow glow-mint"></div>

  <Sidebar activeView={activeView} username={state.username} skinUrl={state.skinUrl} onNavigate={navigate} onQuit={() => void closeLauncher()} />

  <main class="workspace">
    <header class="topbar" data-tauri-drag-region>
      <div class="topbar-brand">
        <img src={astraLogo} alt="Astra" />
        <span>LAUNCHER <b>1.21.11</b></span>
      </div>
      <div class="breadcrumb">
        <span class="breadcrumb-muted">ASTRA</span><Icon name="chevron-right" size={13} /><strong>{pageTitle}</strong><span class="breadcrumb-separator">/</span><span>{pageSubtitle}</span>
      </div>
      <div class="topbar-actions">
        <span class="connection-status"><span></span> {state.authenticated ? 'Konto online' : 'Tryb gościa'}</span>
        <button class="topbar-icon" aria-label="Odśwież dane" on:click={() => { isLoading = true; void loadLauncherState().then((value) => { state = normalizeState(value); isLoading = false; }); }}><Icon name="refresh" size={15} /></button>
        <button class="topbar-icon close" aria-label="Wyjdź z launchera" on:click={() => void closeLauncher()}><Icon name="x" size={16} /></button>
      </div>
    </header>

    <div class="workspace-content">
      {#if isLoading}
        <div class="loading-state"><div class="loading-orbit"></div><strong>Budzenie Astry…</strong><span>Wczytujemy twoje profile</span></div>
      {:else if activeView === 'home'}
        <Dashboard username={state.username} skinUrl={state.skinUrl} authenticated={state.authenticated} selectedProfile={selectedProfile} profiles={state.profiles} isLaunching={isLaunching} authBusy={authBusy} deviceCode={deviceCode} launchProgress={launchProgress} launchLogs={launchLogs} launchConsoleOpen={launchConsoleOpen} onToggleConsole={() => (launchConsoleOpen = !launchConsoleOpen)} onClearConsole={() => (launchLogs = [])} onPlay={() => void play()} onLogin={() => void login()} onOpenProfiles={() => navigate('profiles')} onOpenMods={() => navigate('mods')} onSelectProfile={selectProfile} />
      {:else if activeView === 'profiles'}
        <ProfilesView profiles={state.profiles} activeProfileId={state.activeProfileId} versions={availableVersions} onSelectProfile={selectProfile} onCreateProfile={createProfile} onDeleteProfile={deleteProfile} />
      {:else if activeView === 'mods'}
        <ModsView profile={selectedProfile} onToggleMod={toggleMod} onAddMod={addMod} onRemoveMod={removeMod} onPickMod={() => void pickAndImportMod()} onInstallModrinth={addModrinthProject} />
      {:else if activeView === 'servers'}
        <ServersView />
      {:else}
        <SettingsView preferences={state.preferences} username={state.username} authenticated={state.authenticated} onUpdatePreferences={updatePreferences} onLogin={() => void login()} onLogout={() => void logout()} />
      {/if}
    </div>

    <footer class="workspace-footer"><span>Astra Launcher <b>•</b> Minecraft Java Edition</span><span>Rust backend <i></i> Svelte frontend</span></footer>
  </main>

  {#if toastMessage}
    <div class:error={toastTone === 'error'} class="toast"><span class="toast-icon"><Icon name={toastTone === 'error' ? 'info' : 'check'} size={15} /></span><span>{toastMessage}</span><button aria-label="Zamknij powiadomienie" on:click={() => (toastMessage = '')}><Icon name="x" size={14} /></button></div>
  {/if}
</div>

<style>
  :global(body) { background: #080a14; }
  .app-shell { position: relative; display: flex; min-height: 100vh; overflow: hidden; color: #f5f5fb; background: radial-gradient(circle at 70% 10%, rgba(35, 31, 70, 0.2), transparent 36%), #080a14; }
  .cosmos-background { position: fixed; z-index: 0; inset: 0; pointer-events: none; background-image: linear-gradient(110deg, rgba(7, 9, 22, 0.76), rgba(7, 9, 22, 0.56) 50%, rgba(7, 9, 22, 0.78)), var(--cosmos-image); background-position: center; background-size: cover; opacity: 0.72; filter: saturate(1.05); }
  .background-grid { position: fixed; z-index: 0; inset: 0; opacity: 0.25; pointer-events: none; background-image: linear-gradient(rgba(255, 255, 255, 0.018) 1px, transparent 1px), linear-gradient(90deg, rgba(255, 255, 255, 0.018) 1px, transparent 1px); background-size: 72px 72px; mask-image: linear-gradient(to bottom, black, transparent 88%); }
  .background-glow { position: fixed; z-index: 0; width: 430px; height: 430px; border-radius: 50%; opacity: 0.18; filter: blur(85px); pointer-events: none; }
  .glow-purple { top: -190px; right: 8%; background: #7162d9; }
  .glow-mint { right: 30%; bottom: -280px; background: #2f9f87; opacity: 0.1; }
  .workspace { position: relative; z-index: 1; display: flex; flex: 1; min-width: 0; flex-direction: column; min-height: 100vh; }
  .topbar { display: flex; align-items: center; gap: 24px; min-height: 75px; padding: 0 38px 0 34px; border-bottom: 1px solid rgba(255, 255, 255, 0.055); color: #747890; }
  .topbar-brand { display: flex; align-items: center; gap: 9px; min-width: 154px; }
  .topbar-brand img { width: 83px; height: 28px; object-fit: contain; object-position: center; filter: drop-shadow(0 0 12px rgba(155, 140, 255, 0.34)); }
  .topbar-brand span { color: #777c98; font-size: 7px; font-weight: 800; letter-spacing: 0.13em; white-space: nowrap; }
  .topbar-brand b { display: block; margin-top: 3px; color: #aca5ef; font-size: 8px; letter-spacing: 0.05em; }
  .breadcrumb { display: flex; align-items: center; gap: 7px; flex: 1; font-size: 10px; }
  .breadcrumb-muted { color: #565b74; font-size: 9px; font-weight: 800; letter-spacing: 0.15em; }
  .breadcrumb strong { color: #deddea; font-size: 11px; font-weight: 650; }
  .breadcrumb-separator { margin-left: 4px; color: #41465d; }
  .breadcrumb > span:last-child { color: #777b93; }
  .topbar-actions { display: flex; align-items: center; gap: 13px; }
  .connection-status { display: inline-flex; align-items: center; gap: 6px; color: #777c93; font-size: 9px; }
  .connection-status span { width: 5px; height: 5px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 8px var(--mint); }
  .topbar-icon { display: grid; place-items: center; width: 29px; height: 29px; padding: 0; border: 1px solid var(--line); border-radius: 8px; color: #717690; background: rgba(255, 255, 255, 0.025); transition: 180ms ease; }
  .topbar-icon:hover { color: #d7d3ff; border-color: rgba(155, 140, 255, 0.35); background: rgba(155, 140, 255, 0.1); }
  .topbar-icon.close:hover { color: #ff9baa; border-color: rgba(255, 113, 134, 0.3); background: rgba(255, 113, 134, 0.09); }
  .workspace-content { width: min(1120px, 100%); flex: 1; margin: 0 auto; padding: 34px 38px 28px; }
  .workspace-footer { display: flex; justify-content: space-between; padding: 0 38px 20px; color: #4f556d; font-size: 8px; letter-spacing: 0.03em; }
  .workspace-footer b { margin: 0 5px; color: #343a50; }
  .workspace-footer i { display: inline-block; width: 5px; height: 5px; margin-left: 3px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 6px var(--mint); }
  .loading-state { display: flex; align-items: center; flex-direction: column; justify-content: center; min-height: 430px; color: #9e9bbd; }
  .loading-orbit { width: 43px; height: 43px; margin-bottom: 19px; border: 2px solid rgba(155, 140, 255, 0.2); border-top-color: var(--purple-bright); border-radius: 50%; animation: spin 850ms linear infinite; }
  .loading-state strong { color: #dcd9ee; font-size: 13px; }
  .loading-state span { margin-top: 6px; color: #6c718a; font-size: 10px; }
  @keyframes spin { to { transform: rotate(360deg); } }
  .toast { position: fixed; z-index: 50; right: 25px; bottom: 25px; display: flex; align-items: center; gap: 9px; max-width: min(430px, calc(100vw - 30px)); padding: 11px 11px 11px 12px; border: 1px solid rgba(84, 224, 187, 0.24); border-radius: 11px; color: #c0eee2; background: rgba(15, 42, 40, 0.94); box-shadow: 0 16px 40px rgba(0, 0, 0, 0.32); font-size: 10px; animation: toast-in 250ms ease both; }
  .toast.error { border-color: rgba(255, 113, 134, 0.28); color: #ffd0d7; background: rgba(56, 20, 32, 0.95); }
  .toast-icon { display: grid; place-items: center; width: 23px; height: 23px; flex: 0 0 auto; border-radius: 7px; color: var(--mint); background: rgba(84, 224, 187, 0.13); }
  .toast.error .toast-icon { color: var(--danger); background: rgba(255, 113, 134, 0.13); }
  .toast > span:nth-child(2) { line-height: 1.4; }
  .toast button { display: grid; place-items: center; width: 23px; height: 23px; margin-left: 4px; padding: 0; border: 0; border-radius: 6px; color: #7ca69f; background: transparent; }
  .toast button:hover { color: #fff; background: rgba(255, 255, 255, 0.08); }
  @keyframes toast-in { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: translateY(0); } }
  @media (max-width: 800px) { .topbar { padding-inline: 22px; } .workspace-content { padding-inline: 22px; } .workspace-footer { padding-inline: 22px; } .breadcrumb > span:last-child, .breadcrumb-separator { display: none; } }
  @media (max-width: 560px) { .topbar { min-height: 63px; padding-inline: 15px; } .breadcrumb-muted { display: none; } .workspace-content { padding: 22px 15px; } .workspace-footer { padding: 0 15px 15px; font-size: 7px; } .workspace-footer span:last-child { display: none; } .connection-status { display: none; } }
</style>
