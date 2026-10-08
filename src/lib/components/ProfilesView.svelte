<script lang="ts">
  import Icon from './Icon.svelte';
  import SelectMenu from './SelectMenu.svelte';
  import ModpackModal from './ModpackModal.svelte';
  import { loaderIcon, profileBackground } from '../art';
  import type { CreateProfileInput, ModLoader, Profile } from '../types';

  export let profiles: Profile[];
  export let activeProfileId: string;
  export let onSelectProfile: (id: string) => void = () => undefined;
  export let onCreateProfile: (input: CreateProfileInput) => void = () => undefined;
  export let onDeleteProfile: (id: string) => void = () => undefined;
  export let onModpackInstalled: () => void = () => undefined;
  export let versions: string[] = ['1.21.11', '1.21.10', '1.21.9', '1.21.1', '1.20.6', '1.20.1', '1.19.4'];

  let showCreate = false;
  let showModpacks = false;
  let name = '';
  let version = '1.21.11';
  let loader: ModLoader = 'Fabric';
  let color = '#f07a1c';

  const loaders: ModLoader[] = ['Fabric', 'Forge', 'NeoForge', 'Vanilla'];
  const colors = ['#f07a1c', '#2fcf5a', '#4c91ef', '#a35cff', '#e0314b', '#f6c338', '#1fb5a8'];

  function openCreate() {
    name = '';
    version = '1.21.11';
    loader = 'Fabric';
    color = '#f07a1c';
    showCreate = true;
  }

  function createProfile() {
    const trimmedName = name.trim();
    if (!trimmedName) return;
    onCreateProfile({ name: trimmedName, version, loader, color });
    showCreate = false;
  }
</script>

