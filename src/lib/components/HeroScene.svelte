<script lang="ts">
  import { onMount } from 'svelte';
  import sky from '../../assets/hero-sky.webp';
  import mountains from '../../assets/hero-mountains.webp';
  import hills from '../../assets/hero-hills.webp';
  import foreground from '../../assets/hero-foreground.webp';
  import nightSky from '../../assets/hero-night-sky.webp';
  import nightMountains from '../../assets/hero-night-mountains.webp';
  import nightHills from '../../assets/hero-night-hills.webp';
  import nightForeground from '../../assets/hero-night-foreground.webp';

  /** 'auto' follows the local clock: night between 20:00 and 6:00. */
  export let variant: 'auto' | 'day' | 'night' = 'auto';

  let hour = new Date().getHours();
  $: night = variant === 'night' || (variant === 'auto' && (hour >= 20 || hour < 6));

  // Layered pixel-art landscape with mouse parallax. Each layer moves by
  // `depth` * mouse offset, so nearer layers shift more.
  $: layers = [
    { src: night ? nightSky : sky, depth: 0.15, name: 'sky' },
    { src: night ? nightMountains : mountains, depth: 0.35, name: 'mountains' },
    { src: night ? nightHills : hills, depth: 0.6, name: 'hills' },
    { src: night ? nightForeground : foreground, depth: 1, name: 'foreground' }
  ];

  let host: HTMLDivElement;
  let x = 0;
  let y = 0;

  onMount(() => {
    // Re-check the clock every minute so the scene flips at dusk/dawn.
    const clock = window.setInterval(() => (hour = new Date().getHours()), 60_000);
    const stopClock = () => window.clearInterval(clock);
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return stopClock;
    let targetX = 0, targetY = 0, frame = 0;

    const onMove = (event: MouseEvent) => {
      const rect = host.getBoundingClientRect();
      targetX = Math.max(-1, Math.min(1, ((event.clientX - rect.left) / rect.width) * 2 - 1));
      targetY = Math.max(-1, Math.min(1, ((event.clientY - rect.top) / rect.height) * 2 - 1));
    };
    const tick = () => {
      x += (targetX - x) * 0.07;
      y += (targetY - y) * 0.07;
      frame = requestAnimationFrame(tick);
    };
    window.addEventListener('mousemove', onMove);
    frame = requestAnimationFrame(tick);
    return () => {
      window.removeEventListener('mousemove', onMove);
      cancelAnimationFrame(frame);
      stopClock();
    };
  });
</script>

