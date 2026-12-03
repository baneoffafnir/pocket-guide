# PockétGuide: notes for Claude

Android companion app for playing through every Pokémon generation: Pokédex, walkthrough, region map, battle
helper, edition differences. Designed to look and feel like a Pokédex. Gen 1 (Red, Blue, Yellow) is done; later
generations are teasers in `assets/data/generations.json`. The owner writes German. Code and comments are English;
user-facing text is German and English (`L.t("Deutsch", "English")`, data files per language).

## Build and run

- No Gradle. `./build.sh` compiles with javac/d8/aapt2 from `~/Android` (JDK 21, SDK 36). See README for all modes.
- `./build.sh data` regenerates `assets/data/gen1.{de,en}.json` (tools/gen1.py) and `types.json` (tools/types.py).
  The first run downloads pinned pret/PokeAPI sources into `.build/cache`. Commit the regenerated JSON.
- `./build.sh test` assembles all pret audio and renders WAVs to `.build/wav`; it fails loudly on unknown macros.
- Releases: bump `VERSION`, commit, `./build.sh release` (tag `v$VERSION`, asset `pocket-guide-$VERSION.apk`).
  The app has no self-updater: the owner updates with Obtainium from GitHub releases.
- Signing key and GitHub token live in `.signing/` (git-ignored). Never regenerate or delete the key and never
  commit anything from there.
- Commit messages: plain messages, no Co-Authored-By or other AI trailers.

## Layout

- `core/audio`: `GbAsm` assembles pret's audio macros into the bytes the game reads; `GbEngine` ports pokered's
  `audio/engine_1.asm` (8 channels, music, sfx, cries, its quirks); `GbApu` emulates the sound hardware.
  `core/io/TarGz` reads GitHub source archives. Plain Java, testable on the desktop.
- `data`: `Data` (JSON, type charts of all eras), `L` (language), `Prefs`, `Pret` (downloads and unpacks the pret
  archives), `Sprites`, `MapArt` (maps from `.blk`/`.bst`/tilesets, the Town Map from `town_map.rle`), `Sound`.
- `ui`: `MainActivity` draws the Pokédex (shell, lens, LEDs, LCD title, display, keys; landscape layout for the
  Retroid Pocket Duo) and stacks `Screen`s with transitions. `ui/kit`: `Key` (physical buttons), `Glyph` (vector
  icons), `Cartridge`, `Lens`, `Grid`, `PanView`, `Sheet`, `TypeTag`, `Flow`, `Ui` (colors, type, animations).
- `ui/screens`: one class per page. `Page` holds shared building blocks.
- `content/gen1`: hand-written walkthrough and tips in `.de.txt`/`.en.txt` (keep both in step, format at the top of
  `guide.de.txt`), `games.json` with `{"de","en"}` texts, `gifts.json`. The generator validates map and trainer ids.

## Rules

- Copyrighted game media (music, sprites, maps) must not be committed or bundled in the APK; the app fetches them at
  runtime from pret and PokeAPI. Facts (stats, learnsets, encounter tables) and our own texts are fine.
- Every button is a `Key` (or `Cartridge`): click sound, haptics, press animation, gold focus ring for controllers.
  A = confirm, B = back, Start = overview, L1/R1 = previous/next where it makes sense.
- Keep it snappy: transitions around 200 to 400 ms, honour `Ui.motion` (system animation scale) via `Ui.ms`.
- Check facts in the walkthrough against at least one source (Serebii, PokéWiki; Bulbapedia blocks automated reads).
- Test UI changes in an emulator, not by injecting input on the owner's devices.