<div class="profiles-view">
  <div class="view-heading">
    <div class="heading-title">
      <span class="heading-icon"><Icon name="layers" size={22} /></span>
      <div>
        <h1>Wersje i profile</h1>
        <p>Twórz osobne światy z własną wersją Minecrafta, loaderem i zestawem modów.</p>
      </div>
    </div>
    <div class="heading-actions">
      <button class="btn-dark" on:click={() => (showModpacks = true)}><Icon name="archive" size={16} /> Modpack</button>
      <button class="btn-orange" on:click={openCreate}><Icon name="plus" size={16} strokeWidth={2.4} /> Nowy profil</button>
    </div>
  </div>

  <div class="stats">
    <div class="stat" style="--i: 0"><span class="stat-icon"><Icon name="layers" size={17} /></span><div><strong>{profiles.length}</strong><span>profili</span></div></div>
    <div class="stat" style="--i: 1"><span class="stat-icon green"><Icon name="package" size={17} /></span><div><strong>{profiles.reduce((total, profile) => total + profile.mods.length, 0)}</strong><span>modów łącznie</span></div></div>
    <div class="stat" style="--i: 2"><span class="stat-icon blue"><Icon name="gamepad" size={17} /></span><div><strong>{new Set(profiles.map((profile) => profile.version)).size}</strong><span>wersji gry</span></div></div>
  </div>

  <div class="profile-grid">
    {#each profiles as profile, index (profile.id)}
      <article class:active={profile.id === activeProfileId} class="profile-card" style={`--accent: ${profile.color}; --i: ${index}`}>
        <div class="card-banner">
          <div class="banner-clip">
            <div class="banner-image" style={`background-image: url(${profileBackground(profile)})`}></div>
            <div class="banner-tint"></div>
            <div class="banner-shine"></div>
          </div>
          <img class="card-icon" src={loaderIcon(profile.loader)} alt={profile.loader} />
          {#if profile.id === activeProfileId}<span class="active-pill"><span></span> AKTYWNY</span>{/if}
        </div>
        <div class="card-body">
          <h2>{profile.name}</h2>
          <div class="card-tags">
            <span class="tag loader">{profile.loader}</span>
            <span class="tag">{profile.version}</span>
            <span class="tag">{profile.mods.filter((mod) => mod.enabled).length} modów</span>
          </div>
          <div class="card-meta"><Icon name="refresh" size={12} /> Ostatnio: {profile.lastPlayed || 'nigdy'}</div>
          <div class="card-actions">
            {#if profile.id === activeProfileId}
              <button class="btn-selected" disabled><Icon name="check" size={15} strokeWidth={2.4} /> Wybrany</button>
            {:else}
              <button class="btn-green" on:click={() => onSelectProfile(profile.id)}><Icon name="play" size={14} strokeWidth={2.4} /> Wybierz</button>
            {/if}
            {#if profiles.length > 1}
              <button class="icon-btn danger" aria-label={`Usuń ${profile.name}`} on:click={() => onDeleteProfile(profile.id)}><Icon name="trash" size={16} /></button>
            {/if}
          </div>
        </div>
      </article>
    {/each}

    <button class="create-card" style={`--i: ${profiles.length}`} on:click={openCreate}>
      <span class="create-plus"><Icon name="plus" size={26} strokeWidth={2.4} /></span>
      <strong>Dodaj własny profil</strong>
      <small>Wersja, loader i mody w jednym miejscu</small>
    </button>
  </div>

  {#if showModpacks}<ModpackModal onClose={() => (showModpacks = false)} onInstalled={onModpackInstalled} />{/if}

  {#if showCreate}
    <div class="modal-backdrop" role="presentation" on:click={(event) => event.currentTarget === event.target && (showCreate = false)}>
      <form class="modal" style={`--accent: ${color}`} on:submit|preventDefault={createProfile}>
        <div class="modal-banner"><div class="banner-pattern"></div><img class="card-icon" src={loaderIcon(loader)} alt={loader} /></div>
        <div class="modal-heading"><div><span class="kicker">NOWA KONFIGURACJA</span><h2>{name.trim() || 'Utwórz profil'}</h2></div><button type="button" class="icon-btn" on:click={() => (showCreate = false)} aria-label="Zamknij"><Icon name="x" size={17} /></button></div>
        <label>Nazwa profilu<input bind:value={name} placeholder="np. Skyblock z przyjaciółmi" /></label>
        <div class="form-row"><label>Wersja<SelectMenu value={version} options={versions} ariaLabel="Wersja Minecraft" onChange={(next) => (version = next)} /></label><label>Loader<SelectMenu value={loader} options={loaders} ariaLabel="Loader Minecraft" onChange={(next) => (loader = next as ModLoader)} /></label></div>
        <div class="color-label">Kolor profilu</div><div class="color-picker">{#each colors as item}<button type="button" class:selected={color === item} style={`--accent: ${item}`} on:click={() => (color = item)} aria-label={`Wybierz kolor ${item}`}><span></span></button>{/each}</div>
        <div class="modal-actions"><button type="button" class="btn-dark" on:click={() => (showCreate = false)}>Anuluj</button><button type="submit" class="btn-orange" disabled={!name.trim()}><Icon name="plus" size={15} strokeWidth={2.4} /> Utwórz profil</button></div>
      </form>
    </div>
  {/if}
</div>

<style>
  .profiles-view { display: flex; flex-direction: column; gap: 20px; }

  .view-heading { display: flex; align-items: center; justify-content: space-between; gap: 20px; animation: ui-rise 420ms var(--ease-out) both; }
  .heading-actions { display: flex; gap: 10px; }
  .heading-title { display: flex; align-items: center; gap: 14px; }
  .heading-icon { display: grid; place-items: center; width: 50px; height: 50px; border-radius: 12px; color: #fff; background: linear-gradient(145deg, var(--accent-bright), var(--accent)); box-shadow: inset 0 -4px 0 rgba(0, 0, 0, 0.25), 0 8px 20px rgba(240, 122, 28, 0.3); transform: rotate(-6deg); }
  h1 { margin: 0 0 4px; color: #fff; font-size: 26px; font-weight: 800; letter-spacing: -0.02em; }
  .view-heading p { margin: 0; color: #a0a5a9; font-size: 13px; }

  .btn-orange, .btn-green, .btn-dark, .btn-selected { position: relative; display: inline-flex; align-items: center; justify-content: center; gap: 8px; height: 42px; padding: 0 18px; border-radius: 9px; color: #fff; font-size: 13px; font-weight: 800; transition: transform 120ms ease, box-shadow 120ms ease, filter 160ms ease, border-color 160ms ease; }
  .btn-orange { border: 2px solid var(--orange-light); background: linear-gradient(180deg, #ff9a3c, #f07a1c); box-shadow: 0 4px 0 var(--orange-dark); }
  .btn-green { border: 2px solid var(--green-light); background: linear-gradient(180deg, #2fcf5a, #1c9b3f); box-shadow: 0 4px 0 var(--green-dark); }
  .btn-orange:hover:not(:disabled), .btn-green:hover:not(:disabled) { filter: brightness(1.1); transform: translateY(-2px); }
  .btn-orange:hover:not(:disabled) { box-shadow: 0 6px 0 var(--orange-dark), 0 0 20px rgba(240, 122, 28, 0.4); }
  .btn-green:hover:not(:disabled) { box-shadow: 0 6px 0 var(--green-dark), 0 0 20px rgba(47, 207, 90, 0.4); }
  .btn-orange:active:not(:disabled) { transform: translateY(3px); box-shadow: 0 1px 0 var(--orange-dark); }
  .btn-green:active:not(:disabled) { transform: translateY(3px); box-shadow: 0 1px 0 var(--green-dark); }
  .btn-orange:disabled { cursor: not-allowed; filter: grayscale(0.6); opacity: 0.55; }
  .btn-dark { border: 2px solid var(--border); background: var(--surface-2); }
  .btn-dark:hover { border-color: var(--border-strong); transform: translateY(-2px); }
  .btn-selected { border: 2px solid color-mix(in srgb, var(--accent) 55%, transparent); color: color-mix(in srgb, var(--accent) 60%, #fff); background: color-mix(in srgb, var(--accent) 14%, transparent); cursor: default; }
  .icon-btn { display: grid; place-items: center; width: 42px; height: 42px; flex: 0 0 auto; padding: 0; border: 2px solid var(--border); border-radius: 9px; color: #b8bcbf; background: var(--surface-2); transition: 160ms ease; }
  .icon-btn:hover { color: #fff; border-color: var(--border-strong); }
  .icon-btn.danger:hover { color: #ff8a98; border-color: rgba(224, 49, 75, 0.5); background: rgba(224, 49, 75, 0.1); }

  .stats { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
  .stat { display: flex; align-items: center; gap: 13px; padding: 14px 16px; border: 1px solid var(--border); border-radius: var(--radius); background: var(--surface); animation: ui-rise 460ms var(--ease-out) both; animation-delay: calc(80ms + var(--i) * 60ms); }
  .stat-icon { display: grid; place-items: center; width: 40px; height: 40px; border-radius: 10px; color: var(--accent-bright); background: rgba(240, 122, 28, 0.13); }
  .stat-icon.green { color: #5ee27f; background: rgba(47, 207, 90, 0.12); }
  .stat-icon.blue { color: #7fb2ff; background: rgba(76, 145, 239, 0.13); }
  .stat strong { display: block; color: #fff; font-size: 22px; font-weight: 800; line-height: 1; }
  .stat span:not(.stat-icon) { color: #9ba0a4; font-size: 12px; }

  .profile-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(250px, 1fr)); gap: 16px; }
  .profile-card { position: relative; display: flex; flex-direction: column; overflow: hidden; border: 1px solid var(--border); border-radius: var(--radius); background: var(--surface); transition: transform 220ms var(--ease-out), border-color 200ms ease, box-shadow 220ms ease; animation: ui-rise 500ms var(--ease-out) both; animation-delay: calc(140ms + var(--i) * 70ms); }
  .profile-card:hover { border-color: color-mix(in srgb, var(--accent) 55%, var(--border)); box-shadow: 0 14px 30px rgba(0, 0, 0, 0.35), 0 0 0 1px color-mix(in srgb, var(--accent) 25%, transparent); transform: translateY(-4px); }
  .profile-card.active { border-color: color-mix(in srgb, var(--accent) 70%, var(--border)); box-shadow: 0 0 0 1px color-mix(in srgb, var(--accent) 40%, transparent), 0 0 26px color-mix(in srgb, var(--accent) 18%, transparent); }

  .banner-clip { position: absolute; inset: 0; overflow: hidden; }
  .card-banner, .modal-banner { position: relative; height: 104px; background: linear-gradient(135deg, color-mix(in srgb, var(--accent) 55%, #000), var(--accent) 70%, color-mix(in srgb, var(--accent) 75%, #fff)); }
  .banner-pattern { position: absolute; inset: 0; background: repeating-conic-gradient(rgba(255, 255, 255, 0.08) 0 25%, transparent 0 50%) 0 0 / 22px 22px; mask-image: linear-gradient(90deg, transparent, #000 60%); transition: background-position 1.2s ease; }
  .banner-shine { position: absolute; top: 0; left: -60%; width: 40%; height: 100%; background: linear-gradient(100deg, transparent, rgba(255, 255, 255, 0.3), transparent); transform: skewX(-18deg); opacity: 0; }
  .profile-card:hover .banner-shine { opacity: 1; animation: ui-shine 1.4s ease-out; }
  .card-icon { position: absolute; bottom: -22px; left: 14px; width: 66px; height: 66px; object-fit: contain; image-rendering: pixelated; filter: drop-shadow(0 6px 8px rgba(0, 0, 0, 0.5)); transform: rotate(-5deg); transition: transform 300ms var(--ease-spring); }
  .banner-image { position: absolute; inset: 0; background-position: center; background-size: cover; image-rendering: pixelated; transition: transform 1.2s var(--ease-out); }
  .profile-card:hover .banner-image { transform: scale(1.1); }
  .banner-tint { position: absolute; inset: 0; background: linear-gradient(180deg, transparent 30%, rgba(0, 0, 0, 0.45)), linear-gradient(90deg, color-mix(in srgb, var(--accent) 35%, transparent), transparent 70%); }
  .profile-card:hover .card-icon { transform: rotate(4deg) scale(1.1) translateY(-3px); }
  .active-pill { position: absolute; top: 12px; right: 12px; display: inline-flex; align-items: center; gap: 6px; padding: 5px 9px; border-radius: 999px; color: #fff; background: rgba(0, 0, 0, 0.45); font-size: 10px; font-weight: 800; letter-spacing: 0.06em; backdrop-filter: blur(4px); }
  .active-pill span { width: 7px; height: 7px; border-radius: 50%; background: #3ddc6a; box-shadow: 0 0 8px #3ddc6a; animation: ui-blink 1.8s ease-in-out infinite; }

  .card-body { display: flex; flex: 1; flex-direction: column; padding: 32px 18px 18px; }
  .card-body h2 { margin: 0 0 10px; overflow: hidden; color: #fff; font-size: 18px; font-weight: 800; text-overflow: ellipsis; white-space: nowrap; }
  .card-tags { display: flex; flex-wrap: wrap; gap: 6px; }
  .tag { padding: 4px 9px; border-radius: 6px; color: #c7cacd; background: #202326; font-size: 11px; font-weight: 700; }
  .tag.loader { color: color-mix(in srgb, var(--accent) 50%, #fff); background: color-mix(in srgb, var(--accent) 18%, transparent); }
  .card-meta { display: flex; align-items: center; gap: 6px; margin: 12px 0 16px; color: #8d9296; font-size: 11px; }
  .card-actions { display: flex; gap: 8px; margin-top: auto; }
  .card-actions .btn-green, .card-actions .btn-selected { flex: 1; }

  .create-card { display: flex; min-height: 280px; flex-direction: column; align-items: center; justify-content: center; gap: 6px; border: 2px dashed var(--border-strong); border-radius: var(--radius); color: #a0a5a9; background: repeating-linear-gradient(45deg, rgba(255, 255, 255, 0.012) 0 14px, transparent 14px 28px); transition: 200ms ease; animation: ui-rise 500ms var(--ease-out) both; animation-delay: calc(140ms + var(--i) * 70ms); }
  .create-card:hover { border-color: var(--accent); color: #fff; background-color: rgba(240, 122, 28, 0.05); transform: translateY(-4px); }
  .create-plus { display: grid; place-items: center; width: 58px; height: 58px; margin-bottom: 8px; border-radius: 14px; color: #fff; background: linear-gradient(145deg, var(--accent-bright), var(--accent)); box-shadow: 0 4px 0 var(--orange-dark); transition: transform 300ms var(--ease-spring); }
  .create-card:hover .create-plus { transform: rotate(90deg) scale(1.06); }
  .create-card strong { font-size: 15px; }
  .create-card small { color: #8d9296; font-size: 12px; }

  .modal-backdrop { position: fixed; z-index: 40; inset: 0; display: grid; place-items: center; padding: 20px; background: rgba(4, 5, 6, 0.72); backdrop-filter: blur(10px); animation: ui-fade 200ms ease both; }
  .modal { width: min(460px, 100%); overflow: hidden; border: 1px solid var(--border-strong); border-radius: 18px; background: var(--surface); box-shadow: 0 30px 90px rgba(0, 0, 0, 0.6); animation: ui-pop 300ms var(--ease-spring) both; }
  .modal-banner { height: 76px; transition: background 300ms ease; }
  .modal-heading { display: flex; align-items: flex-start; justify-content: space-between; padding: 26px 22px 18px; }
  .kicker { color: var(--accent-bright); font-size: 10px; font-weight: 800; letter-spacing: 0.14em; }
  .modal-heading h2 { margin: 6px 0 0; overflow: hidden; color: #fff; font-size: 20px; font-weight: 800; text-overflow: ellipsis; white-space: nowrap; }
  .modal label, .color-label { display: block; margin: 0 22px 14px; color: #a4aaad; font-size: 11px; font-weight: 700; }
  .form-row label { margin: 0; }
  .modal input { display: block; width: 100%; height: 42px; margin-top: 7px; padding: 0 12px; border: 2px solid var(--border); border-radius: 9px; outline: 0; color: #fff; background: var(--surface-2); font-size: 13px; transition: border-color 160ms ease; }
  .modal input::placeholder { color: #6b7175; }
  .modal input:focus { border-color: var(--accent); }
  .form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin: 0 22px 14px; }
  .color-picker { display: flex; gap: 10px; margin: -4px 22px 22px; }
  .color-picker button { display: grid; place-items: center; width: 32px; height: 32px; padding: 0; border: 2px solid transparent; border-radius: 9px; background: transparent; transition: transform 200ms var(--ease-spring); }
  .color-picker button:hover { transform: scale(1.12); }
  .color-picker button span { width: 22px; height: 22px; border-radius: 6px; background: var(--accent); box-shadow: inset 0 -3px 0 rgba(0, 0, 0, 0.25); }
  .color-picker button.selected { border-color: #fff; }
  .modal-actions { display: flex; justify-content: flex-end; gap: 10px; padding: 16px 22px 20px; border-top: 1px solid var(--border); background: #111314; }

  @media (max-width: 650px) {
    .view-heading { align-items: flex-start; flex-direction: column; }
    .stats { grid-template-columns: 1fr; }
  }
</style>
