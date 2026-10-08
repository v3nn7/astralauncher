<script lang="ts">
  import { onMount, tick } from 'svelte';
  import type { UnlistenFn } from '@tauri-apps/api/event';
  import Icon from './lib/components/Icon.svelte';
  import Sidebar from './lib/components/Sidebar.svelte';
  import astraIcon from './assets/astra-icon-256.webp';
  import loadingArt from './assets/loading-bg.webp';
  import {
    closeLauncher,
    chooseJavaExecutable,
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
    listenForBuiltinModUpdate,
    loginWithMicrosoft,
    logoutMicrosoft,
    removeModThroughRust,
    restoreMicrosoftSession,
    saveLauncherState,
    setModEnabledThroughRust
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
  let builtinUpdateListener: UnlistenFn | null = null;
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

      // Wbudowany mod aktualizuje się sam z GitHub (v3nn7/astrabuiltin).
      builtinUpdateListener = await listenForBuiltinModUpdate((info) => {
        if (disposed) return;
        void refreshState();
        showToast(`Astra Client zaktualizowany automatycznie do ${info.latestVersion}.`);
      });
    })();

    return () => {
      disposed = true;
      if (deviceListener) void deviceListener();
      if (launchProgressListener) void launchProgressListener();
      if (launchLogListener) void launchLogListener();
      if (launchExitListener) void launchExitListener();
      if (builtinUpdateListener) void builtinUpdateListener();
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

  async function refreshState() {
    try {
      state = normalizeState(await loadLauncherState());
    } catch (error) {
      console.warn('Nie udało się odświeżyć stanu:', error);
    }
  }

  function navigate(view: View) {
    activeView = view;
  }

  async function launchFromSidebar() {
    navigate('home');
    await tick();
    await play();
  }

  function selectProfile(id: string) {
    state = { ...state, activeProfileId: id };
    persist();
    const profile = state.profiles.find((item) => item.id === id);
    if (profile) showToast(`Wybrano profil „${profile.name}”.`);
  }

  async function play(server?: string) {
    if (isLaunching) return;
    if (!state.authenticated) {
      void login();
      return;
    }
    isLaunching = true;
    launchConsoleOpen = true;
    launchLogs = [];
    launchProgress = {
      phase: 'prepare',
      label: 'Przygotowywanie uruchomienia',
      progress: 1,
      detail: server ? `Po starcie gra połączy się z ${server}…` : 'Sprawdzam konto, Javę i pliki Minecrafta…',
      status: 'running'
    };

    try {
      const result = await launchInstance(selectedProfile.id, server);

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

  /** One click: start the active profile and connect straight to `address`. */
  function joinServer(address: string) {
    activeView = 'home';
    void play(address);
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
      // Backend dopisał moda do state.json — podepnij go do UI tylko raz.
      state = {
        ...state,
        profiles: state.profiles.map((profile) =>
          profile.id === selectedProfile.id && !profile.mods.some((entry) => entry.id === imported.id)
            ? { ...profile, mods: [...profile.mods, imported] }
            : profile
        )
      };
      persist();
      showToast(`Dodano plik „${imported.name}” do profilu.`);
    } catch (error) {
      showToast(errorMessage(error), 'error');
    }
  }

  async function toggleMod(modId: string) {
    const profile = state.profiles.find((item) => item.id === selectedProfile.id);
    const mod = profile?.mods.find((item) => item.id === modId);
    if (!mod) return;
    const nextEnabled = !mod.enabled;

    try {
      const updated = await setModEnabledThroughRust(selectedProfile.id, modId, nextEnabled);
      const profiles = state.profiles.map((item) =>
        item.id === selectedProfile.id
          ? {
              ...item,
              mods: item.mods.map((entry) =>
                entry.id === modId ? { ...(updated ?? entry), enabled: nextEnabled } : entry
              )
            }
          : item
      );
      state = { ...state, profiles };
      persist();
      if (modId === 'astra-client') {
        showToast(nextEnabled ? 'Włączono Astra Client — pojawi się po starcie gry.' : 'Wyłączono Astra Client — plik moda odłożony na bok.');
      }
    } catch (error) {
      showToast(errorMessage(error), 'error');
    }
  }

  async function removeMod(modId: string) {
    const profile = state.profiles.find((item) => item.id === selectedProfile.id);
    const mod = profile?.mods.find((item) => item.id === modId);
    if (!mod) return;
    // Potwierdzenie obsługuje ModsView (ładny modal). Tu już tylko wykonujemy.
    try {
      await removeModThroughRust(selectedProfile.id, modId);
    } catch (error) {
      showToast(errorMessage(error), 'error');
      return;
    }
    const profiles = state.profiles.map((item) =>
      item.id === selectedProfile.id ? { ...item, mods: item.mods.filter((entry) => entry.id !== modId) } : item
    );
    state = { ...state, profiles };
    persist();
    showToast(`Usunięto mod „${mod.name}” razem z plikiem.`);
  }

  function updatePreferences(patch: Partial<Preferences>) {
    state = { ...state, preferences: { ...state.preferences, ...patch } };
    persist();
  }

  async function chooseJava() {
    try {
      const path = await chooseJavaExecutable();
      if (!path) return;
      updatePreferences({ javaPath: path });
      showToast('Zapisano ścieżkę do Javy.');
    } catch (error) {
      showToast(`Nie udało się wybrać Javy: ${errorMessage(error)}`, 'error');
    }
  }

  function errorMessage(error: unknown): string {
    if (error instanceof Error) return error.message;
    return String(error);
  }
</script>

<svelte:head>
  <title>Astra Launcher {selectedProfile.version}</title>
</svelte:head>

<div class="app-shell">
  <Sidebar activeView={activeView} username={state.username} skinUrl={state.skinUrl} authenticated={state.authenticated} isLaunching={isLaunching} authBusy={authBusy} modCount={selectedProfile.mods.length} onNavigate={navigate} onLaunch={launchFromSidebar} onLogin={() => void login()} onQuit={() => void closeLauncher()} />

  <main class="workspace">
    <header class="topbar" data-tauri-drag-region>
      <div class="topbar-brand">
        <img class="topbar-mark" src={astraIcon} alt="" />
        <span class="topbar-wordmark">ASTRA <b>LAUNCHER</b></span>
        <span class="topbar-version">{selectedProfile.version}</span>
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

    {#key activeView}<div class="workspace-content">
      {#if isLoading}
        <div class="loading-state boot" style={`background-image: url(${loadingArt})`}><img class="loading-icon" src={astraIcon} alt="" /><strong>Budzenie Astry…</strong><span>Wczytujemy twoje profile</span><div class="loading-bar"><i></i></div></div>
      {:else if activeView === 'home'}
        {#await import('./lib/components/Dashboard.svelte') then module}
          <svelte:component this={module.default} username={state.username} skinUrl={state.skinUrl} authenticated={state.authenticated} selectedProfile={selectedProfile} profiles={state.profiles} isLaunching={isLaunching} authBusy={authBusy} deviceCode={deviceCode} launchProgress={launchProgress} launchLogs={launchLogs} launchConsoleOpen={launchConsoleOpen} onToggleConsole={() => (launchConsoleOpen = !launchConsoleOpen)} onClearConsole={() => (launchLogs = [])} onPlay={() => void play()} onLogin={() => void login()} onOpenProfiles={() => navigate('profiles')} onOpenMods={() => navigate('mods')} onOpenServers={() => navigate('servers')} onJoinServer={joinServer} onSelectProfile={selectProfile} />
        {:catch}
          <div class="loading-state"><strong>Ekran startowy nie mógł się wczytać.</strong><span>Uruchom launcher ponownie.</span></div>
        {/await}
      {:else if activeView === 'profiles'}
        {#await import('./lib/components/ProfilesView.svelte') then module}
          <svelte:component this={module.default} profiles={state.profiles} activeProfileId={state.activeProfileId} versions={availableVersions} onSelectProfile={selectProfile} onCreateProfile={createProfile} onDeleteProfile={deleteProfile} onModpackInstalled={() => void refreshState()} />
        {:catch}
          <div class="loading-state"><strong>Nie udało się wczytać profili.</strong><span>Spróbuj ponownie uruchomić launcher.</span></div>
        {/await}
      {:else if activeView === 'mods'}
        {#await import('./lib/components/ModsView.svelte') then module}
          <svelte:component this={module.default} profile={selectedProfile} onToggleMod={toggleMod} onAddMod={addMod} onRemoveMod={removeMod} onPickMod={() => void pickAndImportMod()} onInstallModrinth={addModrinthProject} />
        {:catch}
          <div class="loading-state"><strong>Nie udało się wczytać menedżera modów.</strong><span>Spróbuj ponownie uruchomić launcher.</span></div>
        {/await}
      {:else if activeView === 'servers'}
        {#await import('./lib/components/ServersView.svelte') then module}
          <svelte:component this={module.default} profileName={selectedProfile.name} profileVersion={selectedProfile.version} authenticated={state.authenticated} isLaunching={isLaunching} onJoin={joinServer} />
        {:catch}
          <div class="loading-state"><strong>Nie udało się wczytać listy serwerów.</strong><span>Spróbuj ponownie uruchomić launcher.</span></div>
        {/await}
      {:else}
        {#await import('./lib/components/SettingsView.svelte') then module}
          <svelte:component this={module.default} preferences={state.preferences} username={state.username} authenticated={state.authenticated} onUpdatePreferences={updatePreferences} onChooseJava={() => void chooseJava()} onLogin={() => void login()} onLogout={() => void logout()} />
        {:catch}
          <div class="loading-state"><strong>Nie udało się wczytać ustawień.</strong><span>Spróbuj ponownie uruchomić launcher.</span></div>
        {/await}
      {/if}
    </div>{/key}

    <footer class="workspace-footer"><span>Astra Launcher <b>•</b> Minecraft Java Edition</span><span>Rust backend <i></i> Svelte frontend</span></footer>
  </main>

  {#if toastMessage}
    <div class:error={toastTone === 'error'} class="toast"><span class="toast-icon"><Icon name={toastTone === 'error' ? 'info' : 'check'} size={15} /></span><span>{toastMessage}</span><button aria-label="Zamknij powiadomienie" on:click={() => (toastMessage = '')}><Icon name="x" size={14} /></button></div>
  {/if}
</div>

<style>
  :global(body) { background: var(--bg); }
  .app-shell { position: relative; display: flex; min-height: 100vh; overflow: hidden; color: #e8eaeb; background: var(--bg); }
  .workspace { position: relative; z-index: 1; display: flex; flex: 1; min-width: 0; flex-direction: column; min-height: 100vh; }
  .topbar { display: flex; align-items: center; gap: 24px; min-height: 52px; padding: 0 24px 0 28px; border-bottom: 1px solid var(--line); color: #858b8f; background: #0b0c0d; }
  .topbar-brand { display: flex; align-items: center; gap: 9px; min-width: 179px; }
  .topbar-mark { width: 26px; height: 26px; image-rendering: pixelated; }
  .topbar-wordmark { color: #eceeef; font-size: 12px; font-weight: 800; letter-spacing: 0.08em; white-space: nowrap; }
  .topbar-wordmark b { margin-left: 4px; color: #838a8e; font-size: 7px; font-weight: 750; letter-spacing: 0.15em; }
  .topbar-version { padding-left: 9px; border-left: 1px solid var(--line); color: #8e9599; font-size: 8px; font-weight: 650; white-space: nowrap; }
  .breadcrumb { display: flex; align-items: center; gap: 7px; flex: 1; font-size: 10px; }
  .breadcrumb-muted { color: #777e82; font-size: 9px; font-weight: 800; letter-spacing: 0.15em; }
  .breadcrumb strong { color: #e4e6e7; font-size: 11px; font-weight: 650; }
  .breadcrumb-separator { margin-left: 4px; color: #696f73; }
  .breadcrumb > span:last-child { color: #858b8f; }
  .topbar-actions { display: flex; align-items: center; gap: 13px; }
  .connection-status { display: inline-flex; align-items: center; gap: 6px; color: #858b8f; font-size: 9px; }
  .connection-status span { width: 5px; height: 5px; border-radius: 50%; background: var(--success); box-shadow: 0 0 8px var(--success); }
  .topbar-icon { display: grid; place-items: center; width: 29px; height: 29px; padding: 0; border: 1px solid var(--line); border-radius: 8px; color: #969da1; background: rgba(255, 255, 255, 0.025); transition: 180ms ease; }
  .topbar-icon:hover { color: var(--accent-bright); border-color: rgba(232, 121, 32, 0.42); background: var(--accent-soft); }
  .topbar-icon.close:hover { color: #ff9baa; border-color: rgba(199, 127, 135, 0.3); background: rgba(199, 127, 135, 0.09); }
  .workspace-content { width: min(1440px, 100%); flex: 1; margin: 0 auto; padding: 26px 34px 24px; animation: view-in 380ms cubic-bezier(.2,.9,.3,1) both; }
  @keyframes view-in { from { opacity: 0; transform: translateY(10px) scale(0.995); } }
  .workspace-footer { display: flex; justify-content: space-between; padding: 0 38px 20px; color: #777e82; font-size: 8px; letter-spacing: 0.03em; }
  .workspace-footer b { margin: 0 5px; color: #696f73; }
  .workspace-footer i { display: inline-block; width: 5px; height: 5px; margin-left: 3px; border-radius: 50%; background: var(--success); box-shadow: 0 0 6px var(--success); }
  .loading-state { display: flex; align-items: center; flex-direction: column; justify-content: center; min-height: 430px; color: #a5aaad; }
  .loading-state.boot { position: relative; min-height: min(560px, 70vh); overflow: hidden; border: 1px solid var(--border); border-radius: var(--radius); background-position: center; background-size: cover; image-rendering: pixelated; }
  .loading-state.boot::before { position: absolute; inset: 0; background: radial-gradient(ellipse at center, rgba(8, 9, 12, 0.35), rgba(8, 9, 12, 0.85)); content: ''; }
  .loading-state.boot > * { position: relative; }
  .loading-icon { width: 72px; height: 72px; margin-bottom: 14px; image-rendering: pixelated; filter: drop-shadow(0 0 18px rgba(240, 122, 28, 0.55)); animation: boot-bob 1.6s ease-in-out infinite; }
  @keyframes boot-bob { 50% { transform: translateY(-6px) rotate(-5deg); } }
  .loading-bar { width: 180px; height: 6px; margin-top: 16px; overflow: hidden; border-radius: 3px; background: rgba(255, 255, 255, 0.1); }
  .loading-bar i { display: block; width: 40%; height: 100%; border-radius: inherit; background: linear-gradient(90deg, var(--accent), var(--accent-bright)); animation: boot-bar 1.1s ease-in-out infinite; }
  @keyframes boot-bar { from { transform: translateX(-100%); } to { transform: translateX(250%); } }
  .loading-state strong { color: #e1e3e5; font-size: 13px; }
  .loading-state span { margin-top: 6px; color: #858b8f; font-size: 10px; }
  @keyframes spin { to { transform: rotate(360deg); } }
  .toast { position: fixed; z-index: 50; right: 25px; bottom: 25px; display: flex; align-items: center; gap: 9px; max-width: min(430px, calc(100vw - 30px)); padding: 11px 11px 11px 12px; border: 1px solid rgba(157, 175, 159, 0.24); border-radius: 11px; color: #aeb9af; background: rgba(15, 42, 40, 0.94); box-shadow: 0 16px 40px rgba(0, 0, 0, 0.32); font-size: 10px; animation: toast-in 250ms ease both; }
  .toast.error { border-color: rgba(199, 127, 135, 0.28); color: #ffd0d7; background: rgba(56, 20, 32, 0.95); }
  .toast-icon { display: grid; place-items: center; width: 23px; height: 23px; flex: 0 0 auto; border-radius: 7px; color: var(--success); background: rgba(157, 175, 159, 0.13); }
  .toast.error .toast-icon { color: var(--danger); background: rgba(199, 127, 135, 0.13); }
  .toast > span:nth-child(2) { line-height: 1.4; }
  .toast button { display: grid; place-items: center; width: 23px; height: 23px; margin-left: 4px; padding: 0; border: 0; border-radius: 6px; color: #7ca69f; background: transparent; }
  .toast button:hover { color: #fff; background: rgba(255, 255, 255, 0.08); }
  @keyframes toast-in { from { opacity: 0; transform: translateY(8px); } to { opacity: 1; transform: translateY(0); } }
  @media (max-height: 780px) and (min-width: 651px) { .workspace-content { padding-top: 20px; padding-bottom: 20px; } }
  @media (max-width: 800px) { .topbar { padding-inline: 22px; } .workspace-content { padding-inline: 22px; } .workspace-footer { padding-inline: 22px; } .breadcrumb > span:last-child, .breadcrumb-separator { display: none; } }
  @media (max-width: 560px) { .topbar { min-height: 63px; padding-inline: 15px; } .breadcrumb-muted { display: none; } .workspace-content { padding: 22px 15px; } .workspace-footer { padding: 0 15px 15px; font-size: 7px; } .workspace-footer span:last-child { display: none; } .connection-status { display: none; } }
</style>
