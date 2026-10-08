<script lang="ts">
  import { onMount } from 'svelte';
  import Icon from './Icon.svelte';
  import { chooseModpackFile, importModpackFile, installModpack, listenForModpackProgress, searchModpacks, type ModpackHit, type ModpackProgress } from '../api';
  import { notify } from '../notifications';
  import type { Profile } from '../types';

  export let onClose: () => void = () => undefined;
  export let onInstalled: (profile: Profile) => void = () => undefined;

  let query = '';
  let results: ModpackHit[] = [];
  let searching = false;
  let installing = '';
  let progress: ModpackProgress | null = null;
  let error = '';

  async function search() {
    searching = true;
    error = '';
    try {
      results = await searchModpacks(query.trim());
    } catch (reason) {
      error = String(reason);
    } finally {
      searching = false;
    }
  }

  async function run(id: string, task: () => Promise<Profile>) {
    installing = id;
    error = '';
    progress = { label: 'Przygotowuję…', detail: '', progress: 0, done: false };
    try {
      const profile = await task();
      notify('Modpack zainstalowany', `${profile.name} (${profile.loader} ${profile.version}) jest gotowy do gry.`, 'success');
      onInstalled(profile);
      onClose();
    } catch (reason) {
      error = String(reason);
      progress = null;
    } finally {
      installing = '';
    }
  }

  async function importFile() {
    const path = await chooseModpackFile();
    if (path) await run('file', () => importModpackFile(path));
  }

  function formatDownloads(value: number) {
    return value >= 1_000_000 ? `${(value / 1_000_000).toFixed(1)} mln` : value >= 1000 ? `${Math.round(value / 1000)} tys.` : String(value);
  }

  onMount(() => {
    void search();
    let unlisten: (() => void) | null = null;
    void listenForModpackProgress((next) => (progress = next)).then((fn) => (unlisten = fn));
    return () => unlisten?.();
  });
</script>

