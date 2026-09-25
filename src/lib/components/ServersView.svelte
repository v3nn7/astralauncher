<script lang="ts">
  import { onMount } from 'svelte';
  import Icon from './Icon.svelte';
  import { pinnedServers, type ServerInfo } from '../types';
  import serverBanner from '../../assets/server-default.webp';
  import emptyServers from '../../assets/empty-servers.webp';

  export let profileName = '';
  export let profileVersion = '';
  export let authenticated = false;
  export let isLaunching = false;
  export let onJoin: (address: string) => void = () => undefined;

  let copiedAddress = '';
  let customServers: ServerInfo[] = [];
  let showAdd = false;
  let name = '';
  let address = '';
  let description = '';
  let formError = '';

  const storageKey = 'astra.custom-servers.v1';
  const serverColors = ['#4c91ef', '#a35cff', '#2fcf5a', '#e0314b', '#1fb5a8', '#f6a338'];

  onMount(() => {
    try {
      const stored = JSON.parse(localStorage.getItem(storageKey) || '[]');
      if (Array.isArray(stored)) {
        customServers = stored.filter((server): server is ServerInfo =>
          server && typeof server.id === 'string' && typeof server.name === 'string'
          && typeof server.address === 'string' && typeof server.description === 'string'
          && server.id.startsWith('custom-')
        );
      }
    } catch {
      customServers = [];
    }
  });

  function openAdd() {
    name = '';
    address = '';
    description = '';
    formError = '';
    showAdd = true;
  }

  function serverCountLabel(count: number) {
    const lastTwo = count % 100;
    const last = count % 10;
    if (count === 1) return 'serwer';
    if (last >= 2 && last <= 4 && (lastTwo < 12 || lastTwo > 14)) return 'serwery';
    return 'serwerów';
  }

  function saveCustomServers(next: ServerInfo[]) {
    customServers = next;
    try {
      localStorage.setItem(storageKey, JSON.stringify(next));
    } catch {
      formError = 'Nie udało się zapisać listy w pamięci launchera.';
    }
  }

  function addServer() {
    const cleanName = name.trim();
    const cleanAddress = address.trim();
    const cleanDescription = description.trim();
    const match = /^(?:\[[0-9a-fA-F:]+\]|[a-zA-Z0-9](?:[a-zA-Z0-9.-]*[a-zA-Z0-9])?)(?::(\d{1,5}))?$/.exec(cleanAddress);
    const port = match?.[1] ? Number(match[1]) : null;

    if (cleanName.length < 2 || cleanName.length > 32) {
      formError = 'Nazwa serwera powinna mieć od 2 do 32 znaków.';
      return;
    }
    if (cleanAddress.length > 255 || !match || (port !== null && (port < 1 || port > 65535))) {
      formError = 'Wpisz poprawny adres, np. play.example.com albo mc.example.com:25565.';
      return;
    }
    if (customServers.some((server) => server.address.toLowerCase() === cleanAddress.toLowerCase())) {
      formError = 'Ten adres jest już zapisany na liście.';
      return;
    }

    saveCustomServers([...customServers, {
      id: `custom-${crypto.randomUUID()}`,
      name: cleanName,
      address: cleanAddress,
      description: cleanDescription || 'Własny serwer Minecraft Java.',
      color: serverColors[customServers.length % serverColors.length],
      featured: false
    }]);
    if (!formError) showAdd = false;
  }

  function removeServer(id: string) {
    saveCustomServers(customServers.filter((server) => server.id !== id));
  }

  async function copyAddress(address: string) {
    try {
      await navigator.clipboard.writeText(address);
      copiedAddress = address;
      window.setTimeout(() => {
        if (copiedAddress === address) copiedAddress = '';
      }, 2200);
    } catch {
      copiedAddress = '';
    }
  }
</script>

