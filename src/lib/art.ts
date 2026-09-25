import type { ModLoader, Profile } from './types';
import fabricIcon from '../assets/profile-fabric.webp';
import forgeIcon from '../assets/profile-forge.webp';
import neoforgeIcon from '../assets/profile-neoforge.webp';
import vanillaIcon from '../assets/profile-vanilla.webp';
import card1 from '../assets/card-bg-1.webp';
import card2 from '../assets/card-bg-2.webp';
import card3 from '../assets/card-bg-3.webp';
import card4 from '../assets/card-bg-4.webp';
import card5 from '../assets/card-bg-5.webp';
import card6 from '../assets/card-bg-6.webp';

const loaderIcons: Record<ModLoader, string> = {
  Fabric: fabricIcon,
  Forge: forgeIcon,
  NeoForge: neoforgeIcon,
  Vanilla: vanillaIcon
};

/** Village, Nether, ocean, taiga, desert, End. */
export const cardBackgrounds = [card1, card2, card3, card4, card5, card6];

export function loaderIcon(loader: ModLoader): string {
  return loaderIcons[loader] ?? vanillaIcon;
}

/** Stable background per profile, derived from its id so it never changes between launches. */
export function profileBackground(profile: Pick<Profile, 'id'>): string {
  let hash = 0;
  for (const char of profile.id) hash = (hash * 31 + char.charCodeAt(0)) >>> 0;
  return cardBackgrounds[hash % cardBackgrounds.length];
}
