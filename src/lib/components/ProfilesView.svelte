<script lang="ts">
  import Icon from './Icon.svelte';
  import SelectMenu from './SelectMenu.svelte';
  import type { CreateProfileInput, ModLoader, Profile } from '../types';

  export let profiles: Profile[];
  export let activeProfileId: string;
  export let onSelectProfile: (id: string) => void = () => undefined;
  export let onCreateProfile: (input: CreateProfileInput) => void = () => undefined;
  export let onDeleteProfile: (id: string) => void = () => undefined;
  export let versions: string[] = ['1.21.11', '1.21.10', '1.21.9', '1.21.1', '1.20.6', '1.20.1', '1.19.4'];

  let showCreate = false;
  let name = '';
  let version = '1.21.11';
  let loader: ModLoader = 'Fabric';
  let color = '#9b8cff';

  const loaders: ModLoader[] = ['Fabric', 'Forge', 'NeoForge', 'Vanilla'];
  const colors = ['#9b8cff', '#54e0bb', '#ffad68', '#ef7490', '#6fa8ff'];

  function openCreate() {
    name = '';
    version = '1.21.11';
    loader = 'Fabric';
    color = '#9b8cff';
    showCreate = true;
  }

  function createProfile() {
    const trimmedName = name.trim();
    if (!trimmedName) return;
    onCreateProfile({ name: trimmedName, version, loader, color });
    showCreate = false;
  }
</script>

