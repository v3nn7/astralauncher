<script lang="ts">
  import { onMount } from 'svelte';
  import Icon from './Icon.svelte';
  import SelectMenu from './SelectMenu.svelte';
  import astraHeroArt from '../../assets/astra-client-hero.webp';
  import astraIcon from '../../assets/astra-icon-256.webp';
  import modrinthArt from '../../assets/modrinth-bg.webp';
  import emptyModsArt from '../../assets/empty-mods.webp';
  import emptySearchArt from '../../assets/empty-search.webp';
  import { searchModrinth as searchModrinthApi } from '../api';
  import type { AddModInput, ModInfo, ModrinthProject, Profile } from '../types';

  export let profile: Profile;
  export let onToggleMod: (modId: string) => void | Promise<void> = () => undefined;
  export let onAddMod: (input: AddModInput) => void = () => undefined;
  export let onRemoveMod: (modId: string) => void | Promise<void> = () => undefined;
  export let onPickMod: () => void = () => undefined;
  export let onInstallModrinth: (project: ModrinthProject) => Promise<void> = async () => undefined;

  let query = '';
  let showAdd = false;
  let name = '';
  let version = '';
  let source = 'Modrinth';
  let modrinthQuery = '';
  let modrinthResults: ModrinthProject[] = [];
  let searchingModrinth = false;
  let installingProject = '';
  let modrinthError = '';
  let recommendedProjects: ModrinthProject[] = [];
  let loadingRecommendations = false;
  let recommendationError = '';
  let recommendationContext = '';

  let togglingId = '';
  let removingId = '';
  let confirmDelete: ModInfo | null = null;

  $: builtinMod = profile.mods.find((m) => m.id === 'astra-client' || m.name === 'Astra Client') ?? null;
  $: userMods = profile.mods.filter((m) => m.id !== 'astra-client' && m.name !== 'Astra Client');
  $: filteredMods = userMods.filter((mod) =>
    `${mod.name} ${mod.version} ${mod.source}`.toLowerCase().includes(query.toLowerCase())
  );
  $: enabledCount = profile.mods.filter((mod) => mod.enabled).length;
  $: disabledCount = profile.mods.length - enabledCount;
  $: isFabric = profile.loader.toLowerCase() === 'fabric';
  $: if (profile.version && profile.loader) {
    const nextContext = `${profile.version}:${profile.loader}`;
    if (nextContext !== recommendationContext && !loadingRecommendations) {
      recommendationContext = nextContext;
      void loadRecommendations();
    }
  }

  onMount(() => {
    void loadRecommendations();
  });

  async function searchModrinth() {
    if (!modrinthQuery.trim() || searchingModrinth) return;
    searchingModrinth = true;
    modrinthError = '';
    try {
      modrinthResults = await searchModrinthApi(modrinthQuery, profile.version, profile.loader);
    } catch (error) {
      modrinthError = error instanceof Error ? error.message : 'Nie udało się wyszukać modów na Modrinth.';
      modrinthResults = [];
    } finally {
      searchingModrinth = false;
    }
  }

  async function loadRecommendations() {
    if (loadingRecommendations) return;
    loadingRecommendations = true;
    recommendationError = '';
    try {
      recommendedProjects = (await searchModrinthApi('', profile.version, profile.loader)).slice(0, 6);
    } catch (error) {
      recommendationError = error instanceof Error ? error.message : 'Nie udało się pobrać polecanych modów.';
      recommendedProjects = [];
    } finally {
      loadingRecommendations = false;
    }
  }

  async function installProject(project: ModrinthProject) {
    if (installingProject) return;
    installingProject = project.projectId;
    try {
      await onInstallModrinth(project);
    } finally {
      installingProject = '';
    }
  }

  async function handleToggle(mod: ModInfo) {
    if (togglingId) return;
    togglingId = mod.id;
    try {
      await onToggleMod(mod.id);
    } finally {
      togglingId = '';
    }
  }

  function askRemove(mod: ModInfo) {
    confirmDelete = mod;
  }

  async function confirmRemove() {
    if (!confirmDelete || removingId) return;
    const target = confirmDelete;
    removingId = target.id;
    try {
      await onRemoveMod(target.id);
      confirmDelete = null;
    } finally {
      removingId = '';
    }
  }

  function formatDownloads(downloads: number): string {
    if (downloads >= 1_000_000) return `${(downloads / 1_000_000).toFixed(1)} mln`;
    if (downloads >= 1_000) return `${Math.round(downloads / 1_000)} tys.`;
    return String(downloads);
  }

  function createMod() {
    if (!name.trim()) return;
    onAddMod({ name: name.trim(), version: version.trim() || 'Najnowsza', source });
    name = '';
    version = '';
    source = 'Modrinth';
    showAdd = false;
  }

  function modAccent(mod: ModInfo): string {
    const colors = ['#e87920', '#9daf9f', '#ad997d', '#899daf', '#b07f88', '#ffd166'];
    let hash = 0;
    for (const c of mod.name) hash = (hash * 31 + c.charCodeAt(0)) % 997;
    return colors[hash % colors.length];
  }

  function fileNameOf(mod: ModInfo): string {
    if (mod.path) {
      const parts = mod.path.replace(/\\/g, '/').split('/');
      return parts[parts.length - 1] ?? '';
    }
    return '';
  }

  function sourceBadge(mod: ModInfo): { label: string; kind: string } {
    if (mod.source === 'Wbudowany' || mod.source === 'Wbudowany mod') return { label: 'WBUDOWANY', kind: 'builtin' };
    if (mod.source === 'Lokalny plik') return { label: 'LOKALNY .JAR', kind: 'local' };
    if (mod.source === 'Modrinth') return { label: 'MODRINTH', kind: 'modrinth' };
    if (mod.source === 'CurseForge') return { label: 'CURSEFORGE', kind: 'curse' };
    return { label: mod.source.toUpperCase().slice(0, 14), kind: 'other' };
  }