<div class="backdrop" role="presentation" on:click={(event) => event.currentTarget === event.target && !installing && onClose()}>
  <div class="modal" role="dialog" aria-modal="true" aria-label="Zainstaluj modpack">
    <header>
      <div class="title"><span class="icon"><Icon name="archive" size={20} /></span><div><h2>Zainstaluj modpack</h2><p>Gotowe paczki z Modrinth albo własny plik .mrpack — jeden klik tworzy cały profil.</p></div></div>
      <button class="close" on:click={onClose} disabled={installing !== ''} aria-label="Zamknij"><Icon name="x" size={17} /></button>
    </header>

    {#if installing && progress}
      <div class="progress">
        <div class="progress-head"><strong>{progress.label}</strong><b>{progress.progress}%</b></div>
        <div class="track"><span style={`width: ${progress.progress}%`}></span></div>
        <small>{progress.detail}</small>
      </div>
    {:else}
      <div class="toolbar">
        <form class="search" on:submit|preventDefault={search}>
          <Icon name="search" size={16} />
          <input bind:value={query} placeholder="np. Fabulously Optimized, Cobblemon, Create" aria-label="Szukaj modpacków" />
          <button type="submit" disabled={searching}>{searching ? 'Szukam…' : 'Szukaj'}</button>
        </form>
        <button class="file" on:click={() => void importFile()}><Icon name="upload" size={15} /> Plik .mrpack</button>
      </div>
      {#if error}<p class="error"><Icon name="warning" size={14} /> {error}</p>{/if}
      <div class="results">
        {#each results as pack, index (pack.projectId)}
          <article style={`--i: ${index}`}>
            {#if pack.iconUrl}<img src={pack.iconUrl} alt="" />{:else}<span class="placeholder"><Icon name="archive" size={20} /></span>{/if}
            <div class="copy">
              <strong>{pack.title}</strong>
              <span>{pack.description}</span>
              <small>{formatDownloads(pack.downloads)} pobrań{#if pack.versions.length} · MC {pack.versions[pack.versions.length - 1]}{/if}{#if pack.categories.length} · {pack.categories.slice(0, 3).join(', ')}{/if}</small>
            </div>
            <button class="install" disabled={installing !== ''} on:click={() => void run(pack.projectId, () => installModpack(pack.projectId))}><Icon name="download" size={14} strokeWidth={2.4} /> Zainstaluj</button>
          </article>
        {:else}
          {#if !searching}<p class="empty">Brak wyników — spróbuj innej nazwy.</p>{/if}
        {/each}
      </div>
    {/if}
  </div>
</div>

<style>
  .backdrop { position: fixed; z-index: 45; inset: 0; display: grid; place-items: center; padding: 24px; background: rgba(4, 5, 6, 0.75); backdrop-filter: blur(10px); animation: ui-fade 200ms ease both; }
  .modal { display: flex; flex-direction: column; width: min(760px, 100%); max-height: min(720px, calc(100vh - 48px)); overflow: hidden; border: 1px solid var(--border-strong); border-radius: 18px; background: var(--surface); box-shadow: 0 30px 90px rgba(0, 0, 0, 0.6); animation: ui-pop 300ms var(--ease-spring) both; }
  header { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding: 20px 20px 14px; border-bottom: 1px solid var(--border); background: linear-gradient(180deg, rgba(31, 181, 168, 0.1), transparent); }
  .title { display: flex; gap: 12px; }
  .icon { display: grid; place-items: center; width: 42px; height: 42px; flex: 0 0 auto; border-radius: 11px; color: #fff; background: linear-gradient(145deg, #5fe0d2, #1fb5a8); box-shadow: inset 0 -3px 0 rgba(0, 0, 0, 0.25); }
  h2 { margin: 0 0 4px; color: #fff; font-size: 19px; font-weight: 800; }
  header p { margin: 0; color: #a0a5a9; font-size: 12px; }
  .close { display: grid; place-items: center; width: 34px; height: 34px; border: 2px solid var(--border); border-radius: 9px; color: #c7cacd; background: var(--surface-2); }
  .toolbar { display: flex; gap: 8px; padding: 14px 20px 0; }
  .search { display: flex; flex: 1; align-items: center; gap: 8px; height: 42px; padding: 0 5px 0 12px; border: 2px solid var(--border); border-radius: 10px; color: #8d9296; background: var(--surface-2); }
  .search:focus-within { border-color: #1fb5a8; }
  .search input { flex: 1; min-width: 0; border: 0; outline: 0; color: #fff; background: transparent; font-size: 13px; }
  .search button, .file { height: 32px; padding: 0 12px; border: 0; border-radius: 7px; color: #fff; background: #1fb5a8; font-size: 12px; font-weight: 800; }
  .file { display: inline-flex; align-items: center; gap: 6px; height: 42px; border: 2px solid var(--border); background: var(--surface-2); }
  .file:hover { border-color: var(--border-strong); }
  .results { display: flex; flex-direction: column; gap: 8px; padding: 14px 20px 20px; overflow-y: auto; }
  article { display: flex; align-items: center; gap: 12px; padding: 10px 12px; border: 1px solid var(--border); border-radius: 12px; background: var(--surface-2); animation: ui-rise 360ms var(--ease-out) both; animation-delay: calc(var(--i) * 30ms); transition: border-color 160ms ease; }
  article:hover { border-color: rgba(31, 181, 168, 0.6); }
  article img, .placeholder { width: 52px; height: 52px; flex: 0 0 auto; border-radius: 10px; object-fit: cover; }
  .placeholder { display: grid; place-items: center; color: #6f7579; background: #202326; }
  .copy { flex: 1; min-width: 0; }
  .copy strong { display: block; color: #fff; font-size: 14px; }
  .copy span { display: -webkit-box; margin: 2px 0 3px; overflow: hidden; color: #a0a5a9; font-size: 12px; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
  .copy small { color: #6f7579; font-size: 11px; }
  .install { display: inline-flex; align-items: center; gap: 6px; height: 36px; padding: 0 12px; border: 2px solid var(--green-light); border-radius: 8px; color: #fff; background: linear-gradient(180deg, #2fcf5a, #1c9b3f); box-shadow: 0 3px 0 var(--green-dark); font-size: 12px; font-weight: 800; transition: transform 120ms ease, filter 120ms ease; }
  .install:hover:not(:disabled) { filter: brightness(1.1); transform: translateY(-1px); }
  .install:disabled { opacity: 0.5; }
  .progress { display: flex; flex-direction: column; gap: 10px; padding: 34px 24px 40px; }
  .progress-head { display: flex; justify-content: space-between; color: #fff; font-size: 15px; }
  .progress-head b { color: #5fe0d2; }
  .track { height: 12px; overflow: hidden; border-radius: 6px; background: #2a2d30; }
  .track span { display: block; height: 100%; border-radius: inherit; background: linear-gradient(90deg, #1fb5a8, #5fe0d2); box-shadow: 0 0 14px rgba(31, 181, 168, 0.5); transition: width 300ms ease; }
  .progress small { overflow: hidden; color: #8d9296; font-size: 12px; text-overflow: ellipsis; white-space: nowrap; }
  .error { display: flex; gap: 7px; margin: 12px 20px 0; color: #ff8a98; font-size: 12px; }
  .empty { margin: 20px 0; color: #8d9296; text-align: center; }
</style>
