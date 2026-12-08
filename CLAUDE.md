# PockétGuide: notes for Claude

Android companion app for playing through every Pokémon generation: Pokédex and items, walkthrough, region map,
battle helper, edition differences. Designed to look and feel like a Pokédex. Red, Blue, Yellow and FireRed/LeafGreen
are done; Gold/Silver/Crystal have Pokédex, items, battle helper, sound, walkthrough and region map (Johto and Kanto in one world).
`assets/data/generations.json` is one entry per region (not per release year): its games carry their own `gen`, so
remakes sit with their region (FireRed/LeafGreen and Let's Go in Kanto, HGSS in Johto, ORAS in Hoenn, BDSP and
Legends: Arceus in Sinnoh, Legends: Z-A in Kalos); games with an `id` are playable, the rest are teasers.
The owner writes German. Code and comments are English; user-facing text is German and English
(`L.t("Deutsch", "English")`, data files per language). A fresh install starts in English; the language picked in
Settings is stored (`L.init`) and kept across updates. `adb` lives in `~/Android/Sdk/platform-tools` (not on PATH).

## Build and run

- No Gradle. `./build.sh` compiles with javac/d8/aapt2 from `~/Android` (JDK 21, SDK 36). See README for all modes.
- `./build.sh data` regenerates `assets/data/gen1.{de,en}.json` (tools/gen1.py, including `items`: every item the
  games hand out, per edition, from item balls, hidden items, marts, `GiveItem`/Oak's aide scripts, prizes, vending), `types.json` (tools/types.py) and
  `world.json` (tools/kanto.py). The first run downloads pinned pret/PokeAPI sources into `.build/cache`. Commit the regenerated JSON. The output
  is reproducible: unchanged sources give an identical diff. tools/frlg.py builds `frlg.{de,en}.json` the same way from
  pret/pokefirered (C/JSON sources, `#if defined(FIRERED)`/`.ifdef` filtered per version) plus `world` (region map:
  maps placed by their connections both ways, Sevii groups where the game's Town Map puts them, tilesets, object
  pictures). It validates chapter maps, bosses and music against the sources. tools/gen2.py builds `gen2.{de,en}.json`
  from pret/pokegold (`IF DEF(_GOLD)` and run-time `checkver` branches filtered) and pret/pokecrystal; sides `gs`
  (Gold, Silver) and `c` (Crystal); places carry `t` (times of day "mdn") where not all day; German dex texts get their
  lost spaces back (`unglue`). content/gen2 holds games.json and gifts.json (roamers, Odd Egg).
- `./build.sh test` assembles all pret audio and renders WAVs to `.build/wav`; it fails loudly on unknown macros.
  test/GbaCheck converts all 347 FireRed songs and checks that effects and cries end silent.
- Releases: bump `VERSION`, commit, `./build.sh release` (tag `v$VERSION`, asset `pocket-guide-$VERSION.apk`).
  The app has no self-updater: the owner updates with Obtainium from GitHub releases.
- From 0.1.4 on, new work is released and tested only as dev builds first; a proper release (`./build.sh release`)
  comes only when the owner asks for one. The next version is 0.1.6 (branch `dev/0.1.6`, `VERSION` 0.1.6).
- Dev builds (the default between releases, so not every small fix needs a release): `VERSION` holds the next
  version, push the dev branch, `./build.sh prerelease` publishes `v$VERSION-dev.N` (N counts up, also the APK's
  version name) as a GitHub pre-release of the current commit, not marked latest. Obtainium offers it with
  "Include prereleases" on.
- Signing key and GitHub token live in `.signing/` (git-ignored). Never regenerate or delete the key and never
  commit anything from there.

## Git workflow

- Work happens on a branch per release (`dev/<version>`, e.g. `dev/0.1.6`), not on `main`. Once a release is merged,
  its old dev branch is deleted on the remote (only `main` and the current dev branch stay).
- Split changes into several small commits, each after it was tested. Each commit should build.
- Commit messages: plain messages, no Co-Authored-By or other AI trailers. Git identity is global: the GitHub
  noreply address; commits are signed with the SSH key `~/.ssh/id_ed25519_github` (`gpg.format ssh`). Never commit
  with a private e-mail.
- Push, merge, `./build.sh release` and `./build.sh prerelease` only when the owner says so.

## Layout

- `core/audio`: `GbAsm` assembles pret's audio macros into the bytes the game reads; `GbEngine` ports pokered's
  `audio/engine_1.asm` (8 channels, music, sfx, cries, its quirks); `GbApu` emulates the sound hardware.
  `Sound` runs separate engines for music (Red/Blue, and Yellow for `"Y:"` labels) and for effects/cries and mixes
  them, so an effect never takes a channel from the music (`./build.sh test` checks this). The effects engine is
  `effectsOnly`: a channel is cut when its effect ends (no music takes it back), and `GbApu` honours NR30, so no
  note hangs on (`./build.sh test` checks every effect and cry ends silent). `Sound.holdMusic()` pauses the music
  in place while an entry's cry or jingle plays (MonScreen, ItemScreen). `Mp2k` rebuilds the GBA driver (m4a) of
  pokefirered: MIDI songs converted like mid2agb, voice groups, samples mixed at 13379 Hz with m4a's envelopes and
  reverb, CGB channels. `GbcEngine` ports pokecrystal's audio/engine.asm (GbAsm with `gen2` assembles its dialect):
  "C:" songs and Gen 2 cries (`cry` = [header label, pitch, length]); on Gold/Silver/Crystal pages (`Sound.gen2(true)`)
  the pages' Red/Blue labels map to Johto songs. Songs named `mus_*` play there; on FireRed/LeafGreen pages (`Sound.gba(true)`, set by
  MainActivity.focus) Red/Blue labels the pages use are mapped to FireRed songs/effects, cries are the WAVs.
  `core/io/Png` reads indexed PNGs as colour indices plus JASC palettes.
  `core/io/TarGz` reads GitHub source archives. Plain Java, testable on the desktop.
