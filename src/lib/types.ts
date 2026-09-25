export type View = 'home' | 'profiles' | 'mods' | 'servers' | 'settings';

export type ModLoader = 'Fabric' | 'Forge' | 'NeoForge' | 'Vanilla';

export interface ModInfo {
  id: string;
  name: string;
  version: string;
  source: string;
  enabled: boolean;
  path?: string | null;
}

export interface ModrinthProject {
  projectId: string;
  slug: string;
  title: string;
  description: string;
  iconUrl: string | null;
  downloads: number;
  latestVersion: string | null;
}

export interface ServerInfo {
  id: string;
  name: string;
  address: string;
  description: string;
  color: string;
  featured: boolean;
}

export const pinnedServers: ServerInfo[] = [
  {
    id: 'mysticube',
    name: 'Mysticube',
    address: 'mysticube.pl',
    description: 'Polecany serwer społeczności Astra.',
    color: '#e87920',
    featured: true
  }
];

export interface Profile {
  id: string;
  name: string;
  version: string;
  loader: ModLoader;
  lastPlayed: string;
  color: string;
  mods: ModInfo[];
}

export interface Preferences {
  closeToTray: boolean;
  autoUpdate: boolean;
  animations: boolean;
  javaPath: string;
  memory: number;
}

export interface LauncherState {
  username: string;
  uuid: string;
  skinUrl: string | null;
  authenticated: boolean;
  accountId: string | null;
  activeProfileId: string;
  profiles: Profile[];
  preferences: Preferences;
}

export interface CreateProfileInput {
  name: string;
  version: string;
  loader: ModLoader;
  color: string;
}

export interface AddModInput {
  name: string;
  version: string;
  source: string;
  path?: string | null;
}

export interface LaunchResult {
  status: string;
  message: string;
}

export interface LaunchProgress {
  phase: string;
  label: string;
  progress: number;
  detail: string;
  status: 'running' | 'success' | 'error';
}

export interface LaunchLog {
  level: 'info' | 'stdout' | 'stderr' | 'error';
  message: string;
}

export interface LaunchExit {
  success: boolean;
  code: number | null;
  logPath: string;
}

export interface AuthenticatedUser {
  username: string;
  uuid: string;
  skinUrl: string | null;
}

export interface DeviceCodeInfo {
  user_code: string;
  verification_uri: string;
  full_verification_uri?: string | null;
}

export interface BuiltinUpdateInfo {
  currentVersion: string;
  latestVersion: string;
  updateAvailable: boolean;
  source: string;
  tag: string | null;
  downloadUrl: string | null;
  notes: string | null;
  size: number | null;
}

export const initialState: LauncherState = {
  username: 'Gracz',
  uuid: '',
  skinUrl: null,
  authenticated: false,
  accountId: null,
  activeProfileId: 'survival',
  profiles: [
    {
      id: 'survival',
      name: 'Survival+ Essentials',
      version: '1.21.11',
      loader: 'Fabric',
      lastPlayed: 'Dzisiaj, 18:42',
      color: '#a8a4b1',
      mods: [
        { id: 'sodium', name: 'Sodium', version: '0.6.5', source: 'Modrinth', enabled: true },
        { id: 'lithium', name: 'Lithium', version: '0.14.7', source: 'Modrinth', enabled: true },
        { id: 'iris', name: 'Iris Shaders', version: '1.8.8', source: 'Modrinth', enabled: true },
        { id: 'zoomify', name: 'Zoomify', version: '2.14.0', source: 'Modrinth', enabled: false }
      ]
    },
    {
      id: 'vanilla',
      name: 'Czysty Vanilla',
      version: '1.21.1',
      loader: 'Vanilla',
      lastPlayed: 'Wczoraj, 21:10',
      color: '#95a898',
      mods: []
    },
    {
      id: 'create',
      name: 'Create: Astral',
      version: '1.20.6',
      loader: 'Forge',
      lastPlayed: '12 wrz 2026',
      color: '#ad997d',
      mods: [
        { id: 'create', name: 'Create', version: '0.5.1', source: 'CurseForge', enabled: true },
        { id: 'jei', name: 'Just Enough Items', version: '15.20.0', source: 'CurseForge', enabled: true }
      ]
    }
  ],
  preferences: {
    closeToTray: true,
    autoUpdate: true,
    animations: true,
    javaPath: 'Automatycznie wykrywana Java 21',
    memory: 6144
  }
};

export function cloneInitialState(): LauncherState {
  return JSON.parse(JSON.stringify(initialState)) as LauncherState;
}
