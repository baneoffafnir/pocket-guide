<div align="center">

# PockétGuide

**Your Pokédex for the pocket: Pokédex, walkthrough, region map and battle helper for every Pokémon edition.**

[![Latest release](https://img.shields.io/github/v/release/baneoffafnir/pocket-guide?label=Release&color=DC0A2D)](https://github.com/baneoffafnir/pocket-guide/releases/latest)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)](#installation)
[![Obtainium](https://img.shields.io/badge/Updates-Obtainium-7B61FF)](#updates-with-obtainium)
![Languages](https://img.shields.io/badge/Languages-Deutsch%20%7C%20English-2A75FF)
![Status](https://img.shields.io/badge/Status-Kanto%20done-FFCB05)

[**Download**](https://github.com/baneoffafnir/pocket-guide/releases/latest) ·
[New in 0.1.5](#whats-new-in-015) · [Features](#features) · [Installation](#installation) · [Building](#building-it-yourself) · [Legal](#legal)

[![Deutsch](https://img.shields.io/badge/Deutsch-wechseln-555E6B?style=for-the-badge)](README.md)
[![English](https://img.shields.io/badge/English-active-DC0A2D?style=for-the-badge)](README.en.md)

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

## What's new in 0.1.5?

- **FireRed and LeafGreen:** both Game Boy Advance editions are fully in, as GBA modules with their original box art. A Pokédex of 227 Pokémon (Kanto, the Johto Pokémon of the Sevii Islands, breeding and events) with abilities, Gen 3 stats, gender, egg groups, tutor and egg moves and the original sprites (normal and shiny); 196 items with every place to get them; a 39-chapter walkthrough up to the Sevii Islands and Mewtwo, plus every move tutor and the event islands; hand-written tips for single Pokémon; 474 trainers with teams and pictures; a region map of Kanto and the Sevii Islands built from the GBA maps; the differences between both editions.
- **GBA sound:** music, sound effects and cries of FireRed and LeafGreen play through a recreated Game Boy Advance sound driver with the original samples. The jukebox has its own FireRed/LeafGreen list.
- **Items in the Pokédex:** a switch at the top of the dial changes between Pokémon and items. It lists all 125 items Red, Blue and Yellow hand out: balls, medicine, battle items, stones, key items, every HM and TM. Filter by category, search by name or TM number. Every item has its own page with picture, the game's jingle, description, price and every place to get it in the edition (on the ground, hidden, in a shop, as a gift, at the Game Corner, from a vending machine). TMs show their move and every Pokémon that learns it, stones the Pokémon they evolve.
- **Edition differences for items:** "≠ Yellow" or "≠ Red/Blue" marks items the other edition hands out elsewhere. On the item page, places only your edition has are marked, and below is what the other editions have instead.
- **Music makes room:** opening a Pokédex or item entry pauses the music briefly so the cry or jingle is clear, then it carries on from the same spot.
- **Regions instead of release years:** the start page groups the games by their region. FireRed, LeafGreen and Let's Go, Pikachu!/Eevee! now sit with Kanto, HeartGold/SoulSilver with Johto, Omega Ruby/Alpha Sapphire with Hoenn, Brilliant Diamond/Shining Pearl and Legends: Arceus with Sinnoh, Legends: Z-A with Kalos. Every tile shows the generations of its games (e.g. "Gen I · III · VII"); the years are gone.

Older versions and their changes are listed under [Releases](https://github.com/baneoffafnir/pocket-guide/releases).

## Fixes

- **0.1.5:** some jingles (e.g. for TMs and key items) left a continuous beep behind.
- **0.1.5:** 22 moves (e.g. Rage, Egg Bomb, Bide) showed the later games' note "This move can't be used" in the Pokédex instead of their description.
- **0.1.5:** swiping to the next Pokédex entry kept the first Pokémon's name in the LCD title.
- **0.1.5:** opening an entry from the Pokédex search left the keyboard open.
- **0.1.5:** in FireRed/LeafGreen many Pokémon lacked their second type, ability and egg group (Bulbasaur was Grass only); weaknesses, counters and the type grid are right now.
- **0.1.5:** Red/Blue/Yellow walkthrough: Thunder and Soul Badge boosts were swapped, Double Kick at level 12 is Yellow only, Misty's Starmie has no Recover, some locations are now per edition.
- **0.1.5:** baby Pokémon such as Smoochum or Pichu counted as available but said "only by trade"; now they say which Pokémon to leave at the Day Care. Event Pokémon (Lugia, Ho-Oh, Deoxys) show "event" instead of ✗.
- **0.1.5:** some small labels were tiny and too faint; they are larger and have more contrast now.
- **0.1.5:** tips corrected: Charizard learns no Flying move by itself, Surf is an HM.
- **0.1.5:** FireRed and LeafGreen were listed under Hoenn and Let's Go under Alola although all are set in Kanto; the same went for the other remakes.

## Features

| | |
|---|---|
| 📟 **Pokédex shell** | The app looks like a Pokédex: red shell, white display, glowing lens, LEDs, LCD title and real, pressable keys with click and haptics. Runs fullscreen and starts with an opening animation. |
| 🎮 **Regions and games** | Pick the region first, then the edition: games as Game Boy or GBA cartridges with their original box art, remakes with their region (FireRed, LeafGreen and Let's Go with Kanto). Red, Blue, Yellow, FireRed and LeafGreen are complete, more will follow. |
| 📕 **Pokédex** | All Pokémon of the edition (151 in Red/Blue/Yellow, 227 in FireRed/LeafGreen) on a wheel like on a smartwatch, clicking as it turns, with search and type filter. Every entry with a sharp 3D picture and its original cry: stats, moves (level, TM/HM, Yellow separately), evolutions, weaknesses, locations per edition, original sprites and tips; in FireRed/LeafGreen also abilities, gender, egg groups, tutor and egg moves. Swipe to page. |
| 🎒 **Items** | All items of the edition (125 or 196) on the same wheel, with category filter, search, price, jingle and every place to get them; differences between the editions are marked. TMs show who learns them. |
| 🔀 **Differences** | Per edition the Pokémon missing there and which editions have them, plus what is special about Yellow. |
| 🗺️ **Walkthrough** | 32 chapters (Red/Blue/Yellow) or 39 chapters up to the Sevii Islands (FireRed/LeafGreen), from Pallet Town to Mewtwo. Every map is drawn from the original data, with trainers, items and hidden items, plus bosses with their teams and the wild Pokémon of each map. Progress and badges are saved. |
| 🧭 **Region map** | All of Kanto to zoom, in FireRed/LeafGreen with the Sevii Islands: a modern overview with towns, routes, dungeons and the eight gyms that turns into the edition's original map in its Super Game Boy colours with moving water (or the GBA maps) as you zoom in, plus every dungeon floor by floor. Type a Pokémon's name and its locations pulse. |
| ⚔️ **Battle helper** | A type mind map: which type beats which? With the type charts of Gen 1, Gen 2 to 5 and Gen 6 onwards. Counters for a Pokémon are in its Pokédex entry. |
| 🔊 **Original music** | Music, sound effects and cries play through recreated Game Boy and Game Boy Advance sound engines, with a jukebox by edition. Music and effects don't get in each other's way, and each can be switched off. |
| 🌍 **German and English** | Switchable in Settings, including all Pokémon, move and place names. |
| 🕹️ **Controllers** | For handhelds like the Retroid Pocket Duo: A confirms, B goes back, Start opens the overview, L/R pages. In landscape the lens and keys sit at the sides. |

## Installation

1. Download the APK from the [latest release](https://github.com/baneoffafnir/pocket-guide/releases/latest).
2. Open it and allow "Install unknown apps" for your browser or file manager.
3. On first start the app downloads the game data for music and maps (about 11 MB); after that almost everything works offline.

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
content/gen1/      Hand-written: walkthrough and tips (de/en), editions, gift Pokémon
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