- `data`: `Data` (JSON, type charts of all eras; one pack per game group, gen1 and frlg, picked by `use(game)` in
  MainActivity before a page of a game is built or shown again; Pokémon by national number, `nos()`), `L` (language), `Prefs`, `Storage` (sizes and deleting of what the app keeps: pret, sprites, items, covers, map cache; Settings), `Progress` (per game: seen/caught Pokémon, picked-up items keyed
  `CODE|how|map`, reset), `Pret` (downloads and unpacks the pret
  archives), `Sprites`, `MapArt` (walkthrough maps from `.blk`/`.bst`/tilesets; Gold/Silver/Crystal: metatiles, palette maps, daytime colours
  of the map's environment and group roofs, as LoadMapPals), `Sound`, `Links` (release and
  repo URLs), `World` (the region map, see below), `GbaMaps` (FireRed/LeafGreen maps from layouts, metatiles and
  indexed tilesets; used by World and MapArt). Pret sides: rb, y, frlg (pokefirered, 8.6 MB, keeps sound, tilesets,
  layouts, Pokémon/trainer/object pictures), gs (pokegold), c (pokecrystal); `Pret.SIDES` lists them in download order.
- `Sprites` kinds: `HD` (512 px HOME renders, the Pokédex entry), `THUMB` (same file at 256 px: Dex list, tiles,
  game page; `HD` starts from a cached `THUMB` so the entry opens seamlessly), `STATIC`/`ANIM` (fallbacks), `ART`
  (official artwork, generation tiles), `GB_RB`/`GB_Y` (from pret). One look everywhere: no pixel sprites in lists.
  `Sprites.item(view, slug, hd)` loads item pictures (PokeAPI Dream World artwork, else the bag icon scaled up
  crisply); TMs/HMs are `Disc` drawables in their move's type colour (`ItemScreen.picture`).
  `Sprites.cover(view, name)` loads edition box art from libretro-thumbnails (pinned commit) by its libretro name
  (`"cover"` in `games.json`, per language; `gba:` prefix for the GBA set). `GBA`/`GBA_SHINY` are FireRed sprites.
