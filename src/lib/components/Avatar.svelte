<script lang="ts">
  import { onMount } from 'svelte';
  import { IdleAnimation, SkinViewer } from 'skinview3d';
  import steveTexture from '../../assets/steve.png';

  export let username = '';
  export let skinUrl: string | null = null;
  export let size: 'small' | 'medium' | 'large' = 'large';

  let host: HTMLDivElement;
  let canvas: HTMLCanvasElement;
  let viewer: SkinViewer | null = null;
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
    const config = dimensions[size];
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

    const resize = () => {
      if (!viewer || !host) return;
      viewer.setSize(Math.max(1, host.clientWidth), Math.max(1, host.clientHeight));
    };
    const observer = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(resize);
    observer?.observe(host);
    resize();

    return () => {
      observer?.disconnect();
      viewer?.dispose();
      viewer = null;
    };
  });

  $: if (viewer && appliedSkin !== skinUrl) void applySkin();
</script>

<div bind:this={host} class="avatar avatar-{size}" class:skin-loading={loading} aria-label={skinUrl ? `Awatar gracza ${username || 'użytkownika'}` : 'Model 3D Steve'}>
  <div class="avatar-aura"></div>
  <canvas bind:this={canvas}></canvas>
  {#if loading}<span class="avatar-loader" aria-hidden="true"></span>{/if}
  {#if skinError}<span class="skin-status">STEVE</span>{/if}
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

  .avatar-small { width: 42px; height: 42px; }
  .avatar-medium { width: 76px; height: 76px; }
  .avatar-large { width: 224px; height: 250px; }

  .avatar-aura {
    position: absolute;
    z-index: -1;
    width: 96%;
    height: 78%;
    bottom: 8%;
    border-radius: 50%;
    background: radial-gradient(ellipse, rgba(155, 140, 255, 0.34), rgba(155, 140, 255, 0) 70%);
    filter: blur(8px);
  }

  canvas { position: relative; z-index: 1; display: block; width: 100%; height: 100%; cursor: grab; }
  canvas:active { cursor: grabbing; }
  .avatar-loader { position: absolute; z-index: 2; top: 50%; width: 19px; height: 19px; border: 2px solid rgba(183, 170, 255, 0.23); border-top-color: #b7aaff; border-radius: 50%; animation: spin 800ms linear infinite; }
  .skin-status { position: absolute; z-index: 3; right: 6px; bottom: 4px; padding: 3px 5px; border: 1px solid rgba(84, 224, 187, 0.24); border-radius: 5px; color: #92e8d4; background: rgba(10, 22, 27, 0.78); font-size: 6px; font-weight: 800; letter-spacing: 0.08em; }
  @keyframes spin { to { transform: rotate(360deg); } }
</style>
