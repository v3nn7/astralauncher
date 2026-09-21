# Astra Client — multi-version map

The built-in client mod keeps version-specific mapping notes here. The launcher chooses the matching family from the active profile before copying the mod into `mods`.

The shared resource theme is intentionally version-safe: it replaces the title panorama, Astra logo and widget button art. The Fabric mixins use intermediary names and are optional, so a missing method on a future client does not prevent Minecraft from starting.

Supported families:

- `1.21.x` — full Astra title, Realms removal and animated exit accent.
- `1.20.x` — shared Astra resource theme and intermediary mixin targets.
- `26.x` — shared Astra resource theme with optional intermediary mixin targets for the new version line.