- `ui`: `MainActivity` draws the Pokédex (shell, lens, LEDs, LCD title, display, keys; landscape layout for the
  Retroid Pocket Duo), runs immersive fullscreen (`immersive()`, re-applied on focus) and stacks `Screen`s with
  transitions. `relaunch()` (language switch) uses `recreate()`: the activity is `singleTask`. `frameRate()`
  requests the display's fastest mode when `Prefs.highFps` is on (Settings, "Hohe Bildrate").
- `Splash`: lid halves sized in `onMeasure`; `open(prepare, after)` builds the home page right before the lid opens.
- `ui/kit`: `Key` (buttons), `Glyph` (vector icons; DEX/GUIDE/MAP/BATTLE/HOME/BACK are filled Pokémon-style icons,
  HOME is a red-white Poké Ball), `Cartridge` (`aspect()` for covers, `labelInsets`; `gba(true)` draws a GBA module; `squareLabel()` sizes the cart so the square box art shows whole), `Lens`, `Disc` (TM/HM), `Grid` (display
  background), `PanView` (walkthrough maps), `WorldView` (region map), `TypeWheel` (type mind map), `Sheet` (bottom
  sheet; swipe down to close; moves up over the keyboard and closes it), `BadgeView` (gym badges as emblems: n 1-8 Kanto, 9-16 Johto, via `GuideScreen.badge(a, n, have)`),
  `TypeTag`, `Flow` (wrapping row), `Ui` (`Ui.field()` is the search field background).
- Window insets: only a changed display cutout may rebuild the shell (`layoutFrame()`); the keyboard changes the
  insets too, and rebuilding takes the focused text field out of the window (typing goes nowhere).
- `Key` look: flat rounded surface, light top sheen, hairline; the shadow is the native elevation shadow tinted with
  the key color (outline provider). `onAttachedToWindow` turns off `clipChildren` on up to three parents so shadows
  are not cut. Keep elevation within `depth` (the space reserved below the body). `glyphSize(dp)` resizes icons.
