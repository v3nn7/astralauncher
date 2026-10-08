import { invoke } from '@tauri-apps/api/core';
import { listen, type UnlistenFn } from '@tauri-apps/api/event';
import { open } from '@tauri-apps/plugin-dialog';
import {
  cloneInitialState,
  type AddModInput,
  type AuthenticatedUser,
  type BuiltinUpdateInfo,
  type DeviceCodeInfo,
  type LauncherState,
  type LaunchExit,
  type LaunchLog,
  type LaunchProgress,
  type LaunchResult,
  type ModInfo,
  type ModrinthProject,
  type Profile
} from './types';

const browserStorageKey = 'astra-launcher-state';

function isTauri(): boolean {
  return typeof window !== 'undefined' && '__TAURI_INTERNALS__' in window;
}

export async function loadLauncherState(): Promise<LauncherState> {
  if (isTauri()) {
    try {
      return await invoke<LauncherState>('get_launcher_state');
    } catch (error) {
      console.warn('Nie udało się wczytać stanu z Rust:', error);
    }
  }

  try {
    const saved = localStorage.getItem(browserStorageKey);
    if (saved) return JSON.parse(saved) as LauncherState;
  } catch (error) {
    console.warn('Nie udało się wczytać stanu demo:', error);
  }

  return cloneInitialState();
}

export async function saveLauncherState(state: LauncherState): Promise<void> {
  if (isTauri()) {
    try {
      await invoke('save_launcher_state', { state });
      return;
    } catch (error) {
      console.warn('Nie udało się zapisać stanu przez Rust:', error);
    }
  }

  try {
    localStorage.setItem(browserStorageKey, JSON.stringify(state));
  } catch (error) {
    console.warn('Nie udało się zapisać stanu demo:', error);
  }
}

/** Launches a profile; with `server` set, Minecraft joins that server right after starting. */
export async function launchInstance(profileId: string, server?: string): Promise<LaunchResult> {
  if (isTauri()) {
    try {
      return await invoke<LaunchResult>('launch_instance', { profileId, server: server ?? null });
    } catch (error) {
      return { status: 'error', message: `Nie udało się uruchomić instancji: ${String(error)}` };
    }
  }

  return {
    status: 'demo',
    message: 'Instancja jest gotowa. Tryb przeglądarkowy nie uruchamia procesu Minecraft.'
  };
}

export async function closeLauncher(): Promise<void> {
  if (isTauri()) await invoke('close_launcher');
}

export async function addModThroughRust(profileId: string, mod: AddModInput): Promise<void> {
  if (isTauri()) await invoke('add_mod', { profileId, mod });
}

export async function chooseModFile(): Promise<string | null> {
  if (!isTauri()) return null;
  const selected = await open({
    multiple: false,
    directory: false,
    filters: [{ name: 'Minecraft mod', extensions: ['jar'] }]
  });
  return typeof selected === 'string' ? selected : null;
}

export async function chooseJavaExecutable(): Promise<string | null> {
  if (!isTauri()) return null;
  const selected = await open({
    multiple: false,
    directory: false,
    title: 'Wybierz Java 21',
    filters: [{ name: 'Java', extensions: ['exe'] }]
  });
  return typeof selected === 'string' ? selected : null;
}

export async function importModThroughRust(profileId: string, path: string): Promise<ModInfo> {
  return invoke<ModInfo>('import_mod', { profileId, path });
}

export async function removeModThroughRust(profileId: string, modId: string): Promise<void> {
  if (!isTauri()) return;
  await invoke('remove_mod', { profileId, modId });
}

export async function checkBuiltinModUpdate(): Promise<BuiltinUpdateInfo | null> {
  if (!isTauri()) return null;
  return invoke<BuiltinUpdateInfo>('check_builtin_mod_update');
}

export async function updateBuiltinMod(): Promise<BuiltinUpdateInfo | null> {
  if (!isTauri()) return null;
  return invoke<BuiltinUpdateInfo>('update_builtin_mod');
}