<div class:night class="hero-scene" bind:this={host} aria-hidden="true">
  {#each layers as layer, index (layer.src)}
    <img
      class={`layer ${layer.name}`}
      src={layer.src}
      alt=""
      draggable="false"
      style={`--i: ${index}; transform: translate3d(${-x * 14 * layer.depth}px, ${-y * 5 * layer.depth}px, 0) scale(1.04);`}
    />
    {#if layer.name === 'sky'}
      <div class="sun-glow"></div>
      {#if !night}<div class="birds"><i></i><i></i><i></i></div>{/if}
    {/if}
    {#if layer.name === 'hills' && !night}
      <div class="lake-shimmer" style={`transform: translate3d(${-x * 14 * layer.depth}px, 0, 0)`}>{#each Array(7) as _, i}<i style={`--d: ${i * 0.45}s; --x: ${i * 13}%`}></i>{/each}</div>
      <div class="haze"></div>
    {/if}
  {/each}
  <div class="motes">{#each Array(18) as _, i}<i style={`--x: ${(i * 53) % 100}%; --d: ${5 + (i % 5)}s; --dl: ${(i * 0.41) % 5}s`}></i>{/each}</div>
  <div class="light"></div>
</div>

<style>
  .hero-scene { position: absolute; inset: 0; overflow: hidden; background: #f6a0a8; }
  .layer { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; object-position: center bottom; image-rendering: pixelated; user-select: none; will-change: transform; animation: layer-in 900ms cubic-bezier(.2, .9, .3, 1) both; animation-delay: calc(var(--i) * 110ms); }
  .layer.sky { animation-name: sky-in; }

  /* Pulsing glow over the sun baked into the sky layer (~25% / 22%). */
  .sun-glow { position: absolute; top: 22%; left: 25%; width: 34%; aspect-ratio: 1; border-radius: 50%; background: radial-gradient(circle, rgba(255, 250, 220, 0.55), rgba(255, 220, 160, 0.18) 45%, transparent 70%); transform: translate(-50%, -50%); mix-blend-mode: screen; animation: sun-pulse 5s ease-in-out infinite; pointer-events: none; }

  .birds { position: absolute; top: 18%; left: 0; width: 100%; height: 20%; pointer-events: none; }
  .birds i { position: absolute; width: 10px; height: 4px; border-top: 2px solid rgba(70, 40, 70, 0.7); border-radius: 50% 50% 0 0; animation: fly 26s linear infinite, flap 0.5s steps(2) infinite; }
  .birds i:nth-child(2) { top: 18px; animation-delay: -4s, -0.2s; transform: scale(0.8); }
  .birds i:nth-child(3) { top: 8px; animation-delay: -7s, -0.1s; }

  .lake-shimmer { position: absolute; top: 81%; left: 30%; width: 40%; height: 6%; pointer-events: none; }
  .lake-shimmer i { position: absolute; top: calc(var(--x) / 5); left: var(--x); width: 10px; height: 2px; background: rgba(255, 250, 225, 0.9); opacity: 0; animation: shimmer 3.2s ease-in-out infinite; animation-delay: var(--d); }

  .haze { position: absolute; inset: 55% 0 20%; background: linear-gradient(180deg, transparent, rgba(255, 200, 170, 0.12), transparent); pointer-events: none; }

  .motes { position: absolute; inset: 0; pointer-events: none; }
  .motes i { position: absolute; bottom: 22%; left: var(--x); width: 3px; height: 3px; background: #fff7c2; box-shadow: 0 0 6px #fff2a0; opacity: 0; animation: float-up var(--d) ease-in infinite; animation-delay: var(--dl); }

  .light { position: absolute; inset: 0; background: linear-gradient(90deg, rgba(255, 170, 110, 0.08), transparent 45%, rgba(60, 20, 70, 0.18)), radial-gradient(ellipse at 50% 45%, transparent 60%, rgba(0, 0, 0, 0.3)); pointer-events: none; }

  /* Night: moon glow is cooler, motes become green fireflies, light is bluish. */
  .night { background: #0b1330; }
  .night .sun-glow { top: 18%; left: 22%; width: 26%; background: radial-gradient(circle, rgba(190, 215, 255, 0.4), rgba(120, 160, 255, 0.12) 45%, transparent 70%); }
  .night .motes i { background: #d8ff7a; box-shadow: 0 0 8px #b6ff3d; }
  .night .light { background: linear-gradient(90deg, rgba(120, 160, 255, 0.08), transparent 45%, rgba(10, 10, 40, 0.3)), radial-gradient(ellipse at 50% 45%, transparent 55%, rgba(0, 0, 0, 0.4)); }

  @keyframes layer-in { from { opacity: 0; translate: 0 18px; } }
  @keyframes sky-in { from { opacity: 0; } }
  @keyframes sun-pulse { 50% { opacity: 0.6; transform: translate(-50%, -50%) scale(1.1); } }
  @keyframes fly { from { left: -5%; } to { left: 105%; } }
  @keyframes flap { 50% { border-radius: 0 0 50% 50%; translate: 0 -2px; } }
  @keyframes shimmer { 0%, 100% { opacity: 0; } 50% { opacity: 1; } }
  @keyframes float-up { 0% { opacity: 0; transform: translateY(0); } 20% { opacity: 1; } 100% { opacity: 0; transform: translate(18px, -180px); } }

  @media (prefers-reduced-motion: reduce) { .hero-scene * { animation: none !important; } }
</style>
