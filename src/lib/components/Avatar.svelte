<script lang="ts">
  import { onMount } from 'svelte';
  import type { SkinViewer as SkinViewerInstance } from 'skinview3d';
  import steveTexture from '../../assets/steve.png';

  export let username = '';
  export let skinUrl: string | null = null;
  export let size: 'small' | 'medium' | 'large' = 'large';

  let host: HTMLDivElement;
  let canvas: HTMLCanvasElement;
  let viewer: SkinViewerInstance | null = null;
  let appliedSkin: string | null | undefined;
  let skinError = false;
  let loading = true;
  let loadSequence = 0;

  const dimensions = {
    small: { width: 42, height: 42, zoom: 0.43 },
    medium: { width: 76, height: 76, zoom: 0.58 },
    large: { width: 224, height: 250, zoom: 0.78 }
  } as const;

  function normalizedSkinUrl(url: string): string {
    return url.replace(/^http:\/\//i, 'https://');
  }

  async function applySkin() {
    if (!viewer) return;
    const sequence = ++loadSequence;
    loading = true;
    skinError = false;

    try {
      if (skinUrl) {
        await viewer.loadSkin(normalizedSkinUrl(skinUrl), { model: 'auto-detect' });
      } else {
        await viewer.loadSkin(steveTexture, { model: 'default' });
      }

      if (sequence === loadSequence) {
        appliedSkin = skinUrl;
        loading = false;
      }
    } catch {
      if (sequence !== loadSequence) return;
      viewer.loadSkin(steveTexture, { model: 'default' });
      appliedSkin = skinUrl;
      skinError = true;
      loading = false;
    }
  }

  onMount(() => {
    if (size === 'small') {
      loading = false;
      return;
    }

    const config = dimensions[size];
    let disposed = false;
    void import('skinview3d').then(({ IdleAnimation, SkinViewer }) => {
      if (disposed) return;
      viewer = new SkinViewer({
        canvas,
        width: config.width,
        height: config.height,
        fov: 38,
        zoom: config.zoom,
        animation: new IdleAnimation()
      });
      viewer.autoRotate = true;
      viewer.autoRotateSpeed = 0.42;
      void applySkin();
      resize();
      observer?.observe(host);
    }).catch(() => {
      if (disposed) return;
      loading = false;
      skinError = true;
    });

    const resize = () => {
      if (!viewer || !host) return;
      viewer.setSize(Math.max(1, host.clientWidth), Math.max(1, host.clientHeight));
    };
    const observer = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(resize);

    return () => {
      disposed = true;
      observer?.disconnect();
      viewer?.dispose();
      viewer = null;
    };
  });

  $: if (viewer && appliedSkin !== skinUrl) void applySkin();
</script>

<div bind:this={host} class="avatar avatar-{size}" class:skin-loading={loading} aria-label={skinUrl ? `Awatar gracza ${username || 'użytkownika'}` : 'Model 3D Steve'}>
  <div class="avatar-aura"></div>
  {#if size === 'small'}
    <span class="avatar-small-head" style={`--skin-texture: url("${normalizedSkinUrl(skinUrl || steveTexture)}")`} aria-hidden="true"></span>
  {:else}
    <canvas bind:this={canvas}></canvas>
    {#if loading}<span class="avatar-loader" aria-hidden="true"></span>{/if}
    {#if skinError}<span class="skin-status">STEVE</span>{/if}
  {/if}
</div>

<style>
  .avatar {
    position: relative;
    display: grid;
    place-items: end center;
    flex: 0 0 auto;
    overflow: hidden;
    isolation: isolate;
  }

  .avatar-small { width: 42px; height: 42px; place-items: center; }
  .avatar-medium { width: 76px; height: 76px; }
  .avatar-large { width: 224px; height: 250px; }

  .avatar-aura {
    position: absolute;
    z-index: -1;
    width: 96%;
    height: 78%;
    bottom: 8%;
    border-radius: 50%;
    background: radial-gradient(ellipse, rgba(255, 255, 255, 0.34), rgba(255, 255, 255, 0) 70%);
    filter: blur(8px);
  }

  .avatar-small-head { display: block; width: 32px; height: 32px; border: 1px solid rgba(255,255,255,0.13); border-radius: 5px; background-image: var(--skin-texture), var(--skin-texture); background-repeat: no-repeat; background-size: 256px 256px; background-position: -32px -32px, -160px -32px; image-rendering: pixelated; }
  canvas { position: relative; z-index: 1; display: block; width: 100%; height: 100%; cursor: grab; }
  canvas:active { cursor: grabbing; }
  .avatar-loader { position: absolute; z-index: 2; top: 50%; width: 19px; height: 19px; border: 2px solid rgba(225, 229, 232, 0.23); border-top-color: #d5d8da; border-radius: 50%; animation: spin 800ms linear infinite; }
  .skin-status { position: absolute; z-index: 3; right: 6px; bottom: 4px; padding: 3px 5px; border: 1px solid rgba(157, 175, 159, 0.24); border-radius: 5px; color: #aeb9af; background: rgba(10, 22, 27, 0.78); font-size: 6px; font-weight: 800; letter-spacing: 0.08em; }
  @keyframes spin { to { transform: rotate(360deg); } }
</style>
