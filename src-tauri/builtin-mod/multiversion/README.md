# Astra Client — multi-version map

The built-in client mod keeps version-specific mapping notes here. The launcher chooses the matching family from the active profile before copying the mod into `mods`.

The shared resource theme is intentionally version-safe: it replaces the title panorama, Astra logo and widget button art. The Fabric mixins use intermediary names and are optional, so a missing method on a future client does not prevent Minecraft from starting.

Supported families:

- `1.21.x` — full Astra title, Realms removal and animated exit accent.
- `1.20.x` — shared Astra resource theme and intermediary mixin targets.
- `26.x` — shared Astra resource theme with optional intermediary mixin targets for the new version line.

Shared client features (0.5.1):

- `astra-hud` — watermark, kolorowy FPS, współrzędne, kierunek, prędkość, adres serwera, ping z paskami sygnału, czas sesji, zegar, RAM i paski trwałości zbroi (oddzielne deskryptory renderu dla 1.20.x i 1.21.x).
- `keystrokes` — podświetlane WASD, spacja i przyciski myszy z licznikiem CPS (klawisze wyszukiwane po kluczu tłumaczenia, bez nazw pól zależnych od wersji).
- `shift-menu` — menu pod Prawym Shiftem z nawigacją, kategoriami i wyszukiwaniem.
- `hud-editor` — przeciąganie, skala, przyciąganie do krawędzi i szybkie pozycje.
- `profiles` — osobne ustawienia i własne profile dla HUD-u oraz modułów.
- `module-browser` — moduły HUD, renderu i interfejsu z kontekstowym menu.
- `armor-durability` — podgląd pozostałej trwałości czterech części zbroi.
- `fullbright` — maksymalna jasność w dozwolonym zakresie Minecrafta 0–1, z przywróceniem poprzedniej wartości.
- `native-font` — natywny krój Minecrafta, aby uniknąć brakujących glifów.
- Realms jest zawsze usunięte z ekranu tytułowego; tej funkcji nie można ponownie włączyć w menu modułów. Etykiety przycisków są odczytywane zgodnie ze zmianą API tekstu Minecrafta 1.21.9+.
- Zapis pozycji i skali HUD-u trafia na dysk po zakończeniu przeciągania, nie w każdej klatce.
- Ustawienia zapisywane w `<profil>/astra-client.properties`.
