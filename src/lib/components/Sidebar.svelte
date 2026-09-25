<script lang="ts">
  import Icon from './Icon.svelte';
  import type { View } from '../types';

  export let activeView: View;
  export let username: string;
  export let skinUrl: string | null = null;
  export let authenticated = false;
  export let isLaunching = false;
  export let authBusy = false;
  export let modCount = 0;
  export let onNavigate: (view: View) => void = () => undefined;
  export let onLaunch: () => void = () => undefined;
  export let onLogin: () => void = () => undefined;
  export let onQuit: () => void = () => undefined;

  // Kept for API compatibility with App.svelte.
  $: void username, void skinUrl;

  const navigation: { id: View; label: string; icon: string }[] = [
    { id: 'home', label: 'Start', icon: 'home' },
    { id: 'profiles', label: 'Profile', icon: 'layers' },
    { id: 'mods', label: 'Mody', icon: 'package' },
    { id: 'servers', label: 'Serwery', icon: 'server' }
  ];

  $: busy = isLaunching || (!authenticated && authBusy);
</script>

<aside class="rail">
  <nav class="rail-nav" aria-label="Główna nawigacja">
    {#each navigation as item, index}
      <button class:active={activeView === item.id} class="rail-button" style={`--i: ${index}`} on:click={() => onNavigate(item.id)} aria-label={item.label}>
        <Icon name={item.icon} size={21} />
        {#if item.id === 'mods' && modCount > 0}<span class="rail-badge">{modCount}</span>{/if}
        <span class="rail-tooltip">{item.label}</span>
      </button>
    {/each}
  </nav>

  <div class="rail-spacer"></div>

  <button class="rail-button" aria-label="Powiadomienia"><Icon name="bell" size={20} /><span class="rail-tooltip">Powiadomienia</span></button>
  <button class:active={activeView === 'settings'} class="rail-button" on:click={() => onNavigate('settings')} aria-label="Ustawienia"><Icon name="settings" size={20} /><span class="rail-tooltip">Ustawienia</span></button>
  <button class="rail-button quit" on:click={onQuit} aria-label="Wyjdź"><Icon name="log-out" size={19} /><span class="rail-tooltip">Wyjdź</span></button>

  <button class:busy class="rail-play" on:click={authenticated ? onLaunch : onLogin} disabled={busy} aria-label={authenticated ? 'Graj' : 'Zaloguj się'}>
    <Icon name={busy ? 'refresh' : authenticated ? 'play' : 'link'} size={20} strokeWidth={2.4} />
    <span class="rail-tooltip">{isLaunching ? 'Uruchamianie…' : authenticated ? 'Graj teraz' : 'Zaloguj się'}</span>
  </button>
</aside>

<style>
  .rail { position: relative; z-index: 5; display: flex; flex-direction: column; align-items: center; gap: 8px; width: 84px; min-height: 100vh; padding: 16px 0 18px; border-right: 1px solid var(--line); background: #0d0e0f; }
  .rail-nav { display: flex; flex-direction: column; gap: 10px; }
  .rail-spacer { flex: 1; }
  .rail-button { position: relative; display: grid; place-items: center; width: 46px; height: 46px; border: 0; border-radius: 12px; color: #8b9094; background: transparent; transition: color 160ms ease, background 160ms ease, transform 200ms cubic-bezier(.3,1.6,.5,1); animation: rail-in 420ms cubic-bezier(.2,.9,.3,1.2) both; animation-delay: calc(var(--i, 4) * 55ms); }
  .rail-button:hover { color: #fff; background: rgba(255, 255, 255, 0.06); transform: scale(1.07); }
  .rail-button:active { transform: scale(0.94); }
  .rail-button.active { color: var(--accent-bright); background: rgba(232, 121, 32, 0.14); box-shadow: inset 0 0 0 1px rgba(232, 121, 32, 0.28); }
  .rail-button.active::before { position: absolute; left: -19px; width: 4px; height: 24px; border-radius: 0 4px 4px 0; background: var(--accent-bright); box-shadow: 0 0 12px var(--accent); content: ''; animation: bar-in 260ms ease both; }
  .rail-button.quit:hover { color: #ff9aa9; background: rgba(199, 127, 135, 0.1); }
  .rail-badge { position: absolute; top: 5px; right: 4px; display: grid; place-items: center; min-width: 16px; height: 16px; padding: 0 4px; border-radius: 8px; color: #fff; background: var(--accent); font-size: 9px; font-weight: 800; }
  .rail-tooltip { position: absolute; left: calc(100% + 14px); padding: 6px 10px; border: 1px solid var(--line); border-radius: 8px; color: #eceeef; background: #1c1f21; font-size: 11px; font-weight: 650; white-space: nowrap; opacity: 0; pointer-events: none; transform: translateX(-6px); transition: 150ms ease; box-shadow: 0 10px 24px rgba(0, 0, 0, 0.4); }
  .rail-button:hover .rail-tooltip, .rail-play:hover .rail-tooltip { opacity: 1; transform: translateX(0); }
  .rail-play { position: relative; display: grid; place-items: center; width: 46px; height: 46px; margin-top: 6px; border: 2px solid #5ee27f; border-radius: 10px; color: #fff; background: linear-gradient(180deg, #2fcf5a, #1c9b3f); box-shadow: 0 4px 0 #11692a, 0 0 18px rgba(47, 207, 90, 0.35); transition: transform 140ms ease, box-shadow 140ms ease; animation: play-pulse 2.6s ease-in-out infinite; }
  .rail-play:hover:not(:disabled) { transform: translateY(-2px); box-shadow: 0 6px 0 #11692a, 0 0 26px rgba(47, 207, 90, 0.55); }
  .rail-play:active:not(:disabled) { transform: translateY(3px); box-shadow: 0 1px 0 #11692a; }
  .rail-play:disabled { cursor: wait; animation: none; opacity: 0.75; }
  .rail-play.busy :global(svg) { animation: spin 900ms linear infinite; }
  @keyframes spin { to { transform: rotate(360deg); } }
  @keyframes rail-in { from { opacity: 0; transform: translateX(-14px); } to { opacity: 1; transform: none; } }
  @keyframes bar-in { from { height: 0; } }
  @keyframes play-pulse { 50% { box-shadow: 0 4px 0 #11692a, 0 0 28px rgba(47, 207, 90, 0.6); } }
</style>
