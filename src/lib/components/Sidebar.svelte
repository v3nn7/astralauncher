<script lang="ts">
  import Avatar from './Avatar.svelte';
  import Icon from './Icon.svelte';
  import type { View } from '../types';

  export let activeView: View;
  export let username: string;
  export let skinUrl: string | null = null;
  export let onNavigate: (view: View) => void = () => undefined;
  export let onQuit: () => void = () => undefined;

  const navigation: { id: View; label: string; icon: string }[] = [
    { id: 'home', label: 'Start', icon: 'home' },
    { id: 'profiles', label: 'Wersje i profile', icon: 'layers' },
    { id: 'mods', label: 'Mody', icon: 'package' },
    { id: 'servers', label: 'Serwery', icon: 'server' },
    { id: 'settings', label: 'Ustawienia', icon: 'settings' }
  ];
</script>

<aside class="sidebar">
  <div class="brand">
    <div class="brand-mark"><span></span><span></span><span></span></div>
    <div>
      <strong>Astra</strong>
      <small>LAUNCHER</small>
    </div>
  </div>

  <div class="profile-chip">
    <Avatar username={username} skinUrl={skinUrl} size="small" />
    <div class="profile-copy">
      <span>Grasz jako</span>
      <strong>{username}</strong>
    </div>
    <span class="online-dot"></span>
  </div>

  <div class="nav-label">NAWIGACJA</div>
  <nav class="nav-list" aria-label="Główna nawigacja">
    {#each navigation as item}
      <button class:active={activeView === item.id} class="nav-button" on:click={() => onNavigate(item.id)}>
        <span class="nav-icon"><Icon name={item.icon} size={18} /></span>
        <span>{item.label}</span>
        {#if item.id === 'mods'}<span class="nav-count">4</span>{/if}
        {#if activeView === item.id}<span class="active-line"></span>{/if}
      </button>
    {/each}
  </nav>

  <div class="sidebar-spacer"></div>

  <div class="tip-card">
    <div class="tip-icon"><Icon name="sparkles" size={17} /></div>
    <strong>Mała wskazówka</strong>
    <p>Dodaj mody przeciągając pliki .jar do swojego profilu.</p>
  </div>

  <button class="quit-button" on:click={onQuit}>
    <Icon name="log-out" size={17} />
    <span>Wyjdź z launchera</span>
  </button>

  <div class="sidebar-version">ASTRA v0.1.0 <span>•</span> BETA</div>
</aside>

<style>
  .sidebar {
    position: relative;
    z-index: 3;
    display: flex;
    flex-direction: column;
    width: 252px;
    min-height: 100vh;
    padding: 30px 17px 22px;
    border-right: 1px solid var(--line);
    background: rgba(11, 13, 25, 0.9);
    backdrop-filter: blur(22px);
  }

  .brand { display: flex; align-items: center; gap: 11px; padding: 0 14px 30px; }
  .brand-mark { position: relative; display: grid; grid-template-columns: repeat(3, 5px); align-items: end; gap: 3px; width: 24px; height: 25px; padding: 3px; border: 1px solid rgba(255, 255, 255, 0.24); border-radius: 7px; background: linear-gradient(145deg, rgba(155, 140, 255, 0.9), rgba(84, 224, 187, 0.66)); box-shadow: 0 6px 20px rgba(155, 140, 255, 0.2); transform: rotate(45deg); }
  .brand-mark span { display: block; width: 5px; border-radius: 2px; background: #fff; transform: rotate(-45deg); }
  .brand-mark span:nth-child(1) { height: 8px; }
  .brand-mark span:nth-child(2) { height: 13px; }
  .brand-mark span:nth-child(3) { height: 17px; }
  .brand strong { display: block; color: #fff; font-size: 19px; letter-spacing: -0.03em; line-height: 1; }
  .brand small { display: block; margin-top: 4px; color: #757992; font-size: 8px; font-weight: 800; letter-spacing: 0.26em; }

  .profile-chip { display: flex; align-items: center; gap: 9px; margin: 0 3px 33px; padding: 9px 10px; border: 1px solid var(--line); border-radius: 13px; background: rgba(255, 255, 255, 0.035); }
  .profile-copy { min-width: 0; flex: 1; }
  .profile-copy span { display: block; margin-bottom: 2px; color: #707590; font-size: 10px; }
  .profile-copy strong { display: block; overflow: hidden; color: #e6e6f1; font-size: 13px; text-overflow: ellipsis; white-space: nowrap; }
  .online-dot { width: 7px; height: 7px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 0 4px rgba(84, 224, 187, 0.1), 0 0 14px rgba(84, 224, 187, 0.6); }

  .nav-label { padding: 0 14px 11px; color: #686d87; font-size: 9px; font-weight: 800; letter-spacing: 0.16em; }
  .nav-list { display: flex; flex-direction: column; gap: 4px; }
  .nav-button { position: relative; display: flex; align-items: center; gap: 12px; min-height: 45px; width: 100%; padding: 0 13px; overflow: hidden; border: 0; border-radius: 11px; color: #8b8fa9; background: transparent; font-size: 12px; text-align: left; transition: 180ms ease; }
  .nav-button:hover { color: #d9d9e6; background: rgba(255, 255, 255, 0.045); }
  .nav-button.active { color: #fff; background: linear-gradient(90deg, rgba(155, 140, 255, 0.17), rgba(155, 140, 255, 0.04)); }
  .nav-icon { display: grid; place-items: center; width: 22px; color: #707590; }
  .nav-button.active .nav-icon { color: var(--purple-bright); }
  .nav-count { display: grid; place-items: center; width: 19px; height: 19px; margin-left: auto; border-radius: 6px; color: #a9a1ff; background: rgba(155, 140, 255, 0.14); font-size: 10px; }
  .active-line { position: absolute; right: 0; width: 3px; height: 20px; border-radius: 3px 0 0 3px; background: var(--purple-bright); box-shadow: 0 0 15px rgba(155, 140, 255, 0.75); }
  .sidebar-spacer { flex: 1; min-height: 36px; }

  .tip-card { margin: 0 3px 16px; padding: 13px 13px 12px; border: 1px solid rgba(155, 140, 255, 0.16); border-radius: 13px; background: linear-gradient(145deg, rgba(155, 140, 255, 0.12), rgba(155, 140, 255, 0.035)); }
  .tip-icon { display: grid; place-items: center; width: 28px; height: 28px; margin-bottom: 10px; border-radius: 9px; color: #c9c1ff; background: rgba(155, 140, 255, 0.16); }
  .tip-card strong { display: block; color: #d7d2ff; font-size: 11px; }
  .tip-card p { margin: 5px 0 0; color: #8386a2; font-size: 10px; line-height: 1.5; }
  .quit-button { display: flex; align-items: center; gap: 11px; width: 100%; min-height: 41px; padding: 0 14px; border: 0; border-radius: 10px; color: #81859f; background: transparent; font-size: 11px; text-align: left; transition: 180ms ease; }
  .quit-button:hover { color: #ff9aa9; background: rgba(255, 113, 134, 0.08); }
  .sidebar-version { margin: 18px 14px 0; color: #555a72; font-size: 8px; font-weight: 700; letter-spacing: 0.12em; }
  .sidebar-version span { margin: 0 4px; color: #393e57; }

  @media (max-width: 800px) {
    .sidebar { width: 78px; padding-inline: 10px; }
    .brand { justify-content: center; padding-inline: 0; }
    .brand > div:last-child, .profile-copy, .online-dot, .nav-label, .nav-button > span:not(.nav-icon), .tip-card, .quit-button span, .sidebar-version { display: none; }
    .profile-chip { justify-content: center; margin-inline: 0; padding: 8px; }
    .nav-button { justify-content: center; padding-inline: 0; }
    .active-line { display: block !important; }
  }
</style>
