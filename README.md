# Astra Launcher

Nowoczesny launcher Minecraft: Java Edition z interfejsem Svelte/Vite i backendem Rust/Tauri 2.

## Co jest gotowe

- logowanie Microsoft przez Device Code → Xbox Live SISU/XAL → XSTS → Minecraft Services;
- automatyczne odświeżanie zapisanej sesji po ponownym uruchomieniu;
- profile z osobną wersją Minecrafta, loaderem i katalogiem gry;
- dynamiczne pobieranie listy wersji Mojang;
- Vanilla i Fabric: pobieranie klienta, bibliotek, natives oraz assetów z weryfikacją SHA-1;
- uruchamianie procesu Java Minecrafta po zalogowaniu;
- pasek postępu instalacji klienta, bibliotek i assetów oraz konsola stdout/stderr procesu gry;
- dodawanie lokalnych plików `.jar` do katalogu `mods` profilu;
- wyszukiwarka Modrinth z polecanymi modami dla aktywnej wersji i loadera;
- wbudowany Fabric mod `Astra Client` z kosmicznym menu, logo Astra, usuniętymi Realms i animowanym akcentem suwaka wyjścia;
- mapy wielowersyjne moda w `src-tauri/builtin-mod/multiversion` dla `1.20.x`, `1.21.x` i `26.x`;
- elegancki panel startowy, awatar, ustawienia RAM, mody i przycisk wyjścia.

Forge/NeoForge jest widoczny w kreatorze profili, ale instalator loadera wymaga jeszcze osobnej implementacji.

## Uruchomienie

Wymagane są Node.js 22+, Rust stable, Java 21 oraz WebView2 na Windowsie.

```powershell
npm install
npm run tauri dev
```

Sprawdzenie bez uruchamiania okna:

```powershell
npm run check
npm run build
cargo check --manifest-path src-tauri\Cargo.toml
```

Wbudowany mod można przebudować po zmianie assetów lub map:

```powershell
powershell -ExecutionPolicy Bypass -File src-tauri\builtin-mod\build.ps1
```

Pełny log ostatniego uruchomienia jest zapisywany w `AstraLauncher/game/profiles/<profil>/logs/latest-launch.log`.

## Logowanie Microsoft

Astra nie potrzebuje własnego client secreta Azure. Korzysta z publicznej tożsamości Xbox Live używanej przez Minecraft i przekazuje kod urządzenia do interfejsu. Kod jest kopiowany do schowka, a strona Microsoft otwierana w przeglądarce. Po akceptacji Rust wymienia token przez XSTS, pobiera profil Minecrafta i sprawdza entitlements Java Edition.

Tokeny XAL są przechowywane lokalnie w katalogu danych Astry; nie są wypisywane do logów ani wysyłane do serwera Astry.