- `ui/screens`: one class per page. Navigation: `HomeScreen` (regions, and the national Pokédex key) → `GenScreen` (games as cover
  cartridges, teasers "coming soon" below) → `GameScreen` (four section keys, differences) → `DexScreen`,
  `GuideScreen`/`ChapterScreen`, `RegionScreen`/`MapScreen`, `BattleScreen`; `MonScreen` is a Pokédex entry,
  `ItemScreen` an item entry. `DexScreen` switches between Pokémon and items (keys on top, L1/R1); in item mode the
  type key filters by category and the tag shows "≠ <editions>" when other editions hand the item out elsewhere
  (`Data.itemDiffers`). `DexScreen.national()` (no game) is the national Pokédex over all packs (`Data.anyMon`,
  `allGames`); its entries are `NationalScreen` (per edition how to get it; places open the edition's `RegionScreen`, a key its `MonScreen`). `SettingsScreen` holds storage (`Storage`), the GitHub keys
  and the jukebox (one folding list per edition). Pages that show progress refresh it in `shown()`.
- `BattleScreen` is the type mind map (`TypeWheel`, an oval sized by the longest type name, era keys,
  matchups as type keys; no notes) and below it all Pokémon of the type as a grid. Keys Types/Team on top (L1/R1); the Team tab has its own type chart era (the game's by default). Team is
  `TeamPlanner` (six slots per game in `data/Team` with a level each, picker sheet with search/types, verdict that knows small teams and lagging members, bosses by types, levels and level-up moves: the next four not well set open, the rest folded, Johto/Kanto split in Gen 2; member sheet with a fixed level stepper (typed or held), evolution keys and undo for evolving/removing; defence matrix, offence, tappable type suggestions); entries have a team key. Counters for one Pokémon are a sheet from the entry's "Konter" key.
- `Buddy`: an official Pokémon picture that drops in, hops, cries and sparkles (only the view moves). Used for the
  type's Pokémon in `BattleScreen` and the edition mascots on the adventure cards in `GenScreen`.
- `Page` holds shared building blocks: `Page(c, tint)` scroll page, `reveal()` (tiles below the fold slide in on
  scroll), `grid()`/`rows()`/`strip()` (tiles in rows, never sideways), `columns()`, `section()`, `mon()` tile.
- `DexScreen` is a watch-style dial: a `ListView` with self-measuring header/footer `Spacer`s (padding is ignored by
  `setSelectionFromTop`); `bend()` slides rows sideways onto a true circle (`dialRadius()`, centre left of the display; the middle picture sits on the display's centre line, padding set in the dial's `onMeasure`,
  drawn by `Ring` as a tinted bezel band centred on the pictures, ticks on its outer edge; no rotation, text stays
  level), rows have no cards, the trade/event tag follows the number;
  higher friction, `settle()` snaps in 140 ms, `tick()` clicks (noise sfx, throttled) and vibrates per entry.
- Region map: Kanto as in Red/Blue and Yellow (world.json); Gold/Silver/Crystal have `world` per side in the gen2 pack (Johto
  from New Bark Town, Kanto and Route 28 hung on Route 26 at the Victory Road gate; places per landmark, one Town Map fit
  per `region`; drawn by `MapArt.gbcPixels`); FireRed/LeafGreen have their own world in the frlg pack
  (Kanto plus the Sevii Islands, the view starts on Kanto). For Red/Blue:
  `tools/kanto.py` walks pokered's map connections from Pallet Town and writes positions and sizes in steps (16 px,
  a block is 2×2 steps), the .blk/.bst/tileset paths, the tile animation and the Super Game Boy palette of each map
  (`SetPal_Overworld` rules; both games' `sgb_palettes.asm`) to `assets/data/world.json`, plus `dungeons` (floors of
  the region's non-town places). `World.get(c, game)` draws from the pret archive of the game's side (`Pret.file`),
  nothing extra to download; water ($14, rotated sideways in 8 steps) and flowers ($03, 3 pictures) animate per
  `TICK_MS` (350 ms). `overview()` reduces each step to a flat class (water, path, grass, dense; towns tinted) and
  caches it in `cache/maps`. `WorldView` draws the overview, cross-fades to the detailed maps with a smooth step from
  4 to 12 px per step (rendered ahead from 2.5 px, overview fills gaps), draws the animated steps, flings, and
  `flyTo()` follows van Wijk/Nuij. No allocations in `onDraw`. `RegionScreen` places dungeons by a least-squares fit
  from Town Map coordinates; `DungeonScreen` shows a place's floors.
- `content/gen1`, `content/frlg`, `content/gen2`: hand-written walkthrough and tips in `.de.txt`/`.en.txt` (keep both in step, format
  at the top of `guide.de.txt`; `[rb]`/`[y]`/`[fr]`/`[lg]`/`[gs]`/`[g]`/`[s]`/`[c]` prefixes per game; Gen 2 chapters carry
  their gym 1-16 and `C:` songs, all validated by gen2.py), `games.json` with `{"de","en"}` texts,
  `gifts.json`. German FireRed texts use the game's names (Sevii Eilande, Eiland Eins); check facts in the pret scripts.
  `games.json` `differences` are the game page's "Unterschiede – FAQ": questions that fold open (filtered by game id). The generator validates map and
  trainer ids and computes `have`/`missing`/`only` per edition.

## Design rules

- Red shell, white display. Colors come from `Ui`: `SCREEN`/`PANEL`/`LINE` (light), `TEXT`/`DIM`/`FAINT` (dark ink),
  `HI` (gold-brown) and `TEAL` for small pixel labels on white (never `GOLD`/`CYAN` as text), `KEY` for neutral keys.
  `Ui.panel(c, tint)` gives a tinted card. Pixel-font labels are at least `Ui.TAG` (7 sp; `Ui.label` enforces it), section
  labels `Ui.LABEL` (8 sp); `FAINT` keeps 4.5:1 on the display, so it may be text. Dark colors only on the shell (lid, deck, settings key).
- No sideways scrolling anywhere: no `HorizontalScrollView`. Wrap with `Flow`, `Page.grid`/`rows`, a fitted row of
  equal keys (auto-size text), or move choices into a `Sheet`. Map panning (`PanView`, `WorldView`) is the only
  exception.
- Modern and consistent: flat surfaces, soft shadows, rounded corners, white search fields. No retro LCD boxes on
  the display (the LCD title in the lid is the one exception).
- One-pager feel: pages scroll vertically; new tiles enter with `Ui.stagger` and `Page.reveal()`.
- Every button is a `Key` (or `Cartridge`): click sound, haptics, press animation, gold focus ring for controllers.
  A = confirm, B = back, Start = overview, L1/R1 = previous/next where it makes sense.
- Landscape (`Ui.land`): the shell has two side columns of `SIDE_DP` (lid left, keys right); the LCD wraps between
  words, shrinks to fit the longest word and hyphenates. Turning the device calls `Screen.rebuild()` on every page
  (state lives in fields; override to skip sounds, see MonScreen/DexScreen). Pages use the width: `Page.Entry` (header
  left, details right), `Page.cards` (two columns), `Page.Tiles` (columns from the real width, also in sheets and
  half columns), the battle wheel beside the matchups. Test both orientations and a turn on each changed page.
- Keep it snappy: transitions around 200 to 400 ms, honour `Ui.motion` (system animation scale) via `Ui.ms`.

## Content rules

- Copyrighted game media (music, sprites, maps, box art) must not be committed or bundled in the APK; the app
  fetches them at runtime from pret PokeAPI and libretro-thumbnails. Facts (stats, learnsets, encounter tables,
  prize lists) and our own texts are fine.
- Check facts in the walkthrough against at least one source (Serebii, PokéWiki; Bulbapedia blocks automated reads).
  pret's data files (e.g. `data/events/prizes.asm`) are the game itself and count as a source.

## Docs

- `README.md` (English, shown by default on GitHub) and `README.de.md` (German) are the same document; keep them in
  step. Badge buttons at the top switch between them.
- The README holds only "What's new in x.y.z?" / "Was ist neu in x.y.z?" and "Fixes" of the current release: only
  what changed against the last release (bugs that existed only in dev builds of the same version are not "Fixes").
  Older notes live in the GitHub releases (linked below "What's new"). Replace them when the next version starts.
- The features table stays short: one crisp line per feature.
- No personal data in the docs (no names, e-mails, own devices).
- Keep this file current while working and under 200 lines.

## Testing

- Test UI changes in an emulator, not by injecting input on the owner's devices.
- AVD `pg` (Android 36, 1080x2400): `~/Android/Sdk/emulator/emulator -avd pg -no-window -no-audio -gpu
  swiftshader_indirect &`, then `adb install -r out/pocket-guide.apk`. Test with 3-button navigation:
  `adb shell cmd overlay enable com.android.internal.systemui.navbar.threebutton`.
- If `pg` is busy (another session tests on emulator-5554), use the second AVD `pg2` (same config, fresh data):
  `emulator -avd pg2 -port 5556 -no-window -no-audio -no-snapshot -gpu swiftshader_indirect &`, then `adb -s emulator-5556 ...`.
- The headless emulator is slow: wait a few seconds after taps before `adb exec-out screencap -p`. Crashes:
  `adb logcat -d -b crash`. The release APK is not debuggable (no `run-as`).
