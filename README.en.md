<div align="center">

# PockétGuide

**Your Pokédex for the pocket: Pokédex, walkthrough, region map and battle helper for every Pokémon edition.**

[![Latest release](https://img.shields.io/github/v/release/baneoffafnir/pocket-guide?label=Release&color=DC0A2D)](https://github.com/baneoffafnir/pocket-guide/releases/latest)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)](#installation)
[![Obtainium](https://img.shields.io/badge/Updates-Obtainium-7B61FF)](#updates-with-obtainium)
![Languages](https://img.shields.io/badge/Languages-Deutsch%20%7C%20English-2A75FF)
![Status](https://img.shields.io/badge/Status-Gen%201%20done-FFCB05)

[**Download**](https://github.com/baneoffafnir/pocket-guide/releases/latest) ·
[New in 0.1.4](#whats-new-in-014) · [Features](#features) · [Installation](#installation) · [Building](#building-it-yourself) · [Legal](#legal)

[![Deutsch](https://img.shields.io/badge/Deutsch-wechseln-555E6B?style=for-the-badge)](README.md)
[![English](https://img.shields.io/badge/English-active-DC0A2D?style=for-the-badge)](README.en.md)

</div>

> [!IMPORTANT]
> **PockétGuide is an unofficial, non-commercial fan project.** It is not affiliated with, endorsed or reviewed by
> Nintendo, Creatures Inc., GAME FREAK inc. or The Pokémon Company. Pokémon, its world, characters, names, music and
> graphics are **not my intellectual property** but that of their rights holders. See [Legal](#legal).

> [!NOTE]
> **Built together with AI:** PockétGuide is developed together with [Claude Code](https://claude.com/claude-code).
> I guide, review and test every change myself, currently on a Nothing Phone 3. If AI-assisted development isn't for
> you, there is surely a project out there that suits you better, and that's perfectly fine.

---

## What's new in 0.1.4?

- **Search fixed:** search in the Pokédex and on the map works again.
- **Dev builds:** new features and fixes now come out as pre-releases first (see [Updates with Obtainium](#updates-with-obtainium)).

## What's new in 0.1.3?

- **The original map of Red, Blue and Yellow:** the region map and the dungeons now show the Game Boy games' maps instead of the FireRed/LeafGreen remake, whose maps are all redrawn and larger. They are coloured with the games' own Super Game Boy palettes: every town in its colour, Yellow with its own. Water and flowers move like in the game. Nothing extra needs to be downloaded for the map any more.
- **Real badges:** every badge has its own emblem (stone, drop, sun, flower, heart, ring, flame, leaf). Earned badges shine in their colour, the others are a pale tint. On the map, in the walkthrough and in the chapters.
- **Bezel in the Pokédex:** the Pokémon run in a tinted ring like the bezel of a watch; the one in the middle sits right in the centre of the screen. The "Trade" or "Event" tag sits right next to the Pokédex number.
- **Swipe sheets away:** sheets such as the counters close with a swipe down, from the grip at the top or anywhere while the content is scrolled to the top. A short pull springs back.
- **Battle helper:** the Pokémon of the chosen type sits closer under the mind map.
- **Folding jukebox:** each edition folds its tracks in and out with a tap; all start folded.

## What's new in 0.1.2?

- **Pokédex like on a smartwatch:** the entries run without cards along a round ring with ticks like a watch bezel; the one in the middle is big, the others shrink and fade. The wheel snaps faster and clicks softly for every entry.
- **One look for all pictures:** list, tiles and entry show the same high-resolution picture; going from the list into an entry is seamless. The original sprites are still in the entry.
- **Music and sound effects apart:** pressing a key no longer interrupts the music. Music and effects run on their own sound chips and are only mixed at the end.
- **Jukebox as a list:** every track numbered and sorted by edition, including Yellow's own tracks such as Surfing Pikachu.
- **High frame rate:** a new switch in Settings; on 90 and 120 Hz screens scrolling and animations run at the full rate. The display background is also much cheaper to draw while scrolling.
- **Bigger type mind map:** the battle helper uses the room for a much larger mind map; "Good to know" is gone. Pick a type and a Pokémon of that type from your edition hops in and cries; tap it to open its entry.
- **Your adventures:** below the cartridges on a generation's page, a card per edition with its mascot (hops and cries when tapped), the current chapter, progress and badges.
- **Dungeon maps:** Mt. Moon, Rock Tunnel, Pokémon Tower, Silph Co., Seafoam Islands, Victory Road and all other dungeons floor by floor in FireRed/LeafGreen style, right from the place on the region map.
- **Smoother map:** tapping a place flies in like Google Maps (zoom out a little, glide, zoom in). While zooming, the detailed map fades in smoothly and is drawn ahead in the background.
- **Tidied up:** the explanation below the counters and the "(Pokémon name)" in the map search are gone.

## What's new in 0.1.1?

- **Fullscreen:** status and navigation bars are hidden; a swipe from the edge brings them back briefly.
- **White display:** the Pokédex shell stays red, the screen is now light and the frame slimmer. More room for content.
- **Start page with generations only:** large tiles from top to bottom that glide in as you scroll.
- **New game picker:** tapping a generation opens its games as Game Boy cartridges with the original box art (German or English, loaded at runtime).
- **Differences on the game page:** the Pokémon missing from the edition, with small corner tags naming the editions that have them. The Game Corner prizes now live in the walkthrough (Celadon City).
- **Pokédex as a wheel:** the list turns like a drum, the entry in the middle is highlighted and snaps into place. The type filter has its own sheet.
- **Sharp pictures in the entry:** high-resolution 3D renders instead of upscaled pixel GIFs.
- **No more sideways scrolling:** everything runs top to bottom, lists wrap into rows.
- **GitHub links in Settings:** "Latest version" and "Project on GitHub".
- **New region map:** all of Kanto as a modern, flat overview with town labels, gyms and dungeons. Zooming in turns it into the detailed FireRed/LeafGreen-style town map with animated water and flowers. Tap a town to fly in, a badge below to fly to its gym; searching a Pokémon makes its locations pulse.
- **Battle helper as a type mind map:** all types on a ring; tap one to see, with animated arrows, what it is strong against, what it is weak to and where it has no effect. Counters for a specific Pokémon now live in its Pokédex entry ("Counter" key).
- **Modern keys:** flat rounded surfaces with a soft colored shadow instead of the plastic look; new navigation icons in Pokémon style (Poké Ball, Pokédex, book with Poké Ball, map, lightning); white search fields.

## Fixes

- **0.1.4:** search in the Pokédex and on the map could not be used: opening the keyboard took the focus from the search field, so typing went nowhere.
- **0.1.3:** the region map showed Kanto from FireRed/LeafGreen instead of the edition being played.
- **0.1.3:** the badges on the map looked like placeholders: all had the same icon, and the ones not yet earned were barely visible.
- **0.1.3:** the game and generation pages still showed the old progress after "Finish chapter" until the app was restarted.
- **0.1.2:** pressing a key briefly interrupted the background music.
- **0.1.2:** the "Entwicklung" (Evolution) tab in the Pokédex entry was cut off in German.
- **0.1.2:** the upper half of the lid in the start animation was as tall as the whole screen and covered the lower half.
- **0.1.2:** the numbers at the top of the generation page wrapped while counting up (151 became 15 and 1).
- **0.1.2:** names of places on the same spot overlapped on the map.
- **0.1.1:** switching the language in Settings closed the app instead of rebuilding it in the new language.

## Features

| | |
|---|---|
| 📟 **Pokédex shell** | The app looks like a Pokédex: red shell, white display, glowing lens, LEDs, LCD title and real, pressable keys with click and haptics. Runs fullscreen and starts with an opening animation. |
| 🎮 **Generations and games** | Pick the generation first, then the edition: games as Game Boy cartridges with their original box art. Gen 1 (Red, Blue, Yellow) is complete, more will follow. |
| 📕 **Pokédex** | All 151 Pokémon on a wheel like on a smartwatch, clicking as it turns, with search and type filter. Every entry with a sharp 3D picture and its original cry: stats, moves (level, TM/HM, Yellow separately), evolutions, weaknesses, locations per edition, original Game Boy sprites and tips. Swipe to page. |
| 🔀 **Differences** | Per edition the Pokémon missing there and which editions have them, plus what is special about Yellow. |
| 🗺️ **Walkthrough** | 32 chapters from Pallet Town to Mewtwo. Every map is drawn from the original data, with trainers, items and hidden items, plus bosses with their teams and the wild Pokémon of each map. Progress and badges are saved. |
| 🧭 **Region map** | All of Kanto to zoom: a modern overview with towns, routes, dungeons and the eight gyms that turns into the edition's original map in its Super Game Boy colours with moving water as you zoom in, plus every dungeon floor by floor. Type a Pokémon's name and its locations pulse. |
| ⚔️ **Battle helper** | A type mind map: which type beats which? With the type charts of Gen 1, Gen 2 to 5 and Gen 6 onwards. Counters for a Pokémon are in its Pokédex entry. |
| 🔊 **Original music** | Music, sound effects and cries play through a recreated Game Boy sound engine, with a jukebox by edition (Yellow included). Music and effects don't get in each other's way, and each can be switched off. |
| 🌍 **German and English** | Switchable in Settings, including all Pokémon, move and place names. |
| 🕹️ **Controllers** | For handhelds like the Retroid Pocket Duo: A confirms, B goes back, Start opens the overview, L/R pages. In landscape the lens and keys sit at the sides. |

## Installation

1. Download the APK from the [latest release](https://github.com/baneoffafnir/pocket-guide/releases/latest).
2. Open it and allow "Install unknown apps" for your browser or file manager.
3. On first start the app downloads the game data for music and maps (about 2.5 MB); after that almost everything works offline.

Requires Android 12 or newer. Tested on the Nothing Phone and the Android 16 emulator.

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
└── ui/screens     Overview, generation, game, Pokédex, entry, walkthrough, chapter, maps, battle, settings
tools/             gen1.py (game data), types.py (type charts of all generations), kanto.py (region map)
content/gen1/      Hand-written: walkthrough and tips (de/en), editions, gift Pokémon
assets/data/       Generated data and the generations overview
```

## Where the content comes from

PockétGuide stands on the shoulders of great community projects:

| Content | Source |
|---|---|
| Stats, types, moves, learnsets, locations, trainers, items, maps (the region map and dungeons too, with the Super Game Boy colours), music and sound effects | [pret/pokered](https://github.com/pret/pokered) and [pret/pokeyellow](https://github.com/pret/pokeyellow) |
| German and English names, Pokédex texts, move descriptions | [PokeAPI](https://github.com/PokeAPI/pokeapi) |
| Animated sprites, 3D renders and artwork | [PokeAPI/sprites](https://github.com/PokeAPI/sprites) |
| Box art of the editions | [libretro-thumbnails](https://github.com/libretro-thumbnails/Nintendo_-_Game_Boy) |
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