<div class="servers-view">
  <div class="view-heading">
    <div class="heading-title">
      <span class="heading-icon"><Icon name="server" size={22} /></span>
      <div>
        <h1>Serwery</h1>
        <p>Twoja lista serwerów Minecraft Java Edition — {pinnedServers.length + customServers.length} {serverCountLabel(pinnedServers.length + customServers.length)}.</p>
      </div>
    </div>
    <button class="btn-orange" on:click={openAdd}><Icon name="plus" size={16} strokeWidth={2.4} /> Dodaj serwer</button>
  </div>

  <div class="server-grid">
    {#each [...pinnedServers, ...customServers] as server, index (server.id)}
      <article class="server-card" style={`--accent: ${server.color}; --i: ${index}`}>
        <div class="server-banner">
          {#if server.id.startsWith('custom-')}<div class="banner-image" style={`background-image: url(${serverBanner})`}></div><div class="banner-tint"></div>{:else}<div class="banner-pattern"></div>{/if}
          <div class="banner-shine"></div>
          <strong class="banner-name">{server.name.toUpperCase()}</strong>
          <span class="server-badge">{server.featured ? '★ POLECANY' : server.id.startsWith('custom-') ? 'WŁASNY' : 'SERWER'}</span>
          {#if server.id.startsWith('custom-')}
            <button class="remove-server" aria-label={`Usuń ${server.name}`} on:click={() => removeServer(server.id)}><Icon name="trash" size={14} /></button>
          {/if}
        </div>
        <div class="server-body">
          <div class="address-row">
            <span class="online-dot"></span>
            <code title={server.address}>{server.address}</code>
          </div>
          <p>{server.description}</p>
          <div class="server-actions">
            <button class="btn-green" disabled={isLaunching} on:click={() => onJoin(server.address)} title={`Uruchom ${profileName} (${profileVersion}) i połącz z ${server.address}`}>
              <Icon name={isLaunching ? 'refresh' : authenticated ? 'play' : 'link'} size={15} strokeWidth={2.4} />
              {isLaunching ? 'Uruchamianie…' : authenticated ? 'Graj' : 'Zaloguj i graj'}
            </button>
            <button class:copied={copiedAddress === server.address} class="icon-btn" on:click={() => void copyAddress(server.address)} aria-label="Kopiuj adres" title="Kopiuj adres">
              <Icon name={copiedAddress === server.address ? 'check' : 'copy'} size={16} />
            </button>
          </div>
          <small class="join-hint">Wejdziesz przez profil <b>{profileName}</b> · {profileVersion}</small>
        </div>
      </article>
    {/each}

    <button class="add-server-card" style={`--i: ${pinnedServers.length + customServers.length}`} on:click={openAdd}>
      {#if customServers.length === 0}<img class="empty-art" src={emptyServers} alt="" />{:else}<span class="create-plus"><Icon name="plus" size={26} strokeWidth={2.4} /></span>{/if}
      <strong>{customServers.length === 0 ? 'Nie masz jeszcze własnych serwerów' : 'Dodaj własny serwer'}</strong>
      <small>Zapisz adres lokalnie i kopiuj go bez szukania.</small>
    </button>
  </div>

  {#if showAdd}
    <div class="modal-backdrop" role="presentation" on:click={(event) => event.currentTarget === event.target && (showAdd = false)}>
      <form class="modal" on:submit|preventDefault={addServer}>
        <div class="modal-banner"><div class="banner-pattern"></div><strong class="banner-name">{name.trim().toUpperCase() || 'NOWY SERWER'}</strong></div>
        <div class="modal-heading"><div><span class="kicker">MULTIPLAYER</span><h2>Dodaj serwer</h2></div><button type="button" class="icon-btn" on:click={() => (showAdd = false)} aria-label="Zamknij"><Icon name="x" size={17} /></button></div>
        <label>Nazwa<input bind:value={name} maxlength="32" placeholder="np. Survival znajomych" /></label>
        <label>Adres serwera<input bind:value={address} placeholder="play.example.com:25565" autocomplete="off" /></label>
        <label>Opis <span class="optional">(opcjonalnie)</span><input bind:value={description} maxlength="90" placeholder="Krótka notatka o serwerze" /></label>
        {#if formError}<p class="form-error"><Icon name="warning" size={14} />{formError}</p>{/if}
        <div class="modal-actions"><button type="button" class="btn-dark" on:click={() => (showAdd = false)}>Anuluj</button><button type="submit" class="btn-orange"><Icon name="plus" size={15} strokeWidth={2.4} /> Zapisz serwer</button></div>
      </form>
    </div>
  {/if}
</div>

<style>
  .servers-view { display: flex; flex-direction: column; gap: 20px; }

  .view-heading { display: flex; align-items: center; justify-content: space-between; gap: 20px; animation: ui-rise 420ms var(--ease-out) both; }
  .heading-title { display: flex; align-items: center; gap: 14px; }
  .heading-icon { display: grid; place-items: center; width: 50px; height: 50px; border-radius: 12px; color: #fff; background: linear-gradient(145deg, #7fb2ff, #3a73d6); box-shadow: inset 0 -4px 0 rgba(0, 0, 0, 0.25), 0 8px 20px rgba(76, 145, 239, 0.3); transform: rotate(-6deg); }
  h1 { margin: 0 0 4px; color: #fff; font-size: 26px; font-weight: 800; letter-spacing: -0.02em; }
  .view-heading p { margin: 0; color: #a0a5a9; font-size: 13px; }

  .btn-orange, .btn-green, .btn-dark { position: relative; display: inline-flex; align-items: center; justify-content: center; gap: 8px; height: 42px; padding: 0 18px; border-radius: 9px; color: #fff; font-size: 13px; font-weight: 800; transition: transform 120ms ease, box-shadow 120ms ease, filter 160ms ease, border-color 160ms ease; }
  .btn-orange { border: 2px solid var(--orange-light); background: linear-gradient(180deg, #ff9a3c, #f07a1c); box-shadow: 0 4px 0 var(--orange-dark); }
  .btn-orange:hover { filter: brightness(1.1); transform: translateY(-2px); box-shadow: 0 6px 0 var(--orange-dark), 0 0 20px rgba(240, 122, 28, 0.4); }
  .btn-orange:active { transform: translateY(3px); box-shadow: 0 1px 0 var(--orange-dark); }
  .btn-green { border: 2px solid var(--green-light); background: linear-gradient(180deg, #2fcf5a, #1c9b3f); box-shadow: 0 4px 0 var(--green-dark); }
  .btn-green:hover:not(:disabled) { filter: brightness(1.1); transform: translateY(-2px); box-shadow: 0 6px 0 var(--green-dark), 0 0 20px rgba(47, 207, 90, 0.4); }
  .btn-green:active:not(:disabled) { transform: translateY(3px); box-shadow: 0 1px 0 var(--green-dark); }
  .server-actions { display: flex; gap: 8px; }
  .server-actions .btn-green { flex: 1; }
  .btn-green:disabled { cursor: wait; filter: grayscale(0.4); opacity: 0.7; transform: none; }
  .icon-btn.copied { color: #5ee27f; border-color: rgba(47, 207, 90, 0.5); animation: ui-pop 260ms var(--ease-spring); }
  .join-hint { color: #7d8286; font-size: 11px; }
  .join-hint b { color: #b8bcbf; }
  .btn-dark { border: 2px solid var(--border); background: var(--surface-2); }
  .btn-dark:hover { border-color: var(--border-strong); transform: translateY(-2px); }
  .icon-btn { display: grid; place-items: center; width: 38px; height: 38px; padding: 0; border: 2px solid var(--border); border-radius: 9px; color: #b8bcbf; background: var(--surface-2); transition: 160ms ease; }
  .icon-btn:hover { color: #fff; border-color: var(--border-strong); }

  .server-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 16px; }
  .server-card { display: flex; flex-direction: column; overflow: hidden; border: 1px solid var(--border); border-radius: var(--radius); background: var(--surface); transition: transform 220ms var(--ease-out), border-color 200ms ease, box-shadow 220ms ease; animation: ui-rise 500ms var(--ease-out) both; animation-delay: calc(100ms + var(--i) * 70ms); }
  .server-card:hover { border-color: color-mix(in srgb, var(--accent) 55%, var(--border)); box-shadow: 0 14px 30px rgba(0, 0, 0, 0.35); transform: translateY(-4px); }

  .server-banner, .modal-banner { position: relative; display: grid; place-items: center; height: 108px; overflow: hidden; border-bottom: 2px solid color-mix(in srgb, var(--accent) 70%, #fff); background: linear-gradient(135deg, color-mix(in srgb, var(--accent) 55%, #000), var(--accent)); }
  .banner-image { position: absolute; inset: 0; background-position: center; background-size: cover; image-rendering: pixelated; }
  .banner-tint { position: absolute; inset: 0; background: linear-gradient(135deg, color-mix(in srgb, var(--accent) 35%, transparent), transparent 60%); mix-blend-mode: overlay; }
  .empty-art { width: 120px; height: 120px; object-fit: contain; image-rendering: pixelated; filter: drop-shadow(0 8px 10px rgba(0, 0, 0, 0.45)); animation: bob 3.6s ease-in-out infinite; }
  @keyframes bob { 50% { transform: translateY(-6px) rotate(-2deg); } }
  .banner-pattern { position: absolute; inset: 0; background: repeating-conic-gradient(rgba(255, 255, 255, 0.08) 0 25%, transparent 0 50%) 0 0 / 28px 28px; }
  .banner-shine { position: absolute; top: 0; left: -60%; width: 40%; height: 100%; background: linear-gradient(100deg, transparent, rgba(255, 255, 255, 0.35), transparent); transform: skewX(-18deg); animation: ui-shine 5s ease-in-out infinite; animation-delay: calc(var(--i) * 0.7s); }
  .banner-name { position: relative; max-width: 90%; overflow: hidden; color: #fff; font-size: 30px; font-weight: 900; letter-spacing: 0.04em; text-overflow: ellipsis; text-shadow: 0 3px 0 rgba(0, 0, 0, 0.35); white-space: nowrap; transition: transform 300ms var(--ease-spring); }
  .server-card:hover .banner-name { transform: scale(1.06); }
  .server-badge { position: absolute; top: 10px; left: 10px; padding: 4px 8px; border-radius: 999px; color: #fff; background: rgba(0, 0, 0, 0.4); font-size: 10px; font-weight: 800; letter-spacing: 0.06em; backdrop-filter: blur(4px); }
  .remove-server { position: absolute; top: 8px; right: 8px; display: grid; place-items: center; width: 30px; height: 30px; border: 0; border-radius: 8px; color: #fff; background: rgba(0, 0, 0, 0.4); opacity: 0; transition: 160ms ease; }
  .server-card:hover .remove-server { opacity: 1; }
  .remove-server:hover { background: #e0314b; }

  .server-body { display: flex; flex: 1; flex-direction: column; gap: 12px; padding: 16px; }
  .address-row { display: flex; align-items: center; gap: 9px; padding: 9px 11px; border: 1px solid var(--border); border-radius: 9px; background: var(--surface-2); }
  .online-dot { width: 8px; height: 8px; flex: 0 0 auto; border-radius: 50%; background: #3ddc6a; box-shadow: 0 0 8px #3ddc6a; animation: ui-blink 2s ease-in-out infinite; }
  .address-row code { overflow: hidden; color: #e9ebec; font-family: Consolas, 'Cascadia Mono', monospace; font-size: 13px; text-overflow: ellipsis; white-space: nowrap; }
  .server-body p { flex: 1; margin: 0; color: #a0a5a9; font-size: 12px; line-height: 1.5; }

  .add-server-card { display: flex; min-height: 260px; flex-direction: column; align-items: center; justify-content: center; gap: 6px; padding: 18px; border: 2px dashed var(--border-strong); border-radius: var(--radius); color: #a0a5a9; background: repeating-linear-gradient(45deg, rgba(255, 255, 255, 0.012) 0 14px, transparent 14px 28px); text-align: center; transition: 200ms ease; animation: ui-rise 500ms var(--ease-out) both; animation-delay: calc(100ms + var(--i) * 70ms); }
  .add-server-card:hover { border-color: var(--accent); color: #fff; background-color: rgba(240, 122, 28, 0.05); transform: translateY(-4px); }
  .create-plus { display: grid; place-items: center; width: 58px; height: 58px; margin-bottom: 8px; border-radius: 14px; color: #fff; background: linear-gradient(145deg, var(--accent-bright), var(--accent)); box-shadow: 0 4px 0 var(--orange-dark); transition: transform 300ms var(--ease-spring); }
  .add-server-card:hover .create-plus { transform: rotate(90deg) scale(1.06); }
  .add-server-card strong { font-size: 15px; }
  .add-server-card small { max-width: 230px; color: #8d9296; font-size: 12px; line-height: 1.5; }

  .modal-backdrop { position: fixed; z-index: 40; inset: 0; display: grid; place-items: center; padding: 20px; background: rgba(4, 5, 6, 0.72); backdrop-filter: blur(10px); animation: ui-fade 200ms ease both; }
  .modal { --accent: #f07a1c; width: min(460px, 100%); overflow: hidden; border: 1px solid var(--border-strong); border-radius: 18px; background: var(--surface); box-shadow: 0 30px 90px rgba(0, 0, 0, 0.6); animation: ui-pop 300ms var(--ease-spring) both; }
  .modal-banner { height: 84px; }
  .modal-banner .banner-name { font-size: 24px; }
  .modal-heading { display: flex; align-items: flex-start; justify-content: space-between; padding: 20px 22px 16px; }
  .kicker { color: var(--accent-bright); font-size: 10px; font-weight: 800; letter-spacing: 0.14em; }
  .modal-heading h2 { margin: 6px 0 0; color: #fff; font-size: 20px; font-weight: 800; }
  .modal label { display: block; margin: 0 22px 14px; color: #a4aaad; font-size: 11px; font-weight: 700; }
  .optional { color: #6b7175; font-weight: 500; }
  .modal input { display: block; width: 100%; height: 42px; margin-top: 7px; padding: 0 12px; border: 2px solid var(--border); border-radius: 9px; outline: 0; color: #fff; background: var(--surface-2); font-size: 13px; transition: border-color 160ms ease; }
  .modal input:focus { border-color: var(--accent); }
  .modal input::placeholder { color: #6b7175; }
  .form-error { display: flex; align-items: flex-start; gap: 7px; margin: 0 22px 12px; color: #ff8a98; font-size: 12px; line-height: 1.4; animation: ui-pop 220ms var(--ease-spring); }
  .modal-actions { display: flex; justify-content: flex-end; gap: 10px; padding: 16px 22px 20px; border-top: 1px solid var(--border); background: #111314; }

  @media (max-width: 650px) { .view-heading { align-items: flex-start; flex-direction: column; } }
</style>