</script>

<div class="mods-view page-enter">
  <!-- Nagłówek -->
  <div class="view-heading">
    <div class="heading-copy">
      <span class="section-kicker"><span class="kicker-dot"></span>MODYFIKACJE</span>
      <h1>Menedżer modów</h1>
      <p>Pliki <b>.jar</b> lądują w folderze profilu. Wyłączenie zmienia rozszerzenie na <code>.disabled</code>, usunięcie kasuje plik na zawsze.</p>
    </div>
    <div class="heading-actions">
      <button class="ghost-button" on:click={onPickMod}><Icon name="upload" size={15} /> Wybierz .jar</button>
      <button class="primary-button" on:click={() => (showAdd = true)}><Icon name="plus" size={16} /> Dodaj mod</button>
    </div>
  </div>

  <!-- Pasek profilu + statystyki -->
  <div class="stats-row">
    <div class="profile-chip">
      <span class="mod-profile-icon"><Icon name="layers" size={16} /></span>
      <span class="profile-text"><small>EDYCJA PROFILU</small><strong>{profile.name}</strong></span>
      <span class="profile-loader">{profile.loader} • {profile.version}</span>
    </div>
    <div class="stat-card"><strong>{enabledCount}</strong><span>aktywne</span></div>
    <div class="stat-card"><strong>{profile.mods.length}</strong><span>zainstalowane</span></div>
    <div class="stat-card" class:warn={disabledCount > 0}><strong>{disabledCount}</strong><span>wyłączone</span></div>
  </div>

  <!-- Wbudowany Astra Client — hero -->
  <section class="astra-hero" class:disabled={builtinMod && !builtinMod.enabled}>
    <div class="astra-glow" style={`background-image: url(${astraHeroArt})`}></div><div class="astra-shade"></div>
    <img class="astra-art" src={astraIcon} alt="" />
    <div class="astra-main">
      <div class="astra-top">
        <span class="builtin-badge"><Icon name="shield" size={12} /> WBUDOWANY • NIE USUWA SIĘ</span>
        <span class="auto-badge"><span></span> AUTO-AKTUALIZACJA • GITHUB</span>
        {#if builtinMod}
          <span class="astra-version">{builtinMod.version}</span>
        {:else}
          <span class="astra-version muted">dopnie się przy starcie Fabric</span>
        {/if}
      </div>
      <strong class="astra-title">Astra Client</strong>
      <p class="astra-desc">Menu w grze, edytowalny HUD i podgląd klawiszy. Ustawienia zapisują się osobno dla profilu.</p>
      <div class="astra-features">
        <span><Icon name="check" size={11} /> FPS i współrzędne</span>
        <span><Icon name="check" size={11} /> Trwałość zbroi</span>
        <span><Icon name="check" size={11} /> Pełna jasność</span>
        <span><Icon name="check" size={11} /> Ping i adres serwera</span>
        <span><Icon name="check" size={11} /> Klawisze WASD i CPS</span>
        <span><Icon name="check" size={11} /> Czas sesji i prędkość</span>
        <span><Icon name="check" size={11} /> 4 pozycje HUD</span>
        <span><Icon name="check" size={11} /> Ustawienia pod Prawym Shiftem</span>
      </div>
      {#if !isFabric}
        <div class="astra-note"><Icon name="info" size={13} /> Wbudowany klient działa tylko na loaderze <b>Fabric</b>. Ten profil używa: <b>{profile.loader}</b>.</div>
      {/if}
    </div>
    <div class="astra-side">
      {#if builtinMod}
        <button
          class:checked={builtinMod.enabled}
          class="toggle large"
          disabled={togglingId === builtinMod.id}
          on:click={() => void handleToggle(builtinMod)}
          aria-label={`${builtinMod.enabled ? 'Wyłącz' : 'Włącz'} Astra Client`}
          title={builtinMod.enabled ? 'Wyłącz wbudowany mod (plik przejdzie w .disabled)' : 'Włącz wbudowany mod'}
        ><span></span></button>
        <small class="astra-state">{togglingId === builtinMod.id ? 'Przełączam…' : builtinMod.enabled ? 'Włączony' : 'Wyłączony'}</small>
        <small class="astra-hint">Aktualizuje się sam z <b>v3nn7/astrabuiltin</b> — nie trzeba nic klikać. Kosz jest zablokowany, mod można tylko wyłączyć.</small>
      {:else}
        <small class="astra-hint">Pojawi się automatycznie po pierwszym uruchomieniu profilu Fabric.</small>
      {/if}
    </div>
  </section>

  <!-- Modrinth -->
  <section class="modrinth-panel" style={`--modrinth-art: url(${modrinthArt})`}>
    <div class="modrinth-topline">
      <div class="modrinth-brand">
        <span class="modrinth-mark"><Icon name="search" size={15} /></span>
        <span><small>MODRINTH • DOPASOWANE DO PROFILU</small><strong>Szukaj modów do tej instancji</strong></span>
      </div>
      <span class="modrinth-context">{profile.loader} • {profile.version}</span>
    </div>
    <form class="modrinth-search" on:submit|preventDefault={searchModrinth}>
      <Icon name="search" size={16} />
      <input bind:value={modrinthQuery} placeholder="np. Sodium, Create, minimapa" aria-label="Szukaj modów na Modrinth" />
      <button type="submit" disabled={searchingModrinth || !modrinthQuery.trim()}>{searchingModrinth ? 'Szukam…' : 'Szukaj'}</button>
    </form>
    {#if modrinthError}<div class="modrinth-error"><Icon name="info" size={14} /> {modrinthError}</div>{/if}

    <div class="recommendations-heading">
      <div><span class="recommendations-kicker"><Icon name="sparkles" size={12} /> POLECANE</span><strong>Dobry start dla tej instancji</strong></div>
      <button class="recommendations-refresh" on:click={() => void loadRecommendations()} disabled={loadingRecommendations}><Icon name="refresh" size={12} /> {loadingRecommendations ? 'Ładuję…' : 'Odśwież'}</button>
    </div>

    {#if recommendationError}<div class="recommendation-note"><Icon name="info" size={13} /> {recommendationError}</div>{/if}
    {#if recommendedProjects.length > 0}
      <div class="recommended-grid">
        {#each recommendedProjects as project}
          <article class="recommended-card">
            {#if project.iconUrl}<img src={project.iconUrl} alt="" />{:else}<span class="result-placeholder"><Icon name="package" size={16} /></span>{/if}
            <div class="recommended-copy"><strong>{project.title}</strong><span>{project.description || 'Popularny projekt społeczności Minecraft.'}</span><small>{formatDownloads(project.downloads)} pobrań</small></div>
            <button class="result-install" disabled={installingProject !== ''} on:click={() => void installProject(project)}>{installingProject === project.projectId ? 'Pobieranie…' : 'Dodaj'}</button>
          </article>
        {/each}
      </div>
    {:else if loadingRecommendations}
      <div class="recommendation-loading"><span></span><span></span><span></span> Szukam propozycji na Modrinth…</div>
    {/if}

    {#if modrinthResults.length > 0}
      <div class="modrinth-results">
        {#each modrinthResults as project}
          <article class="modrinth-result">
            {#if project.iconUrl}<img src={project.iconUrl} alt="" />{:else}<span class="result-placeholder"><Icon name="package" size={17} /></span>{/if}
            <div class="result-copy"><strong>{project.title}</strong><span>{project.description || 'Projekt społeczności Minecraft.'}</span><small>{formatDownloads(project.downloads)} pobrań{#if project.latestVersion} • {project.latestVersion}{/if}</small></div>
            <button class="result-install" disabled={installingProject !== ''} on:click={() => void installProject(project)}>{installingProject === project.projectId ? 'Pobieranie…' : 'Dodaj'}</button>
          </article>
        {/each}
      </div>
    {/if}
  </section>

  <!-- Zainstalowane -->
  <div class="installed-head">
    <div><span class="section-kicker">ZAINSTALOWANE</span><h2>Twoje mody <em>({filteredMods.length})</em></h2></div>
    <label class="search-box"><Icon name="search" size={15} /><input bind:value={query} placeholder="Szukaj w modach" aria-label="Szukaj w modach" />{#if query}<button class="clear-search" on:click={() => (query = '')} aria-label="Wyczyść"><Icon name="x" size={13} /></button>{/if}</label>
  </div>

  {#if filteredMods.length > 0}
    <div class="mod-list">
      {#each filteredMods as mod (mod.id)}
        {@const badge = sourceBadge(mod)}
        {@const file = fileNameOf(mod)}
        <article class:disabled={!mod.enabled} class="mod-row">
          <div class="mod-art" style={`--accent: ${modAccent(mod)}`}><Icon name="package" size={19} /><span class="status-dot" class:on={mod.enabled}></span></div>
          <div class="mod-info">
            <strong>{mod.name} {#if !mod.enabled}<em class="off-tag">WYŁĄCZONY</em>{/if}</strong>
            <span class="mod-meta">v{mod.version} <i>•</i> {file ? file : 'wpis ręczny bez pliku'}</span>
            {#if file}<span class="mod-file" title={mod.path}>{file}{file.endsWith('.disabled') ? ' (wyłączony na dysku)' : ''}</span>{/if}
          </div>
          <span class="mod-kind {badge.kind}">{badge.label}</span>
          <button
            class:checked={mod.enabled}
            class="toggle"
            disabled={togglingId === mod.id}
            on:click={() => void handleToggle(mod)}
            aria-label={`${mod.enabled ? 'Wyłącz' : 'Włącz'} ${mod.name}`}
            title={mod.enabled ? 'Wyłącz (plik → .disabled)' : 'Włącz (przywróć .jar)'}
          ><span></span></button>
          <button
            class="mod-remove"
            disabled={removingId === mod.id}
            on:click={() => askRemove(mod)}
            aria-label={`Usuń ${mod.name}`}
            title="Usuń razem z plikiem .jar"
          >{#if removingId === mod.id}<span class="mini-spinner"></span>{:else}<Icon name="trash" size={15} />{/if}</button>
        </article>
      {/each}
    </div>
  {:else}
    <div class="empty-mods">
      <img src={query ? emptySearchArt : emptyModsArt} alt="" />
      <strong>{query ? 'Brak wyników' : 'Ten profil nie ma jeszcze modów'}</strong>
      <small>{query ? 'Spróbuj innej nazwy lub wyczyść wyszukiwanie.' : 'Pobierz coś z Modrinth albo wrzuć własny plik .jar.'}</small>
      {#if query}<button class="text-button" on:click={() => (query = '')}>Wyczyść wyszukiwanie</button>{/if}
    </div>
  {/if}

  <button class="dropzone" on:click={onPickMod}>
    <span class="drop-icon"><Icon name="upload" size={19} /></span>
    <span><strong>Wybierz plik .jar z komputera</strong><small>Kopiujemy go do folderu profilu i dopisujemy do listy</small></span>
    <Icon name="plus" size={17} />
  </button>

  {#if showAdd}
    <div class="modal-backdrop" role="presentation" on:click={(event) => event.currentTarget === event.target && (showAdd = false)}>
      <form class="modal" on:submit|preventDefault={createMod}>
        <div class="modal-heading"><div><span class="section-kicker">NOWY MOD</span><h2>Dodaj do profilu</h2></div><button type="button" class="icon-button" on:click={() => (showAdd = false)} aria-label="Zamknij"><Icon name="x" size={17} /></button></div>
        <label>Nazwa moda<input bind:value={name} placeholder="np. FerriteCore" /></label>
        <div class="form-row"><label>Wersja<input bind:value={version} placeholder="np. 7.1.0" /></label><label>Źródło<SelectMenu value={source} options={['Modrinth', 'CurseForge', 'Lokalny plik']} ariaLabel="Źródło moda" onChange={(next) => (source = next)} /></label></div>
        <div class="file-hint"><Icon name="info" size={14} /><span>Ręczny wpis nie kopiuje pliku — służy jako notatka. Prawdziwe pliki dodaj przez „Wybierz .jar” albo Modrinth.</span></div>
        <div class="modal-actions"><button type="button" class="secondary-button" on:click={() => (showAdd = false)}>Anuluj</button><button type="submit" class="primary-button" disabled={!name.trim()}><Icon name="plus" size={15} /> Dodaj mod</button></div>
      </form>
    </div>
  {/if}

  {#if confirmDelete}
    <div class="modal-backdrop danger" role="presentation" on:click={(e) => e.currentTarget === e.target && (confirmDelete = null)}>
      <div class="modal delete-modal" role="dialog" aria-modal="true" aria-label="Usuń moda">
        <div class="delete-icon"><Icon name="trash" size={20} /></div>
        <span class="section-kicker danger">USUWANIE MODA</span>
        <h2>Usunąć „{confirmDelete.name}”?</h2>
        <p>Usuniemy wpis z profilu <b>{profile.name}</b> i trwale skasujemy plik:</p>
        <code class="delete-path">{fileNameOf(confirmDelete) || '(wpis bez pliku — tylko z listy)'}</code>
        <div class="delete-warn"><Icon name="info" size={14} /><span>Tej operacji nie da się cofnąć. Wyłączenie (przełącznik) tylko dodaje <b>.disabled</b> i zachowuje plik.</span></div>
        <div class="modal-actions">
          <button class="secondary-button" disabled={removingId !== ''} on:click={() => (confirmDelete = null)}>Anuluj</button>
          <button class="danger-button" disabled={removingId !== ''} on:click={() => void confirmRemove()}>{removingId ? 'Usuwanie…' : 'Usuń razem z plikiem'}</button>
        </div>
      </div>
    </div>
  {/if}
</div>

<style>
  .mods-view { display: flex; flex-direction: column; gap: 18px; }
  .page-enter { animation: page-enter 360ms ease both; }
  @keyframes page-enter { from { opacity: 0; transform: translateY(7px); } to { opacity: 1; transform: translateY(0); } }
  .view-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; }
  .heading-copy { max-width: 560px; }
  .section-kicker { display: inline-flex; align-items: center; gap: 7px; color: #92989c; font-size: 10px; font-weight: 750; letter-spacing: 0.13em; }
  .section-kicker.danger { color: #ff9baa; }
  .kicker-dot { width: 6px; height: 6px; border-radius: 50%; background: var(--accent); }
  h1 { margin: 7px 0 7px; color: #fff; font-size: 26px; font-weight: 800; letter-spacing: -0.02em; }
  h2 { margin: 6px 0 0; color: #e8eaeb; font-size: 17px; letter-spacing: -0.02em; }
  h2 em { color: #9da3a7; font-style: normal; font-weight: 500; }
  .view-heading p { margin: 0; color: #a5aaad; font-size: 12px; line-height: 1.55; }
  .view-heading p b, .view-heading p code { color: #d0d1ca; }
  .view-heading p code { padding: 1px 5px; border-radius: 5px; background: rgba(255,255,255,0.06); font-size: 10px; }
  .heading-actions { display: flex; gap: 9px; flex: 0 0 auto; }
  .primary-button, .secondary-button, .ghost-button, .danger-button { display: inline-flex; align-items: center; justify-content: center; gap: 8px; height: 40px; padding: 0 16px; border-radius: 9px; font-size: 12px; font-weight: 700; transition: 180ms ease; }
  .primary-button { border: 2px solid var(--orange-light); color: #fff; background: linear-gradient(180deg, #ff9a3c, #f07a1c); box-shadow: 0 4px 0 var(--orange-dark); font-weight: 800; }
  .primary-button:hover:not(:disabled) { filter: brightness(1.1); transform: translateY(-2px); box-shadow: 0 6px 0 var(--orange-dark), 0 0 20px rgba(240, 122, 28, 0.4); }
  .primary-button:active:not(:disabled) { transform: translateY(3px); box-shadow: 0 1px 0 var(--orange-dark); }
  .primary-button:disabled { cursor: not-allowed; opacity: 0.45; }
  .secondary-button { border: 1px solid var(--line); color: #acb1b4; background: rgba(255, 255, 255, 0.04); }
  .secondary-button:hover:not(:disabled) { color: #fff; background: rgba(255, 255, 255, 0.08); }
  .ghost-button { border: 2px solid var(--border); color: #b9bec1; background: rgba(255,255,255,0.03); }
  .ghost-button:hover { color: #fff; border-color: rgba(232, 121, 32, 0.34); background: var(--accent-soft); }
  .danger-button { border: 1px solid rgba(199,127,135,0.42); color: #fff; background: #a94f5d; }
  .danger-button:hover:not(:disabled) { filter: brightness(1.07); }
  .danger-button:disabled, .secondary-button:disabled { opacity: 0.55; cursor: wait; }

  .stats-row { display: grid; grid-template-columns: minmax(220px, 1fr) repeat(3, minmax(96px, 118px)); gap: 10px; align-items: stretch; }
  .profile-chip { display: flex; align-items: center; gap: 10px; padding: 11px 13px; border: 1px solid var(--line); border-radius: 11px; background: var(--panel); }
  .mod-profile-icon { display: grid; place-items: center; width: 34px; height: 34px; border-radius: 10px; color: var(--accent-bright); background: rgba(255, 255, 255, 0.13); flex: 0 0 auto; }
  .profile-text { flex: 1; min-width: 0; }
  .profile-text small { display: block; margin-bottom: 3px; color: #92989c; font-size: 9px; font-weight: 700; letter-spacing: 0.1em; }
  .profile-text strong { display: block; overflow: hidden; color: #e4e6e7; font-size: 13px; text-overflow: ellipsis; white-space: nowrap; }
  .profile-loader { flex: 0 0 auto; padding: 6px 8px; border: 1px solid var(--line); border-radius: 6px; color: #b6bbbe; background: rgba(255,255,255,0.035); font-size: 10px; font-weight: 600; white-space: nowrap; }
  .stat-card { display: flex; flex-direction: column; justify-content: center; align-items: flex-start; padding: 10px 13px; border: 1px solid var(--line); border-radius: 11px; background: var(--panel); }
  .stat-card strong { color: #e5e7e8; font-size: 21px; line-height: 1; }
  .stat-card span { margin-top: 5px; color: #a1a6aa; font-size: 10px; }
  .stat-card.warn strong { color: #ffd166; }

  .astra-hero { position: relative; display: grid; grid-template-columns: 58px minmax(0, 1fr) 148px; gap: 16px; align-items: center; padding: 22px; border: 1px solid rgba(240, 122, 28, 0.35); border-radius: var(--radius); box-shadow: 0 0 30px rgba(240, 122, 28, 0.08); background: var(--panel); overflow: hidden; }
  .astra-hero.disabled { border-color: rgba(255,255,255,0.1); filter: saturate(0.5); }
  .astra-glow { position: absolute; inset: 0; background-position: center 40%; background-size: cover; image-rendering: pixelated; opacity: 0.85; transition: transform 1.4s var(--ease-out); }
  .astra-hero:hover .astra-glow { transform: scale(1.06); }
  .astra-shade { position: absolute; inset: 0; background: linear-gradient(90deg, rgba(10, 11, 12, 0.95) 0%, rgba(10, 11, 12, 0.82) 55%, rgba(10, 11, 12, 0.55) 100%); }
  .astra-hero > :not(.astra-glow):not(.astra-shade) { position: relative; }
  .astra-art { width: 58px; height: 58px; object-fit: contain; image-rendering: pixelated; filter: drop-shadow(0 6px 10px rgba(240, 122, 28, 0.35)); animation: astra-bob 3.4s ease-in-out infinite; }
  @keyframes astra-bob { 50% { transform: translateY(-4px) rotate(-4deg); } }
  .astra-main { min-width: 0; }
  .astra-top { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
  .builtin-badge, .auto-badge { display: inline-flex; align-items: center; gap: 5px; padding: 5px 8px; border: 1px solid var(--line); border-radius: 6px; color: #c4c8cb; background: rgba(255,255,255,0.035); font-size: 9px; font-weight: 700; letter-spacing: 0.045em; }
  .auto-badge { color: #afb5b8; }
  .auto-badge span { width: 5px; height: 5px; border-radius: 50%; background: var(--success); }
  .astra-hint b { color: #d5d8da; }
  .astra-version { color: #a1a6aa; font-size: 10px; }
  .astra-version.muted { color: #858b8f; font-style: italic; }
  .astra-title { display: block; margin-top: 6px; color: #fff; font-size: 16px; letter-spacing: -0.02em; }
  .astra-desc { margin: 6px 0 0; color: #aeb3b6; font-size: 12px; line-height: 1.5; }
  .astra-features { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 11px; }
  .astra-features span { display: inline-flex; align-items: center; gap: 5px; padding: 5px 8px; border: 1px solid var(--line); border-radius: 6px; color: #c0c4c7; background: rgba(255,255,255,0.025); font-size: 10px; font-weight: 500; }
  .astra-features :global(svg) { color: var(--accent-bright); }
  .astra-note { display: flex; align-items: center; gap: 7px; margin-top: 10px; padding: 9px 10px; border: 1px solid rgba(232,121,32,0.18); border-radius: 7px; color: #e7bd91; background: rgba(232,121,32,0.055); font-size: 11px; }
  .astra-side { display: flex; flex-direction: column; align-items: center; gap: 7px; border-left: 1px solid rgba(255,255,255,0.07); padding-left: 16px; }
  .astra-state { color: #d0d1ca; font-size: 9px; font-weight: 700; }
  .astra-hint { color: #a1a6aa; font-size: 10px; text-align: center; line-height: 1.5; }

  .modrinth-panel { display: flex; flex-direction: column; gap: 11px; padding: 14px; border: 1px solid rgba(157, 175, 159, 0.16); border-radius: 15px; background: linear-gradient(180deg, rgba(10, 16, 12, 0.72), rgba(12, 13, 14, 0.96) 70%), var(--modrinth-art) center top / cover no-repeat; }
  .modrinth-topline { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
  .modrinth-brand { display: flex; align-items: center; gap: 9px; }
  .modrinth-brand > span:last-child { display: flex; flex-direction: column; gap: 3px; }
  .modrinth-brand small { color: #88a99d; font-size: 9px; font-weight: 750; letter-spacing: 0.12em; }
  .modrinth-brand strong { color: #d5d8da; font-size: 13px; font-weight: 650; }
  .modrinth-mark { display: grid; place-items: center; width: 30px; height: 30px; border-radius: 9px; color: var(--success); background: rgba(157, 175, 159, 0.13); }
  .modrinth-context { color: #70868b; font-size: 9px; }
  .modrinth-search { display: flex; align-items: center; gap: 8px; height: 38px; padding-left: 11px; border: 1px solid rgba(157, 175, 159, 0.18); border-radius: 10px; color: #75968f; background: rgba(5, 16, 19, 0.3); }
  .modrinth-search input { min-width: 0; flex: 1; border: 0; outline: 0; color: #d5d8da; background: transparent; font-size: 12px; }
  .modrinth-search input::placeholder { color: #5f777a; }
  .modrinth-search button, .result-install { height: 30px; padding: 0 12px; border: 1px solid rgba(157, 175, 159, 0.26); border-radius: 7px; color: #c8d0c8; background: rgba(157, 175, 159, 0.12); font-size: 11px; font-weight: 650; }
  .modrinth-search button:hover:not(:disabled), .result-install:hover:not(:disabled) { background: rgba(157, 175, 159, 0.22); }
  .modrinth-search button:disabled, .result-install:disabled { cursor: wait; opacity: 0.45; }
  .modrinth-error { display: flex; align-items: center; gap: 7px; color: #ffb5c1; font-size: 9px; }
  .recommendations-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 12px; margin-top: 3px; }
  .recommendations-heading > div { display: flex; flex-direction: column; gap: 4px; }
  .recommendations-heading strong { color: #d6e9e4; font-size: 12px; font-weight: 650; }
  .recommendations-kicker { display: inline-flex; align-items: center; gap: 4px; color: #82bba9; font-size: 9px; font-weight: 750; letter-spacing: 0.1em; }
  .recommendations-refresh { display: inline-flex; align-items: center; gap: 5px; padding: 4px 0; border: 0; color: #74a69d; background: transparent; font-size: 8px; }
  .recommendations-refresh:hover:not(:disabled) { color: #aeb9af; }
  .recommended-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 7px; }
  .recommended-card { display: flex; align-items: center; gap: 8px; min-width: 0; padding: 8px; border: 1px solid rgba(255, 255, 255, 0.06); border-radius: 10px; background: rgba(11, 16, 25, 0.42); transition: 180ms ease; }
  .recommended-card:hover { border-color: rgba(157, 175, 159, 0.24); background: rgba(14, 25, 31, 0.58); transform: translateY(-1px); }
  .recommended-card > img, .recommended-card > .result-placeholder { display: grid; place-items: center; width: 32px; height: 32px; flex: 0 0 auto; border-radius: 8px; object-fit: cover; color: #aeb9af; background: rgba(157, 175, 159, 0.11); }
  .recommended-copy { min-width: 0; flex: 1; }
  .recommended-copy strong, .recommended-copy span, .recommended-copy small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .recommended-copy strong { color: #e4eee9; font-size: 11px; }
  .recommended-copy span { margin-top: 3px; color: #a1aaac; font-size: 10px; }
  .recommended-copy small { margin-top: 3px; color: #83a99f; font-size: 9px; }
  .recommendation-note { display: flex; align-items: center; gap: 6px; color: #768d92; font-size: 8px; }
  .recommendation-loading { display: flex; align-items: center; gap: 5px; color: #789b94; font-size: 8px; }
  .recommendation-loading span { width: 4px; height: 4px; border-radius: 50%; background: var(--success); animation: recommendation-pulse 900ms ease-in-out infinite; }
  .recommendation-loading span:nth-child(2) { animation-delay: 140ms; }
  .recommendation-loading span:nth-child(3) { animation-delay: 280ms; }
  @keyframes recommendation-pulse { 0%, 100% { opacity: 0.3; transform: translateY(0); } 50% { opacity: 1; transform: translateY(-2px); } }
  .modrinth-results { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 7px; }
  .modrinth-result { display: flex; align-items: center; gap: 9px; min-width: 0; padding: 8px; border: 1px solid rgba(255, 255, 255, 0.06); border-radius: 10px; background: rgba(11, 16, 25, 0.42); }
  .modrinth-result > img, .result-placeholder { display: grid; place-items: center; width: 34px; height: 34px; flex: 0 0 auto; border-radius: 8px; object-fit: cover; color: #aeb9af; background: rgba(157, 175, 159, 0.11); }
  .result-copy { min-width: 0; flex: 1; }
  .result-copy strong, .result-copy span, .result-copy small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .result-copy strong { color: #e4eee9; font-size: 11px; }
  .result-copy span { margin-top: 3px; color: #a1aaac; font-size: 10px; }
  .result-copy small { margin-top: 4px; color: #83a99f; font-size: 9px; }
  .result-install { flex: 0 0 auto; }

  .installed-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 14px; margin-top: 4px; }
  .search-box { display: flex; align-items: center; gap: 7px; width: 220px; height: 34px; padding: 0 9px; border: 1px solid var(--line); border-radius: 8px; color: #858b8f; background: #181b1d; }
  .search-box input { width: 100%; border: 0; outline: 0; color: #e1e3e5; background: transparent; font-size: 10px; }
  .search-box input::placeholder { color: #858b8f; }
  .clear-search { display: grid; place-items: center; border: 0; color: #92989c; background: transparent; padding: 2px; }
  .clear-search:hover { color: #fff; }

  .mod-list { display: flex; flex-direction: column; gap: 9px; }
  .mod-row { display: flex; align-items: center; gap: 12px; min-height: 70px; padding: 11px 12px; border: 1px solid var(--line); border-radius: 12px; background: linear-gradient(180deg, rgba(31,34,36,0.78), rgba(28,31,32,0.65)); transition: 180ms ease; }
  .mod-row:hover { border-color: rgba(255, 255, 255, 0.26); background: rgba(39, 42, 44, 0.85); transform: translateY(-1px); box-shadow: 0 10px 26px rgba(0,0,0,0.25); }
  .mod-row.disabled { opacity: 0.62; border-style: dashed; }
  .mod-art { position: relative; display: grid; place-items: center; width: 42px; height: 42px; flex: 0 0 auto; border-radius: 12px; color: var(--accent); background: color-mix(in srgb, var(--accent) 13%, transparent); border: 1px solid color-mix(in srgb, var(--accent) 22%, transparent); }
  .status-dot { position: absolute; right: -3px; top: -3px; width: 11px; height: 11px; border-radius: 50%; background: #555b5f; border: 2px solid #191c1e; }
  .status-dot.on { background: var(--success); }
  .mod-info { min-width: 0; flex: 1; }
  .mod-info strong { display: flex; align-items: center; gap: 7px; overflow: hidden; color: #e6e8e9; font-size: 13px; font-weight: 650; text-overflow: ellipsis; white-space: nowrap; }
  .off-tag { padding: 2px 5px; border-radius: 4px; color: #ffd166; background: rgba(255,209,102,0.1); font-size: 7px; font-style: normal; font-weight: 800; letter-spacing: 0.06em; }
  .mod-meta { display: block; margin-top: 4px; color: #a4aaad; font-size: 10px; }
  .mod-meta i { margin: 0 4px; color: #777d76; font-style: normal; }
  .mod-file { display: block; margin-top: 3px; overflow: hidden; color: #9aa0a4; font-family: ui-monospace, Consolas, monospace; font-size: 9px; text-overflow: ellipsis; white-space: nowrap; }
  .mod-kind { padding: 5px 7px; border-radius: 6px; font-size: 9px; font-weight: 700; letter-spacing: 0.04em; white-space: nowrap; }
  .mod-kind.modrinth { color: #aeb9af; background: rgba(84,224,187,0.1); }
  .mod-kind.local { color: #ffcf7a; background: rgba(255,209,102,0.09); }
  .mod-kind.curse { color: #ff9d6b; background: rgba(255,157,107,0.09); }
  .mod-kind.builtin { color: #d5d8da; background: rgba(239, 122, 31, 0.12); }
  .mod-kind.other { color: #8b90a8; background: rgba(255,255,255,0.05); }
  .toggle { position: relative; width: 34px; height: 19px; padding: 0; border: 0; border-radius: 11px; background: #2a2e31; transition: 180ms ease; flex: 0 0 auto; }
  .toggle.large { width: 44px; height: 24px; }
  .toggle span { position: absolute; top: 3px; left: 3px; width: 13px; height: 13px; border-radius: 50%; background: #92989c; transition: 180ms ease; }
  .toggle.large span { top: 3px; width: 18px; height: 18px; }
  .toggle.checked { background: linear-gradient(180deg, #2fcf5a, #1c9b3f); box-shadow: 0 0 12px rgba(47, 207, 90, 0.35); }
  .toggle.checked span { left: 18px; background: #fff; }
  .toggle span { box-shadow: 0 2px 3px rgba(0, 0, 0, 0.35); }
  .toggle.large.checked span { left: 23px; }
  .toggle:disabled { opacity: 0.6; cursor: wait; }
  .mod-remove { display: grid; place-items: center; width: 30px; height: 30px; border: 1px solid transparent; border-radius: 8px; color: #7b8185; background: transparent; flex: 0 0 auto; }
  .mod-remove:hover:not(:disabled) { color: var(--danger); border-color: rgba(255,113,134,0.22); background: rgba(199, 127, 135, 0.1); }
  .mod-remove:disabled { cursor: wait; opacity: 0.6; }
  .mini-spinner { width: 14px; height: 14px; border: 2px solid rgba(255,255,255,0.2); border-top-color: #fff; border-radius: 50%; animation: spin 700ms linear infinite; }
  @keyframes spin { to { transform: rotate(360deg); } }

  .dropzone { display: flex; align-items: center; gap: 11px; width: 100%; padding: 14px 15px; border: 1px dashed rgba(255, 255, 255, 0.28); border-radius: 14px; color: #949a9e; background: rgba(255, 255, 255, 0.03); text-align: left; transition: 180ms ease; }
  .dropzone:hover { border-color: rgba(232, 121, 32, 0.42); color: #e8eaeb; background: var(--accent-soft); transform: translateY(-1px); }
  .drop-icon { display: grid; place-items: center; width: 32px; height: 32px; border-radius: 10px; color: #d5d8da; background: rgba(255, 255, 255, 0.12); }
  .dropzone span:nth-child(2) { flex: 1; }
  .dropzone strong, .dropzone small { display: block; }
  .dropzone strong { color: inherit; font-size: 10px; }
  .dropzone small { margin-top: 4px; color: #62677e; font-size: 9px; }
  .empty-mods { display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 210px; border: 1px dashed var(--line); border-radius: 15px; color: #80849e; background: rgba(255, 255, 255, 0.012); text-align: center; }
  .empty-mods > img { width: 110px; height: 110px; margin-bottom: 10px; object-fit: contain; image-rendering: pixelated; filter: drop-shadow(0 8px 10px rgba(0, 0, 0, 0.45)); animation: astra-bob 3.6s ease-in-out infinite; }
  .empty-mods strong { color: #d0d3d5; font-size: 12px; }
  .empty-mods small { margin-top: 6px; color: #858b84; font-size: 10px; }
  .text-button { margin-top: 12px; border: 0; color: #d5d8da; background: transparent; font-size: 10px; }
  .modal-backdrop { position: fixed; z-index: 20; inset: 0; display: grid; place-items: center; padding: 20px; background: rgba(4, 5, 11, 0.72); backdrop-filter: blur(10px); }
  .modal-backdrop.danger { background: rgba(20, 6, 12, 0.72); }
  .modal { width: min(430px, 100%); padding: 23px; border: 1px solid rgba(255, 255, 255, 0.12); border-radius: 18px; background: #202324; box-shadow: 0 25px 90px rgba(0, 0, 0, 0.5); }
  .delete-modal { text-align: left; border-color: rgba(255,113,134,0.25); }
  .delete-icon { display: grid; place-items: center; width: 42px; height: 42px; margin-bottom: 12px; border-radius: 12px; color: #ff8fa1; background: rgba(255,113,134,0.12); }
  .delete-modal h2 { margin: 6px 0 8px; font-size: 18px; }
  .delete-modal p { margin: 0; color: #8b90a8; font-size: 10px; line-height: 1.5; }
  .delete-path { display: block; margin-top: 10px; padding: 8px 10px; border: 1px solid rgba(255,255,255,0.08); border-radius: 8px; color: #ffd0d7; background: rgba(0,0,0,0.3); font-family: ui-monospace, Consolas, monospace; font-size: 9px; word-break: break-all; }
  .delete-warn { display: flex; gap: 7px; margin-top: 10px; padding: 9px 10px; border-radius: 9px; color: #9aa0b8; background: rgba(255,209,102,0.06); font-size: 9px; line-height: 1.5; }
  .modal-heading { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 22px; }
  .modal-heading h2 { margin-top: 6px; color: #e5e7e8; font-size: 20px; }
  .icon-button { display: inline-flex; align-items: center; justify-content: center; width: 30px; height: 29px; border: 1px solid var(--line); border-radius: 8px; color: #aeb3b6; background: rgba(255, 255, 255, 0.035); }
  .icon-button:hover { color: #fff; background: rgba(255, 255, 255, 0.09); }
  .modal label { display: block; margin-bottom: 14px; color: #a4aaad; font-size: 10px; }
  .modal input { display: block; width: 100%; height: 39px; margin-top: 7px; padding: 0 11px; border: 1px solid var(--line); border-radius: 9px; outline: 0; color: #e9e8f3; background: rgba(255, 255, 255, 0.045); font-size: 11px; }
  .modal input::placeholder { color: #72787c; }
  .form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
  .file-hint { display: flex; align-items: flex-start; gap: 8px; margin: 2px 0 22px; padding: 10px; border-radius: 9px; color: #858b84; background: rgba(157, 175, 159, 0.05); font-size: 9px; line-height: 1.45; }
  .modal-actions { display: flex; justify-content: flex-end; gap: 9px; margin-top: 18px; }
  @media (max-width: 760px) {
    .view-heading { align-items: flex-start; flex-direction: column; }
    .heading-actions { width: 100%; }
    .heading-actions button { flex: 1; }
    .stats-row { grid-template-columns: 1fr 1fr; }
    .profile-chip { grid-column: 1 / -1; }
    .astra-hero { grid-template-columns: 1fr; }
    .astra-side { border-left: 0; border-top: 1px solid rgba(255,255,255,0.07); padding-left: 0; padding-top: 12px; }
  }
  @media (max-width: 650px) {
    .modrinth-results, .recommended-grid { grid-template-columns: 1fr; }
    .modrinth-topline { align-items: flex-start; flex-direction: column; }
    .installed-head { flex-direction: column; align-items: stretch; }
    .search-box { width: 100%; }
    .mod-kind { display: none; }
  }
</style>
