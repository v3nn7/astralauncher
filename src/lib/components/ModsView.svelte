<script lang="ts">
  import { onMount } from 'svelte';
  import Icon from './Icon.svelte';
  import SelectMenu from './SelectMenu.svelte';
  import astraLogo from '../../assets/astra-logo.png';
  import { searchModrinth as searchModrinthApi } from '../api';
  import type { AddModInput, ModInfo, ModrinthProject, Profile } from '../types';

  export let profile: Profile;
  export let onToggleMod: (modId: string) => void = () => undefined;
  export let onAddMod: (input: AddModInput) => void = () => undefined;
  export let onRemoveMod: (modId: string) => void = () => undefined;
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

  $: filteredMods = profile.mods.filter((mod) => `${mod.name} ${mod.version} ${mod.source}`.toLowerCase().includes(query.toLowerCase()));
  $: enabledCount = profile.mods.filter((mod) => mod.enabled).length;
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
    const colors = ['#9b8cff', '#54e0bb', '#ffad68', '#6fa8ff', '#ef7490'];
    return colors[mod.name.length % colors.length];
  }
</script>

<div class="mods-view page-enter">
  <div class="view-heading">
    <div>
      <span class="section-kicker">MODYFIKACJE</span>
      <h1>Menedżer modów</h1>
      <p>Dodawaj pliki .jar lub wyszukuj mody bez wychodzenia z launchera.</p>
    </div>
    <button class="primary-button" on:click={() => (showAdd = true)}><Icon name="plus" size={16} /> Dodaj mod</button>
  </div>

  <div class="mod-toolbar">
    <div class="mod-profile"><span class="mod-profile-icon"><Icon name="layers" size={16} /></span><span><small>EDYCJA PROFILU</small><strong>{profile.name}</strong></span><Icon name="chevron-down" size={15} /></div>
    <div class="toolbar-spacer"></div>
    <label class="search-box"><Icon name="search" size={15} /><input bind:value={query} placeholder="Szukaj w modach" aria-label="Szukaj w modach" /></label>
    <button class="toolbar-icon" aria-label="Odśwież listę modów"><Icon name="refresh" size={16} /></button>
  </div>

  <div class="mod-summary"><div><strong>{enabledCount}</strong><span>aktywne</span></div><div><strong>{profile.mods.length}</strong><span>zainstalowane</span></div><div class="mod-summary-spacer"></div><span class="loader-label"><span></span>{profile.loader} {profile.version}</span></div>

  <section class="modrinth-panel">
    <div class="modrinth-topline">
      <div class="modrinth-brand"><span class="modrinth-mark"><Icon name="search" size={15} /></span><span><small>MODRINTH</small><strong>Szukaj modów do tej instancji</strong></span></div>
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
    <div class="recommendations-scroll" aria-label="Polecane mody">
      <article class="astra-mod-card">
        <div class="astra-mod-art"><img src={astraLogo} alt="Astra" /></div>
        <div class="astra-mod-copy"><strong>Astra Client</strong><span>Kosmiczne menu, logo Astra, usunięte Realms i animowany suwak wyjścia.</span><small>WBUDOWANY • Fabric • {profile.version}</small></div>
        <span class="builtin-badge"><Icon name="check" size={12} /> Wbudowany</span>
      </article>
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
    </div>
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

  {#if filteredMods.length > 0}
    <div class="mod-list">
      {#each filteredMods as mod}
        <article class:disabled={!mod.enabled} class="mod-row">
          <div class="mod-art" style={`--accent: ${modAccent(mod)}`}><Icon name="package" size={19} /></div>
          <div class="mod-info"><strong>{mod.name}</strong><span>{mod.source} <i>•</i> v{mod.version}</span></div>
          <span class="mod-kind">{mod.source === 'Lokalny plik' ? 'LOKALNY' : 'COMMUNITY'}</span>
          <button class:checked={mod.enabled} class="toggle" on:click={() => onToggleMod(mod.id)} aria-label={`${mod.enabled ? 'Wyłącz' : 'Włącz'} ${mod.name}`}><span></span></button>
          <button class="mod-remove" on:click={() => onRemoveMod(mod.id)} aria-label={`Usuń ${mod.name}`}><Icon name="trash" size={15} /></button>
        </article>
      {/each}
    </div>
  {:else}
    <div class="empty-mods"><span><Icon name={query ? 'search' : 'package'} size={23} /></span><strong>{query ? 'Brak wyników' : 'Ten profil nie ma jeszcze modów'}</strong><small>{query ? 'Spróbuj innej nazwy lub wyczyść wyszukiwanie.' : 'Dodaj pierwszy mod, aby rozbudować swoją instancję.'}</small>{#if query}<button class="text-button" on:click={() => (query = '')}>Wyczyść wyszukiwanie</button>{/if}</div>
  {/if}

  <button class="dropzone" on:click={onPickMod}><span class="drop-icon"><Icon name="upload" size={19} /></span><span><strong>Wybierz plik .jar z komputera</strong><small>albo dodaj wpis moda ręcznie</small></span><Icon name="plus" size={17} /></button>

  {#if showAdd}
    <div class="modal-backdrop" role="presentation" on:click={(event) => event.currentTarget === event.target && (showAdd = false)}>
      <form class="modal" on:submit|preventDefault={createMod}>
        <div class="modal-heading"><div><span class="section-kicker">NOWY MOD</span><h2>Dodaj do profilu</h2></div><button type="button" class="icon-button" on:click={() => (showAdd = false)} aria-label="Zamknij"><Icon name="x" size={17} /></button></div>
        <label>Nazwa moda<input bind:value={name} placeholder="np. FerriteCore" /></label>
        <div class="form-row"><label>Wersja<input bind:value={version} placeholder="np. 7.1.0" /></label><label>Źródło<SelectMenu value={source} options={['Modrinth', 'CurseForge', 'Lokalny plik']} ariaLabel="Źródło moda" onChange={(next) => (source = next)} /></label></div>
        <div class="file-hint"><Icon name="info" size={14} /><span>Wyszukiwanie i pobieranie z Modrinth działa dla wersji i loadera aktywnego profilu.</span></div>
        <div class="modal-actions"><button type="button" class="secondary-button" on:click={() => (showAdd = false)}>Anuluj</button><button type="submit" class="primary-button" disabled={!name.trim()}><Icon name="plus" size={15} /> Dodaj mod</button></div>
      </form>
    </div>
  {/if}
</div>

<style>
  .mods-view { display: flex; flex-direction: column; gap: 19px; }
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
  .mod-toolbar { display: flex; align-items: center; gap: 10px; padding: 10px; border: 1px solid var(--line); border-radius: 14px; background: rgba(18, 20, 34, 0.7); }
  .mod-profile { display: flex; align-items: center; gap: 9px; min-width: 230px; padding: 3px 6px; color: #777b94; }
  .mod-profile-icon { display: grid; place-items: center; width: 31px; height: 31px; border-radius: 9px; color: var(--purple-bright); background: rgba(155, 140, 255, 0.13); }
  .mod-profile span:nth-child(2) { flex: 1; min-width: 0; }
  .mod-profile small, .mod-profile strong { display: block; }
  .mod-profile small { margin-bottom: 2px; color: #676b83; font-size: 7px; font-weight: 800; letter-spacing: 0.13em; }
  .mod-profile strong { overflow: hidden; color: #d7d6e4; font-size: 11px; text-overflow: ellipsis; white-space: nowrap; }
  .toolbar-spacer { flex: 1; }
  .search-box { display: flex; align-items: center; gap: 7px; width: 190px; height: 32px; padding: 0 9px; border: 1px solid var(--line); border-radius: 8px; color: #6e738d; background: rgba(255, 255, 255, 0.025); }
  .search-box input { width: 100%; border: 0; outline: 0; color: #dcdbe9; background: transparent; font-size: 10px; }
  .search-box input::placeholder { color: #646981; }
  .toolbar-icon { display: grid; place-items: center; width: 32px; height: 32px; border: 1px solid var(--line); border-radius: 8px; color: #7c819b; background: rgba(255, 255, 255, 0.025); }
  .toolbar-icon:hover { color: #c4bfff; background: rgba(155, 140, 255, 0.08); }
  .mod-summary { display: flex; align-items: center; gap: 26px; padding: 0 5px; }
  .mod-summary > div:not(.mod-summary-spacer) strong, .mod-summary > div:not(.mod-summary-spacer) span { display: block; }
  .mod-summary strong { color: #e2e1ed; font-size: 18px; line-height: 1; }
  .mod-summary > div:not(.mod-summary-spacer) span { margin-top: 3px; color: #6f738c; font-size: 9px; }
  .mod-summary-spacer { flex: 1; }
  .loader-label { display: inline-flex; align-items: center; gap: 6px; color: #8589a3; font-size: 9px; }
  .loader-label span { width: 6px; height: 6px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 7px var(--mint); }
  .modrinth-panel { display: flex; flex-direction: column; gap: 11px; padding: 14px; border: 1px solid rgba(84, 224, 187, 0.16); border-radius: 15px; background: linear-gradient(125deg, rgba(84, 224, 187, 0.07), rgba(18, 20, 34, 0.74) 48%); }
  .modrinth-topline { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
  .modrinth-brand { display: flex; align-items: center; gap: 9px; }
  .modrinth-brand > span:last-child { display: flex; flex-direction: column; gap: 3px; }
  .modrinth-brand small { color: #6f9d92; font-size: 7px; font-weight: 850; letter-spacing: 0.15em; }
  .modrinth-brand strong { color: #d7eee8; font-size: 11px; font-weight: 650; }
  .modrinth-mark { display: grid; place-items: center; width: 30px; height: 30px; border-radius: 9px; color: var(--mint); background: rgba(84, 224, 187, 0.13); }
  .modrinth-context { color: #70868b; font-size: 9px; }
  .modrinth-search { display: flex; align-items: center; gap: 8px; height: 38px; padding-left: 11px; border: 1px solid rgba(84, 224, 187, 0.18); border-radius: 10px; color: #75968f; background: rgba(5, 16, 19, 0.3); }
  .modrinth-search input { min-width: 0; flex: 1; border: 0; outline: 0; color: #e0f5ef; background: transparent; font-size: 10px; }
  .modrinth-search input::placeholder { color: #5f777a; }
  .modrinth-search button, .result-install { height: 28px; padding: 0 11px; border: 1px solid rgba(84, 224, 187, 0.26); border-radius: 7px; color: #baf2e3; background: rgba(84, 224, 187, 0.12); font-size: 9px; font-weight: 750; }
  .modrinth-search button:hover:not(:disabled), .result-install:hover:not(:disabled) { background: rgba(84, 224, 187, 0.22); }
  .modrinth-search button:disabled, .result-install:disabled { cursor: wait; opacity: 0.45; }
  .modrinth-error { display: flex; align-items: center; gap: 7px; color: #ffb5c1; font-size: 9px; }
  .recommendations-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 12px; margin-top: 3px; }
  .recommendations-heading > div { display: flex; flex-direction: column; gap: 4px; }
  .recommendations-heading strong { color: #d6e9e4; font-size: 10px; font-weight: 650; }
  .recommendations-kicker { display: inline-flex; align-items: center; gap: 4px; color: #71b9a9; font-size: 7px; font-weight: 850; letter-spacing: 0.14em; }
  .recommendations-refresh { display: inline-flex; align-items: center; gap: 5px; padding: 4px 0; border: 0; color: #74a69d; background: transparent; font-size: 8px; }
  .recommendations-refresh:hover:not(:disabled) { color: #baf2e3; }
  .recommendations-refresh:disabled { cursor: wait; opacity: 0.55; }
  .recommendations-scroll { display: flex; flex-direction: column; gap: 8px; max-height: 246px; padding: 1px 5px 1px 0; overflow-y: auto; overscroll-behavior: contain; scrollbar-color: rgba(84, 224, 187, 0.42) transparent; scrollbar-gutter: stable; scrollbar-width: thin; }
  .recommendations-scroll::-webkit-scrollbar { width: 6px; }
  .recommendations-scroll::-webkit-scrollbar-track { background: transparent; }
  .recommendations-scroll::-webkit-scrollbar-thumb { border: 1px solid rgba(8, 10, 21, 0.5); border-radius: 8px; background: rgba(84, 224, 187, 0.38); }
  .recommendations-scroll::-webkit-scrollbar-thumb:hover { background: rgba(84, 224, 187, 0.65); }
  .astra-mod-card { display: flex; align-items: center; gap: 10px; padding: 9px; border: 1px solid rgba(155, 140, 255, 0.2); border-radius: 11px; background: linear-gradient(100deg, rgba(155, 140, 255, 0.13), rgba(84, 224, 187, 0.05)); }
  .astra-mod-art { display: grid; place-items: center; width: 46px; height: 36px; flex: 0 0 auto; overflow: hidden; border-radius: 9px; background: rgba(8, 10, 21, 0.52); }
  .astra-mod-art img { width: 40px; height: 23px; object-fit: contain; filter: drop-shadow(0 0 8px rgba(155, 140, 255, 0.42)); }
  .astra-mod-copy { min-width: 0; flex: 1; }
  .astra-mod-copy strong, .astra-mod-copy span, .astra-mod-copy small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .astra-mod-copy strong { color: #eeeaff; font-size: 10px; }
  .astra-mod-copy span { margin-top: 3px; color: #9493b2; font-size: 8px; }
  .astra-mod-copy small { margin-top: 4px; color: #aaa2ee; font-size: 7px; font-weight: 800; letter-spacing: 0.08em; }
  .builtin-badge { display: inline-flex; align-items: center; gap: 4px; flex: 0 0 auto; padding: 5px 7px; border: 1px solid rgba(155, 140, 255, 0.22); border-radius: 6px; color: #c8c1ff; background: rgba(155, 140, 255, 0.09); font-size: 7px; font-weight: 800; }
  .recommended-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 7px; }
  .recommended-card { display: flex; align-items: center; gap: 8px; min-width: 0; padding: 8px; border: 1px solid rgba(255, 255, 255, 0.06); border-radius: 10px; background: rgba(11, 16, 25, 0.42); transition: 180ms ease; }
  .recommended-card:hover { border-color: rgba(84, 224, 187, 0.24); background: rgba(14, 25, 31, 0.58); transform: translateY(-1px); }
  .recommended-card > img, .recommended-card > .result-placeholder { display: grid; place-items: center; width: 32px; height: 32px; flex: 0 0 auto; border-radius: 8px; object-fit: cover; color: #81d9c1; background: rgba(84, 224, 187, 0.11); }
  .recommended-copy { min-width: 0; flex: 1; }
  .recommended-copy strong, .recommended-copy span, .recommended-copy small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .recommended-copy strong { color: #e4eee9; font-size: 9px; }
  .recommended-copy span { margin-top: 3px; color: #798b8e; font-size: 8px; }
  .recommended-copy small { margin-top: 3px; color: #5f8981; font-size: 7px; }
  .recommendation-note { display: flex; align-items: center; gap: 6px; color: #768d92; font-size: 8px; }
  .recommendation-loading { display: flex; align-items: center; gap: 5px; color: #789b94; font-size: 8px; }
  .recommendation-loading span { width: 4px; height: 4px; border-radius: 50%; background: var(--mint); animation: recommendation-pulse 900ms ease-in-out infinite; }
  .recommendation-loading span:nth-child(2) { animation-delay: 140ms; }
  .recommendation-loading span:nth-child(3) { animation-delay: 280ms; }
  @keyframes recommendation-pulse { 0%, 100% { opacity: 0.3; transform: translateY(0); } 50% { opacity: 1; transform: translateY(-2px); } }
  .modrinth-results { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 7px; }
  .modrinth-result { display: flex; align-items: center; gap: 9px; min-width: 0; padding: 8px; border: 1px solid rgba(255, 255, 255, 0.06); border-radius: 10px; background: rgba(11, 16, 25, 0.42); }
  .modrinth-result > img, .result-placeholder { display: grid; place-items: center; width: 34px; height: 34px; flex: 0 0 auto; border-radius: 8px; object-fit: cover; color: #81d9c1; background: rgba(84, 224, 187, 0.11); }
  .result-copy { min-width: 0; flex: 1; }
  .result-copy strong, .result-copy span, .result-copy small { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  .result-copy strong { color: #e4eee9; font-size: 10px; }
  .result-copy span { margin-top: 3px; color: #798b8e; font-size: 8px; }
  .result-copy small { margin-top: 4px; color: #5f8981; font-size: 7px; }
  .result-install { flex: 0 0 auto; }
  .mod-list { display: flex; flex-direction: column; gap: 8px; }
  .mod-row { display: flex; align-items: center; gap: 12px; min-height: 67px; padding: 10px 12px; border: 1px solid var(--line); border-radius: 13px; background: rgba(18, 20, 34, 0.65); transition: 180ms ease; }
  .mod-row:hover { border-color: rgba(155, 140, 255, 0.24); background: rgba(27, 28, 47, 0.78); }
  .mod-row.disabled { opacity: 0.52; }
  .mod-art { display: grid; place-items: center; width: 39px; height: 39px; flex: 0 0 auto; border-radius: 11px; color: var(--accent); background: color-mix(in srgb, var(--accent) 12%, transparent); }
  .mod-info { min-width: 0; flex: 1; }
  .mod-info strong, .mod-info span { display: block; }
  .mod-info strong { overflow: hidden; color: #dedde9; font-size: 12px; font-weight: 650; text-overflow: ellipsis; white-space: nowrap; }
  .mod-info span { margin-top: 5px; color: #777b94; font-size: 9px; }
  .mod-info i { margin: 0 3px; color: #4f546c; font-style: normal; }
  .mod-kind { padding: 5px 7px; border-radius: 5px; color: #747b8f; background: rgba(255, 255, 255, 0.04); font-size: 7px; font-weight: 800; letter-spacing: 0.09em; }
  .toggle { position: relative; width: 32px; height: 18px; padding: 0; border: 0; border-radius: 10px; background: #303349; transition: 180ms ease; }
  .toggle span { position: absolute; top: 3px; left: 3px; width: 12px; height: 12px; border-radius: 50%; background: #8a8da4; transition: 180ms ease; }
  .toggle.checked { background: rgba(84, 224, 187, 0.35); }
  .toggle.checked span { left: 17px; background: var(--mint); box-shadow: 0 0 8px rgba(84, 224, 187, 0.65); }
  .mod-remove { display: grid; place-items: center; width: 26px; height: 26px; border: 0; border-radius: 7px; color: #62677f; background: transparent; }
  .mod-remove:hover { color: var(--danger); background: rgba(255, 113, 134, 0.09); }
  .dropzone { display: flex; align-items: center; gap: 11px; width: 100%; padding: 13px 15px; border: 1px dashed rgba(155, 140, 255, 0.24); border-radius: 13px; color: #8a8da5; background: rgba(155, 140, 255, 0.025); text-align: left; transition: 180ms ease; }
  .dropzone:hover { border-color: rgba(155, 140, 255, 0.55); color: #d1cdff; background: rgba(155, 140, 255, 0.07); }
  .drop-icon { display: grid; place-items: center; width: 30px; height: 30px; border-radius: 9px; color: #a59dff; background: rgba(155, 140, 255, 0.12); }
  .dropzone span:nth-child(2) { flex: 1; }
  .dropzone strong, .dropzone small { display: block; }
  .dropzone strong { color: inherit; font-size: 10px; }
  .dropzone small { margin-top: 4px; color: #62677e; font-size: 9px; }
  .dropzone :global(svg:last-child) { color: #777b95; }
  .empty-mods { display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 210px; border: 1px dashed var(--line); border-radius: 15px; color: #80849e; background: rgba(255, 255, 255, 0.012); text-align: center; }
  .empty-mods > span { display: grid; place-items: center; width: 42px; height: 42px; margin-bottom: 12px; border-radius: 13px; color: #a59dff; background: rgba(155, 140, 255, 0.1); }
  .empty-mods strong { color: #d0cfdf; font-size: 12px; }
  .empty-mods small { margin-top: 6px; color: #6d718a; font-size: 10px; }
  .text-button { margin-top: 12px; border: 0; color: #aaa3ff; background: transparent; font-size: 10px; }
  .modal-backdrop { position: fixed; z-index: 20; inset: 0; display: grid; place-items: center; padding: 20px; background: rgba(4, 5, 11, 0.72); backdrop-filter: blur(10px); }
  .modal { width: min(430px, 100%); padding: 23px; border: 1px solid rgba(255, 255, 255, 0.12); border-radius: 18px; background: #17182a; box-shadow: 0 25px 90px rgba(0, 0, 0, 0.5); }
  .modal-heading { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 22px; }
  .modal-heading h2 { margin-top: 6px; color: #f3f1ff; font-size: 20px; }
  .icon-button { display: inline-flex; align-items: center; justify-content: center; width: 30px; height: 29px; border: 1px solid var(--line); border-radius: 8px; color: #a5a8be; background: rgba(255, 255, 255, 0.035); }
  .icon-button:hover { color: #fff; background: rgba(255, 255, 255, 0.09); }
  .modal label { display: block; margin-bottom: 14px; color: #9a9db5; font-size: 10px; }
  .modal input { display: block; width: 100%; height: 39px; margin-top: 7px; padding: 0 11px; border: 1px solid var(--line); border-radius: 9px; outline: 0; color: #e9e8f3; background: rgba(255, 255, 255, 0.045); font-size: 11px; }
  .modal input::placeholder { color: #5f637a; }
  .form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
  .file-hint { display: flex; align-items: flex-start; gap: 8px; margin: 2px 0 22px; padding: 10px; border-radius: 9px; color: #777c98; background: rgba(84, 224, 187, 0.05); font-size: 9px; line-height: 1.45; }
  .file-hint :global(svg:first-child) { flex: 0 0 auto; color: var(--mint); }
  .modal-actions { display: flex; justify-content: flex-end; gap: 9px; }
  @media (max-width: 650px) { .view-heading { align-items: flex-start; flex-direction: column; } .mod-toolbar { flex-wrap: wrap; } .mod-profile { width: 100%; } .toolbar-spacer { display: none; } .search-box { flex: 1; } .mod-kind { display: none; } .modrinth-results, .recommended-grid { grid-template-columns: 1fr; } .modrinth-topline { align-items: flex-start; flex-direction: column; } .builtin-badge { display: none; } }
</style>
