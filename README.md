<div align="center">

# PockétGuide

**Your Pokédex for the pocket: Pokédex, walkthrough, region map and battle helper for every Pokémon edition.**

[![Latest release](https://img.shields.io/github/v/release/baneoffafnir/pocket-guide?label=Release&color=DC0A2D)](https://github.com/baneoffafnir/pocket-guide/releases/latest)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)](#installation)
[![Obtainium](https://img.shields.io/badge/Updates-Obtainium-7B61FF)](#updates-with-obtainium)
![Languages](https://img.shields.io/badge/Languages-Deutsch%20%7C%20English-2A75FF)
![Status](https://img.shields.io/badge/Status-Kanto%20done-FFCB05)

[**Download**](https://github.com/baneoffafnir/pocket-guide/releases/latest) ·
[New in 0.1.6](#whats-new-in-016) · [Features](#features) · [Installation](#installation) · [Building](#building-it-yourself) · [Legal](#legal)

[![Deutsch](https://img.shields.io/badge/Deutsch-wechseln-555E6B?style=for-the-badge)](README.de.md)
[![English](https://img.shields.io/badge/English-active-DC0A2D?style=for-the-badge)](README.md)

</div>

> [!IMPORTANT]
> **PockétGuide is an unofficial, non-commercial fan project.** It is not affiliated with, endorsed or reviewed by
> Nintendo, Creatures Inc., GAME FREAK inc. or The Pokémon Company. Pokémon, its world, characters, names, music and
> graphics are **not my intellectual property** but that of their rights holders. See [Legal](#legal).

> [!NOTE]
> **Built together with AI:** PockétGuide is developed together with [Claude Code](https://claude.com/claude-code).
> I guide, review and test every change myself. If AI-assisted development isn't for you, there is surely a project
> out there that suits you better, and that's perfectly fine.

---

## What's new in 0.1.6?

- **Gold, Silver and Crystal:** Johto is here with the Pokédex and items of all three editions: 251 Pokémon with places by time of day, Headbutt trees, swarms and the Bug-Catching Contest, 192 items with every place to get them, and the battle helper with Steel and Dark. Music and cries come from a recreated Gen 2 sound engine, and entries show the original Gold, Silver and Crystal sprites in colour. The walkthrough leads in 37 chapters from New Bark Town through Kanto to Mt. Silver, with the differences between the three editions, all 16 badges and the maps in their original Game Boy Color colours. The region map shows Johto and Kanto as one world, joined at the Victory Road gate as in the game, with every town, route and dungeon, and finds where a Pokémon lives.
- **Landscape:** turned sideways, every page uses the width. Entries show the picture on the left and the details on the right, the battle helper puts the type wheel beside the matchups. Regions, chapters and adventures sit in two columns, all cartridges of a region in one row. Turning the device keeps the page where it was.
- **Progress per edition:** mark Pokémon as seen or caught and tick off every item you picked up, in the item entry or right in the chapter. The Pokédex dial shows the marks and filters by progress, the game page and adventures keep count. Settings can start any edition over.
- **Team planner:** the battle helper plans a team of six for each edition. It sums up what makes the team strong, shows for every gym leader, the Elite Four and the Champion who on the team fares best at its level and with the moves it has learned by then (or to which level to train and which type would help), and in a matrix how hard each type hits each member. Only real weak spots are flagged; the next opponents are open, later ones fold out. Tapping a suggested type shows fitting Pokémon for free slots. Levels can be typed in, and evolving or removing can be undone. Past its evolution level a member can evolve with one tap (or stay, as when you cancel with B). Entries add a Pokémon with one tap.
- **Storage:** Settings show what the app keeps on the device, part by part with its size, and delete pictures, box art or rendered maps, or load the game archives again.
- **National Pokédex:** on the start page, all 252 Pokémon of every edition on one dial. Each entry shows edition by edition how to get the Pokémon there (where it lives, evolve, egg, trade only, event); a tap shows the places on that edition's map, a small key opens its entry.

Older versions and their changes are listed under [Releases](https://github.com/baneoffafnir/pocket-guide/releases).

## Fixes

- In landscape the LCD title broke words in the middle, and the side columns had different widths.
- Opening an entry, the picture flying in stuttered; now it lands seamlessly.
- Tags like "≠ YELLOW" in the Pokédex dial were cut off on the right, and under "Not in …" they covered the Pokémon.
- Item pictures without artwork appear smoothed instead of as coarse pixels and load ahead in the background.
- Some English names came from later games: FireRed/LeafGreen now say Itemfinder, X Defend and X Special again (German Detektor, X-Abwehr, X-Spezial).
- Pokédex texts lost real hyphens at line ends ("DNAengineering", "Water-type" read "WATERtype").
- In Yellow, Bulbasaur's gift house in Cerulean City showed its code name instead of "Melanie's House".
- FireRed/LeafGreen: moves without an accuracy (Haze, Protect, Swift, Rain Dance ...) showed "0%" and now show a dash; the Route 22 text no longer claims Nidoran live there (it is Mankey, Rattata and Spearow; Nidoran are on Route 3).

## Features

| | |
|---|---|
| 📟 **Pokédex shell** | Looks and feels like a real Pokédex: lens, LEDs, LCD title, clicky keys. |
| 🎮 **Regions and games** | Pick a region, then your edition as a cartridge with its box art. |
| 📕 **Pokédex** | Every Pokémon on a smartwatch-style dial: stats, moves, evolutions, locations, cries. |
| 🌐 **National Pokédex** | All Pokémon of every edition, and how to get each one in which edition. |
| 🎒 **Items** | Every item with price, jingle and where to find it. |
| ✅ **Progress** | Seen and caught Pokémon, picked-up items, per edition. |
| 🔀 **Differences** | What sets each edition apart, as a short FAQ. |
| 🗺️ **Walkthrough** | Chapter by chapter, with the original maps, trainers and items. |
| 🧭 **Region map** | Zoomable Kanto from overview to original map; find any Pokémon's spots. |
| ⚔️ **Battle helper** | Type mind map for every era, counters for any Pokémon, a team planner. |
| 🔊 **Original sound** | Music, effects and cries from recreated GB, GBC and GBA sound engines. |
| 🌍 **English and German** | Switch in Settings, names included. |
| 🕹️ **Controllers** | Made for handhelds: A, B, Start, L/R and a landscape layout. |

## Installation

1. Download the APK from the [latest release](https://github.com/baneoffafnir/pocket-guide/releases/latest).
2. Open it and allow "Install unknown apps" for your browser or file manager.
3. On first start the app downloads the game data for music and maps (about 16 MB); after that almost everything works offline.

Requires Android 12 or newer. Tested on current Android phones and the Android 16 emulator.

### Updates with Obtainium

The app does not update itself. The easiest way is [Obtainium](https://github.com/ImranR98/Obtainium):

1. In Obtainium choose **Add App**.
2. Paste `https://github.com/baneoffafnir/pocket-guide` and confirm.

Obtainium reports and installs every new release. Because every version is signed with the same key, Play Protect asks
at most on the first install. In the app, the **GitHub** keys in Settings lead to the latest release and the project.

**Dev builds:** between releases, fixes and new features are published as pre-releases (e.g. `0.1.5-dev.1`). To test
them, turn on **Include prereleases** for the app in Obtainium. Without it you only get the proper releases.

## Building it yourself

```sh
./build.sh            # APK to out/pocket-guide.apk
./build.sh data       # regenerate the game data (from pret and PokeAPI)
./build.sh test       # check music and sound effects, samples as WAV in .build/wav
./build.sh install    # build and install with adb
./build.sh release    # publish release v$(cat VERSION) with APK and source ZIP on GitHub
```

Requirements: JDK 21 and the Android SDK (build tools and platform 36) in `~/Android`, plus Python 3. No Gradle needed.

<details>
<summary><b>Setting up releases (once)</b></summary>

Create a fine-grained token for this repo only with **Contents: Read and write**, then in the project folder:

```sh
echo 'baneoffafnir/pocket-guide' > .signing/github-repo
(umask 077; cat > .signing/github-token)   # paste the token, Ctrl+D
```

New version: raise `VERSION`, commit, `./build.sh release`.

**Back up the `.signing/` folder!** It holds the signing key. Without it installed apps can no longer be updated, only
reinstalled. Git ignores the folder.
</details>

## Structure

```
src/app/pocketguide/
├── core/audio     Game Boy sound: assembler for the music data, port of the original sound engine, APU emulation
├── core/io        Reading the GitHub source archives
├── data           Data, language, settings, downloads, map renderer, sound output
├── ui             Pokédex shell and navigation
├── ui/kit         Keys, icons, lens, cartridges, type badges, zoom view
└── ui/screens     Overview, region, game, Pokédex and items, entries, walkthrough, chapter, maps, battle, settings
tools/             gen1.py (game data), types.py (type charts of all generations), kanto.py (region map)
content/gen1/      Hand-written: walkthrough and tips (de/en), editions, gift Pokémon (likewise frlg/, gen2/)
assets/data/       Generated data and the generations overview
```

## Where the content comes from

PockétGuide stands on the shoulders of great community projects:

| Content | Source |
|---|---|
| Stats, types, moves, learnsets, locations, trainers, items, maps (the region map and dungeons too, with the Super Game Boy colours), music and sound effects | [pret/pokered](https://github.com/pret/pokered), [pret/pokeyellow](https://github.com/pret/pokeyellow) and [pret/pokefirered](https://github.com/pret/pokefirered) |
| German and English names, Pokédex texts, move and item descriptions | [PokeAPI](https://github.com/PokeAPI/pokeapi) |
| Animated sprites, 3D renders, artwork and item pictures | [PokeAPI/sprites](https://github.com/PokeAPI/sprites) |
| Box art of the editions | [libretro-thumbnails](https://github.com/libretro-thumbnails/Nintendo_-_Game_Boy) (Game Boy and [Game Boy Advance](https://github.com/libretro-thumbnails/Nintendo_-_Game_Boy_Advance)) |
| Fact-checking of the walkthrough and type charts | [Serebii](https://www.serebii.net), [PokéWiki](https://www.pokewiki.de), [Pokémon Database](https://pokemondb.net) |
| Pixel font | [Press Start 2P](https://fonts.google.com/specimen/Press+Start+2P) (SIL Open Font License, see `licenses/`) |

Graphics, box art, music and sounds of the games are **neither in this repo nor in the APK**. The app downloads them
on first start directly from the sources above. All sources are pinned to fixed versions.

## Legal

**PockétGuide is an unofficial fan project by fans for fans.** It is not affiliated with Nintendo, Creatures Inc.,
GAME FREAK inc. or The Pokémon Company and is not sponsored, endorsed or reviewed by them.

Pokémon and all related names, characters, places, stories, music, graphics and other content are trademarks or
copyrighted property of **Nintendo, Creatures Inc., GAME FREAK inc. and The Pokémon Company**. None of it is my idea or
my intellectual property: the world, its characters and all the thought behind them belong to their creators alone.
The game data comes from the community projects listed above; the walkthrough and tips are original descriptions of
these games.

The project is free, contains no ads and has no commercial purpose. If you are a rights holder and want something
removed, please open an issue: it will be done promptly.

*Pokémon © Nintendo / Creatures Inc. / GAME FREAK inc. · Unofficial fan project, not affiliated with or endorsed by
Nintendo, Creatures, GAME FREAK or The Pokémon Company.*