export async function listenForBuiltinModUpdate(
  handler: (info: BuiltinUpdateInfo) => void
): Promise<UnlistenFn | null> {
  if (!isTauri()) return null;
  return listen<BuiltinUpdateInfo>('builtin-mod-updated', (event) => handler(event.payload));
}

export async function setModEnabledThroughRust(profileId: string, modId: string, enabled: boolean): Promise<ModInfo | null> {
  if (!isTauri()) return null;
  return invoke<ModInfo>('set_mod_enabled', { profileId, modId, enabled });
}

export async function loginWithMicrosoft(): Promise<AuthenticatedUser> {
  if (!isTauri()) {
    throw new Error('Logowanie Microsoft jest dostępne po uruchomieniu aplikacji Tauri.');
  }

  return invoke<AuthenticatedUser>('login_with_microsoft');
}

export async function listenForDeviceCode(
  handler: (info: DeviceCodeInfo) => void
): Promise<UnlistenFn | null> {
  if (!isTauri()) return null;
  return listen<DeviceCodeInfo>('auth-device-code', (event) => handler(event.payload));
}

export async function listenForLaunchProgress(
  handler: (progress: LaunchProgress) => void
): Promise<UnlistenFn | null> {
  if (!isTauri()) return null;
  return listen<LaunchProgress>('launch-progress', (event) => handler(event.payload));
}

export async function listenForLaunchLog(
  handler: (log: LaunchLog) => void
): Promise<UnlistenFn | null> {
  if (!isTauri()) return null;
  return listen<LaunchLog>('launch-log', (event) => handler(event.payload));
}

export async function listenForLaunchExit(
  handler: (exit: LaunchExit) => void
): Promise<UnlistenFn | null> {
  if (!isTauri()) return null;
  return listen<LaunchExit>('launch-exit', (event) => handler(event.payload));
}

export async function logoutMicrosoft(): Promise<void> {
  if (isTauri()) {
    await invoke('logout_microsoft');
  }
}

export async function restoreMicrosoftSession(): Promise<AuthenticatedUser | null> {
  if (!isTauri()) return null;
  return invoke<AuthenticatedUser | null>('restore_microsoft_session');
}

export async function loadMinecraftVersions(): Promise<string[] | null> {
  if (!isTauri()) return null;
  return invoke<string[]>('get_minecraft_versions');
}

export async function searchModrinth(query: string, gameVersion: string, loader: string): Promise<ModrinthProject[]> {
  if (isTauri()) {
    return invoke<ModrinthProject[]>('search_modrinth', { query, gameVersion, loader });
  }

  const facets = [['project_type:mod']];
  if (gameVersion.trim()) facets.push([`versions:${gameVersion.trim()}`]);
  if (loader.trim() && loader.trim().toLowerCase() !== 'vanilla') facets.push([`categories:${loader.trim().toLowerCase()}`]);
  const params = new URLSearchParams({ query, limit: '20', facets: JSON.stringify(facets) });
  const response = await fetch(`https://api.modrinth.com/v2/search?${params.toString()}`);
  if (!response.ok) throw new Error(`Modrinth zwrócił błąd HTTP ${response.status}.`);
  const payload = await response.json() as { hits?: Array<Record<string, unknown>> };
  return (payload.hits ?? []).map((hit) => ({
    projectId: String(hit.project_id ?? ''),
    slug: String(hit.slug ?? ''),
    title: String(hit.title ?? hit.slug ?? 'Mod'),
    description: String(hit.description ?? ''),
    iconUrl: typeof hit.icon_url === 'string' ? hit.icon_url : null,
    downloads: Number(hit.downloads ?? 0),
    latestVersion: typeof hit.latest_version === 'string' ? hit.latest_version : null
  })).filter((project) => project.projectId);
}

export async function installModrinthMod(profileId: string, project: ModrinthProject, gameVersion: string, loader: string): Promise<ModInfo> {
  if (!isTauri()) {
    throw new Error('Pobieranie modów z Modrinth jest dostępne w aplikacji desktopowej.');
  }

  return invoke<ModInfo>('install_modrinth_mod', {
    profileId,
    projectId: project.projectId,
    projectName: project.title,
    gameVersion,
    loader
  });
}
<<<<<<< Updated upstream
=======

