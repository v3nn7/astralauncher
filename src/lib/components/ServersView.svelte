<script lang="ts">
  import Icon from './Icon.svelte';
  import { pinnedServers } from '../types';

  let copiedAddress = '';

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

<div class="servers-view page-enter">
  <div class="view-heading">
    <div>
      <span class="section-kicker">MULTIPLAYER</span>
      <h1>Serwery</h1>
      <p>Twoja lista serwerów Minecraft Java Edition.</p>
    </div>
  </div>

  <section class="server-hero">
    <div class="server-hero-glow"></div>
    <div class="server-hero-icon"><Icon name="server" size={23} /></div>
    <div><span class="section-kicker">STAŁA POZYCJA NA LIŚCIE</span><h2>Mysticube zawsze pod ręką</h2><p>Adres serwera jest przypięty w launcherze i nie zniknie po odświeżeniu listy.</p></div>
  </section>

  <div class="server-grid">
    {#each pinnedServers as server}
      <article class="server-card" style={`--accent: ${server.color}`}>
        <div class="server-card-top"><span class="server-badge"><span></span>{server.featured ? 'POLECANY' : 'SERWER'}</span><Icon name="sparkles" size={16} /></div>
        <div class="server-card-main"><div class="server-logo"><Icon name="server" size={24} /></div><div><h2>{server.name}</h2><strong>{server.address}</strong></div></div>
        <p>{server.description}</p>
        <div class="server-card-actions"><button class="primary-button" on:click={() => void copyAddress(server.address)}><Icon name={copiedAddress === server.address ? 'check' : 'link'} size={15} />{copiedAddress === server.address ? 'Skopiowano' : 'Kopiuj adres'}</button><span><span class="online-dot"></span> Adres zapisany</span></div>
      </article>
    {/each}

    <div class="add-server-card"><span><Icon name="plus" size={21} /></span><strong>Dodaj własny serwer</strong><small>Lista własnych adresów będzie dostępna w kolejnej wersji.</small></div>
  </div>
</div>

<style>
  .servers-view { display: flex; flex-direction: column; gap: 21px; }
  .page-enter { animation: page-enter 360ms ease both; }
  @keyframes page-enter { from { opacity: 0; transform: translateY(7px); } to { opacity: 1; transform: translateY(0); } }
  .view-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; }
  .section-kicker { color: #686d87; font-size: 8px; font-weight: 800; letter-spacing: 0.17em; }
  h1 { margin: 7px 0 7px; color: #f3f2fb; font-size: 29px; letter-spacing: -0.055em; }
  .view-heading p { margin: 0; color: #81859f; font-size: 11px; }
  .server-hero { position: relative; display: flex; align-items: center; gap: 14px; overflow: hidden; padding: 19px; border: 1px solid rgba(84, 224, 187, 0.18); border-radius: 16px; background: linear-gradient(105deg, rgba(84, 224, 187, 0.1), rgba(155, 140, 255, 0.035)); }
  .server-hero-glow { position: absolute; top: -100px; right: 12%; width: 240px; height: 200px; border-radius: 50%; background: rgba(84, 224, 187, 0.12); filter: blur(45px); pointer-events: none; }
  .server-hero-icon { display: grid; place-items: center; width: 46px; height: 46px; flex: 0 0 auto; border-radius: 13px; color: var(--mint); background: rgba(84, 224, 187, 0.13); }
  .server-hero h2 { margin: 6px 0 4px; color: #e4f3ef; font-size: 17px; }
  .server-hero p { margin: 0; color: #7e9a96; font-size: 10px; }
  .server-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 13px; }
  .server-card, .add-server-card { position: relative; min-height: 205px; padding: 18px; overflow: hidden; border: 1px solid rgba(84, 224, 187, 0.2); border-radius: 16px; background: rgba(18, 20, 34, 0.72); }
  .server-card::before { content: ''; position: absolute; top: 0; right: 0; left: 0; height: 2px; background: var(--accent); box-shadow: 0 0 16px var(--accent); }
  .server-card-top, .server-card-actions { display: flex; align-items: center; justify-content: space-between; }
  .server-card-top > :global(svg) { color: var(--accent); }
  .server-badge { display: inline-flex; align-items: center; gap: 6px; color: #8ae3ce; font-size: 8px; font-weight: 850; letter-spacing: 0.1em; }
  .server-badge span { width: 5px; height: 5px; border-radius: 50%; background: var(--accent); box-shadow: 0 0 9px var(--accent); }
  .server-card-main { display: flex; align-items: center; gap: 11px; margin-top: 24px; }
  .server-logo { display: grid; place-items: center; width: 49px; height: 49px; border-radius: 13px; color: var(--accent); background: color-mix(in srgb, var(--accent) 14%, transparent); }
  .server-card h2 { margin: 0 0 5px; color: #eef2f2; font-size: 18px; }
  .server-card-main strong { color: var(--accent); font-size: 11px; letter-spacing: 0.04em; }
  .server-card p { margin: 19px 0 20px; color: #7f879b; font-size: 10px; }
  .primary-button { display: inline-flex; align-items: center; gap: 7px; height: 34px; padding: 0 12px; border: 1px solid rgba(84, 224, 187, 0.25); border-radius: 9px; color: #c7f9ed; background: rgba(84, 224, 187, 0.13); font-size: 10px; font-weight: 750; }
  .primary-button:hover { background: rgba(84, 224, 187, 0.23); }
  .server-card-actions > span { display: inline-flex; align-items: center; gap: 6px; color: #647c81; font-size: 9px; }
  .online-dot { width: 5px; height: 5px; border-radius: 50%; background: var(--mint); box-shadow: 0 0 8px var(--mint); }
  .add-server-card { display: flex; align-items: center; flex-direction: column; justify-content: center; border-style: dashed; color: #8589a3; text-align: center; }
  .add-server-card > span { display: grid; place-items: center; width: 39px; height: 39px; margin-bottom: 11px; border-radius: 12px; color: #a59dff; background: rgba(155, 140, 255, 0.12); }
  .add-server-card strong { color: #bcbcd0; font-size: 12px; }
  .add-server-card small { max-width: 210px; margin-top: 6px; color: #646981; font-size: 9px; line-height: 1.45; }
  @media (max-width: 650px) { .view-heading { align-items: flex-start; flex-direction: column; } .server-grid { grid-template-columns: 1fr; } .server-hero { align-items: flex-start; } }
</style>