<div class="profiles-view page-enter">
  <div class="view-heading">
    <div>
      <span class="section-kicker">KONFIGURACJA GRY</span>
      <h1>Wersje i profile</h1>
      <p>Twórz osobne światy z własną wersją Minecrafta, loaderem i zestawem modów.</p>
    </div>
    <button class="primary-button" on:click={openCreate}><Icon name="plus" size={16} /> Nowy profil</button>
  </div>

  <div class="profile-overview">
    <div class="overview-icon"><Icon name="layers" size={21} /></div>
    <div><strong>{profiles.length} zapisane profile</strong><span>Każdy profil ma osobny katalog gry i konfigurację modów.</span></div>
    <div class="overview-spacer"></div>
    <div class="overview-stat"><strong>{profiles.reduce((total, profile) => total + profile.mods.length, 0)}</strong><span>modów łącznie</span></div>
    <div class="overview-stat"><strong>{new Set(profiles.map((profile) => profile.version)).size}</strong><span>wersje</span></div>
  </div>

  <div class="profile-grid">
    {#each profiles as profile}
      <article class:active={profile.id === activeProfileId} class="profile-card">
        <div class="profile-card-accent" style={`--accent: ${profile.color}`}></div>
        <div class="profile-card-top">
          <span class="profile-type" style={`--accent: ${profile.color}`}><Icon name={profile.loader === 'Vanilla' ? 'gamepad' : 'layers'} size={15} /> {profile.loader}</span>
          {#if profile.id === activeProfileId}<span class="active-pill"><span></span> AKTYWNY</span>{/if}
        </div>
        <h2>{profile.name}</h2>
        <div class="profile-version"><Icon name="server" size={14} /><strong>{profile.version}</strong><span>•</span><span>{profile.mods.filter((mod) => mod.enabled).length} aktywnych modów</span></div>
        <div class="profile-card-footer"><span>Ostatnio: {profile.lastPlayed}</span><span class="profile-color-dot" style={`--accent: ${profile.color}`}></span></div>
        <div class="profile-card-actions">
          <button class="use-button" on:click={() => onSelectProfile(profile.id)}>{profile.id === activeProfileId ? 'Wybrany profil' : 'Wybierz profil'} <Icon name="chevron-right" size={14} /></button>
          {#if profiles.length > 1}
            <button class="icon-button danger" aria-label={`Usuń ${profile.name}`} on:click={() => onDeleteProfile(profile.id)}><Icon name="trash" size={15} /></button>
          {/if}
        </div>
      </article>
    {/each}

    <button class="create-card" on:click={openCreate}><span><Icon name="plus" size={22} /></span><strong>Dodaj własny profil</strong><small>Wersja, loader i mody w jednym miejscu</small></button>
  </div>

  {#if showCreate}
    <div class="modal-backdrop" role="presentation" on:click={(event) => event.currentTarget === event.target && (showCreate = false)}>
      <form class="modal" on:submit|preventDefault={createProfile}>
        <div class="modal-heading"><div><span class="section-kicker">NOWA KONFIGURACJA</span><h2>Utwórz profil</h2></div><button type="button" class="icon-button" on:click={() => (showCreate = false)} aria-label="Zamknij"><Icon name="x" size={17} /></button></div>
        <label>Nazwa profilu<input bind:value={name} placeholder="np. Skyblock z przyjaciółmi" /></label>
        <div class="form-row"><label>Wersja<SelectMenu value={version} options={versions} ariaLabel="Wersja Minecraft" onChange={(next) => (version = next)} /></label><label>Loader<SelectMenu value={loader} options={loaders} ariaLabel="Loader Minecraft" onChange={(next) => (loader = next as ModLoader)} /></label></div>
        <div class="color-label">Kolor profilu</div><div class="color-picker">{#each colors as item}<button type="button" class:selected={color === item} style={`--accent: ${item}`} on:click={() => (color = item)} aria-label={`Wybierz kolor ${item}`}><span></span></button>{/each}</div>
        <div class="modal-actions"><button type="button" class="secondary-button" on:click={() => (showCreate = false)}>Anuluj</button><button type="submit" class="primary-button" disabled={!name.trim()}><Icon name="plus" size={15} /> Utwórz profil</button></div>
      </form>
    </div>
  {/if}
</div>

<style>
  .profiles-view { display: flex; flex-direction: column; gap: 21px; }
  .page-enter { animation: page-enter 360ms ease both; }
  @keyframes page-enter { from { opacity: 0; transform: translateY(7px); } to { opacity: 1; transform: translateY(0); } }
  .view-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; }
  .section-kicker { color: #686d87; font-size: 8px; font-weight: 800; letter-spacing: 0.17em; }
  h1 { margin: 7px 0 7px; color: #f3f2fb; font-size: 29px; letter-spacing: -0.055em; }
  .view-heading p { margin: 0; color: #81859f; font-size: 11px; }
  .primary-button, .secondary-button { display: inline-flex; align-items: center; justify-content: center; gap: 8px; height: 39px; padding: 0 15px; border-radius: 10px; font-size: 11px; font-weight: 750; transition: 180ms ease; }
  .primary-button { border: 1px solid rgba(183, 170, 255, 0.35); color: #fff; background: linear-gradient(105deg, #9b8cff, #7061d5); box-shadow: 0 8px 21px rgba(111, 95, 214, 0.2); }
  .primary-button:hover:not(:disabled) { filter: brightness(1.08); transform: translateY(-1px); }
  .primary-button:disabled { cursor: not-allowed; opacity: 0.45; }
  .secondary-button { border: 1px solid var(--line); color: #a9adc3; background: rgba(255, 255, 255, 0.04); }
  .secondary-button:hover { color: #fff; background: rgba(255, 255, 255, 0.08); }
  .profile-overview { display: flex; align-items: center; gap: 13px; padding: 16px 18px; border: 1px solid rgba(155, 140, 255, 0.15); border-radius: 15px; background: linear-gradient(95deg, rgba(155, 140, 255, 0.1), rgba(255, 255, 255, 0.018)); }
  .overview-icon { display: grid; place-items: center; width: 41px; height: 41px; border-radius: 12px; color: var(--purple-bright); background: rgba(155, 140, 255, 0.13); }
  .profile-overview strong, .profile-overview span { display: block; }
  .profile-overview strong { margin-bottom: 4px; color: #dddaf5; font-size: 12px; }
  .profile-overview > div:nth-child(2) span { color: #777b96; font-size: 10px; }
  .overview-spacer { flex: 1; }
  .overview-stat { padding-left: 24px; border-left: 1px solid var(--line); text-align: right; }
  .overview-stat strong { color: #d8d7e6; font-size: 17px; }
  .overview-stat span { margin-top: 3px; color: #777b96; font-size: 9px; }
  .profile-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 13px; }
  .profile-card, .create-card { position: relative; min-height: 190px; overflow: hidden; padding: 17px; border: 1px solid var(--line); border-radius: 16px; background: rgba(18, 20, 34, 0.7); }
  .profile-card.active { border-color: rgba(155, 140, 255, 0.37); box-shadow: inset 0 0 0 1px rgba(155, 140, 255, 0.05); }
  .profile-card-accent { position: absolute; top: 0; left: 0; width: 100%; height: 2px; background: var(--accent); box-shadow: 0 0 16px var(--accent); }
  .profile-card-top { display: flex; align-items: center; justify-content: space-between; }
  .profile-type { display: inline-flex; align-items: center; gap: 6px; color: var(--accent); font-size: 10px; font-weight: 750; }
  .active-pill { display: inline-flex; align-items: center; gap: 5px; color: #91e7cf; font-size: 7px; font-weight: 800; letter-spacing: 0.1em; }
  .active-pill span { width: 5px; height: 5px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 7px var(--mint); }
  .profile-card h2 { margin: 17px 0 10px; overflow: hidden; color: #e4e4ef; font-size: 15px; font-weight: 650; text-overflow: ellipsis; white-space: nowrap; }
  .profile-version { display: flex; align-items: center; gap: 7px; color: #8589a3; font-size: 10px; }
  .profile-version strong { color: #c9c9db; font-size: 10px; }
  .profile-card-footer { display: flex; align-items: center; justify-content: space-between; margin-top: 20px; color: #62677f; font-size: 9px; }
  .profile-color-dot { width: 7px; height: 7px; border-radius: 50%; background: var(--accent); box-shadow: 0 0 8px var(--accent); }
  .profile-card-actions { display: flex; gap: 7px; margin-top: 13px; }
  .use-button, .icon-button { display: inline-flex; align-items: center; justify-content: center; border: 1px solid var(--line); border-radius: 8px; color: #a5a8be; background: rgba(255, 255, 255, 0.035); font-size: 9px; transition: 180ms ease; }
  .use-button { flex: 1; gap: 5px; height: 29px; }
  .use-button:hover { border-color: rgba(155, 140, 255, 0.35); color: #d7d2ff; background: rgba(155, 140, 255, 0.1); }
  .icon-button { width: 30px; height: 29px; padding: 0; }
  .icon-button:hover { color: #fff; background: rgba(255, 255, 255, 0.09); }
  .icon-button.danger:hover { color: var(--danger); border-color: rgba(255, 113, 134, 0.25); background: rgba(255, 113, 134, 0.08); }
  .create-card { display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 190px; border-style: dashed; color: #8589a3; background: rgba(255, 255, 255, 0.012); text-align: center; transition: 180ms ease; }
  .create-card:hover { border-color: rgba(155, 140, 255, 0.4); color: #ddd9ff; background: rgba(155, 140, 255, 0.05); }
  .create-card > span { display: grid; place-items: center; width: 39px; height: 39px; margin-bottom: 11px; border-radius: 12px; color: #a59dff; background: rgba(155, 140, 255, 0.12); }
  .create-card strong { font-size: 12px; }
  .create-card small { margin-top: 6px; color: #646981; font-size: 9px; }
  .modal-backdrop { position: fixed; z-index: 20; inset: 0; display: grid; place-items: center; padding: 20px; background: rgba(4, 5, 11, 0.72); backdrop-filter: blur(10px); }
  .modal { width: min(430px, 100%); padding: 23px; border: 1px solid rgba(255, 255, 255, 0.12); border-radius: 18px; background: #17182a; box-shadow: 0 25px 90px rgba(0, 0, 0, 0.5); }
  .modal-heading { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 22px; }
  .modal-heading h2 { margin-top: 6px; color: #f3f1ff; font-size: 20px; }
  .modal label, .color-label { display: block; margin-bottom: 14px; color: #9a9db5; font-size: 10px; }
  .modal input { display: block; width: 100%; height: 39px; margin-top: 7px; padding: 0 11px; border: 1px solid var(--line); border-radius: 9px; outline: 0; color: #e9e8f3; background: rgba(255, 255, 255, 0.045); font-size: 11px; }
  .modal input::placeholder { color: #5f637a; }
  .modal input:focus { border-color: rgba(155, 140, 255, 0.55); }
  .form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
  .color-picker { display: flex; gap: 9px; margin: -5px 0 22px; }
  .color-picker button { display: grid; place-items: center; width: 26px; height: 26px; padding: 0; border: 0; border-radius: 50%; background: transparent; }
  .color-picker button span { width: 17px; height: 17px; border-radius: 50%; background: var(--accent); box-shadow: 0 0 9px color-mix(in srgb, var(--accent) 50%, transparent); }
  .color-picker button.selected { border: 1px solid color-mix(in srgb, var(--accent) 70%, white); }
  .modal-actions { display: flex; justify-content: flex-end; gap: 9px; padding-top: 4px; }

  @media (max-width: 950px) { .profile-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
  @media (max-width: 650px) { .view-heading { align-items: flex-start; flex-direction: column; } .profile-overview { align-items: flex-start; flex-wrap: wrap; } .overview-spacer { display: none; } .overview-stat { flex: 1; padding-left: 0; border-left: 0; text-align: left; } .profile-grid { grid-template-columns: 1fr; } }
</style>