export interface ServerStatus {
  online: boolean;
  playersOnline: number;
  playersMax: number;
  version: string;
  motd: string;
  favicon: string | null;
  latencyMs: number;
  error: string | null;
}

/** Live Server List Ping (players, latency, MOTD, favicon). */
export async function fetchServerStatus(address: string): Promise<ServerStatus> {
  if (isTauri()) return invoke<ServerStatus>('server_status', { address });
  return { online: true, playersOnline: 42, playersMax: 100, version: 'Podgląd', motd: 'Tryb przeglądarkowy — status przykładowy', favicon: null, latencyMs: 35, error: null };
}

// ---- Skins & capes (Minecraft Services API) ----------------------------------

export interface Cape {
  id: string;
  alias: string;
  url: string;
  active: boolean;
}

export interface Cosmetics {
  username: string;
  skinUrl: string | null;
  skinVariant: 'CLASSIC' | 'SLIM' | string;
  capes: Cape[];
}

export async function getCosmetics(): Promise<Cosmetics> {
  if (!isTauri()) return { username: 'Gracz', skinUrl: null, skinVariant: 'CLASSIC', capes: [] };
  return invoke<Cosmetics>('get_cosmetics');
}

export async function chooseSkinFile(): Promise<string | null> {
  if (!isTauri()) return null;
  const selected = await open({ multiple: false, directory: false, filters: [{ name: 'Skin Minecraft (PNG 64×64)', extensions: ['png'] }] });
  return typeof selected === 'string' ? selected : null;
}

export async function uploadSkin(path: string, variant: 'classic' | 'slim'): Promise<Cosmetics> {
  return invoke<Cosmetics>('upload_skin', { path, variant });
}

export async function setCape(capeId: string | null): Promise<Cosmetics> {
  return invoke<Cosmetics>('set_cape', { capeId });
}

// ---- Screenshots ---------------------------------------------------------------

export interface Screenshot {
  path: string;
  fileName: string;
  profileId: string;
  profileName: string;
  takenAt: number;
  size: number;
}

export async function listScreenshots(): Promise<Screenshot[]> {
  if (!isTauri()) return [];
  return invoke<Screenshot[]>('list_screenshots');
}

/** URL the webview can load for a screenshot on disk (asset protocol, scoped to screenshot folders). */
export function screenshotUrl(path: string): string {
  return isTauri() ? convertFileSrc(path) : '';
}

export async function revealScreenshot(profileId: string, path?: string): Promise<void> {
  if (isTauri()) await invoke('reveal_screenshot', { path: path ?? null, profileId });
}

// ---- Modpacks (.mrpack) --------------------------------------------------------

export interface ModpackHit {
  projectId: string;
  title: string;
  description: string;
  iconUrl: string | null;
  downloads: number;
  versions: string[];
  categories: string[];
}

export interface ModpackProgress {
  label: string;
  detail: string;
  progress: number;
  done: boolean;
}

export async function searchModpacks(query: string): Promise<ModpackHit[]> {
  if (!isTauri()) return [];
  return invoke<ModpackHit[]>('search_modpacks', { query });
}

export async function installModpack(projectId: string): Promise<Profile> {
  return invoke<Profile>('install_modpack', { projectId });
}

export async function chooseModpackFile(): Promise<string | null> {
  if (!isTauri()) return null;
  const selected = await open({ multiple: false, directory: false, filters: [{ name: 'Modpack Modrinth', extensions: ['mrpack'] }] });
  return typeof selected === 'string' ? selected : null;
}

export async function importModpackFile(path: string): Promise<Profile> {
  return invoke<Profile>('import_modpack_file', { path });
}

export async function listenForModpackProgress(handler: (progress: ModpackProgress) => void): Promise<UnlistenFn | null> {
  if (!isTauri()) return null;
  return listen<ModpackProgress>('modpack-progress', (event) => handler(event.payload));
}
>>>>>>> Stashed changes
