<script lang="ts">
  import Icon from './Icon.svelte';

  export let value: string;
  export let options: string[] = [];
  export let ariaLabel = 'Wybierz wartość';
  export let onChange: (nextValue: string) => void = () => undefined;

  let open = false;

  function choose(option: string) {
    onChange(option);
    open = false;
  }

  function handleKeydown(event: KeyboardEvent) {
    if (event.key === 'Escape') open = false;
  }
</script>

<svelte:window on:click={() => (open = false)} on:keydown={handleKeydown} />

<div class="select-menu">
  <button class:open type="button" class="select-trigger" aria-label={ariaLabel} aria-haspopup="listbox" aria-expanded={open} on:click|stopPropagation={() => (open = !open)}>
    <span>{value}</span>
    <Icon name="chevron-down" size={14} />
  </button>

  {#if open}
    <div class="select-options" role="listbox" aria-label={ariaLabel}>
      {#each options as option}
        <button type="button" role="option" aria-selected={option === value} class:selected={option === value} on:click={() => choose(option)}>
          <span>{option}</span>
          {#if option === value}<Icon name="check" size={13} />{/if}
        </button>
      {/each}
    </div>
  {/if}
</div>

<style>
  .select-menu { position: relative; width: 100%; }
  .select-trigger { display: flex; align-items: center; justify-content: space-between; width: 100%; height: 39px; margin-top: 7px; padding: 0 11px; border: 1px solid var(--line); border-radius: 9px; color: #e9e8f3; background: #252829; font-size: 11px; text-align: left; transition: 160ms ease; }
  .select-trigger:hover, .select-trigger.open { border-color: rgba(232, 121, 32, 0.4); background: #242728; }
  .select-trigger :global(svg) { color: #92989c; transition: transform 160ms ease; }
  .select-trigger.open :global(svg) { color: #d5d8da; transform: rotate(180deg); }
  .select-options { position: absolute; z-index: 40; top: 51px; right: 0; left: 0; max-height: 230px; overflow-y: auto; padding: 5px; border: 1px solid rgba(255, 255, 255, 0.32); border-radius: 10px; background: #191c1d; box-shadow: 0 18px 45px rgba(0, 0, 0, 0.46); }
  .select-options button { display: flex; align-items: center; justify-content: space-between; width: 100%; min-height: 31px; padding: 0 9px; border: 0; border-radius: 6px; color: #9ea2bb; background: transparent; font-size: 10px; text-align: left; }
  .select-options button:hover { color: #e5e7e8; background: rgba(255, 255, 255, 0.06); }
  .select-options button.selected { color: #fff; background: var(--accent-soft); }
  .select-options button.selected :global(svg) { color: var(--accent-bright); }
  .select-options::-webkit-scrollbar { width: 7px; }
  .select-options::-webkit-scrollbar-track { background: #191c1d; }
  .select-options::-webkit-scrollbar-thumb { border-radius: 8px; background: #555a76; }
</style>
