<div align="center">

# PockétGuide

**Dein Pokédex für die Hosentasche: Pokédex, Komplettlösung, Regionskarte und Kampf-Helfer für jede Pokémon-Edition.**

[![Neuestes Release](https://img.shields.io/github/v/release/baneoffafnir/pocket-guide?label=Release&color=DC0A2D)](https://github.com/baneoffafnir/pocket-guide/releases/latest)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)](#installation)
[![Obtainium](https://img.shields.io/badge/Updates-Obtainium-7B61FF)](#updates-mit-obtainium)
![Sprachen](https://img.shields.io/badge/Sprachen-Deutsch%20%7C%20English-2A75FF)
![Status](https://img.shields.io/badge/Status-Kanto%20fertig-FFCB05)

[**Download**](https://github.com/baneoffafnir/pocket-guide/releases/latest) ·
[Neu in 0.1.5](#was-ist-neu-in-015) · [Funktionen](#funktionen) · [Installation](#installation) · [Bauen](#selbst-bauen) · [Rechtliches](#rechtliches)

[![Deutsch](https://img.shields.io/badge/Deutsch-aktiv-DC0A2D?style=for-the-badge)](README.de.md)
[![English](https://img.shields.io/badge/English-switch-555E6B?style=for-the-badge)](README.md)

</div>

> [!IMPORTANT]
> **PockétGuide ist ein inoffizielles, nicht-kommerzielles Fanprojekt.** Es steht in keiner Verbindung zu Nintendo,
> Creatures Inc., GAME FREAK inc. oder The Pokémon Company und wird von ihnen weder unterstützt noch geprüft.
> Pokémon, die Welt, die Figuren, Namen, Musik und Grafiken sind **nicht mein geistiges Eigentum**, sondern das ihrer
> Rechteinhaber. Mehr dazu unter [Rechtliches](#rechtliches).

> [!NOTE]
> **Gemeinsam mit KI entwickelt:** PockétGuide entsteht zusammen mit [Claude Code](https://claude.com/claude-code).
> Jede Änderung begleite, prüfe und teste ich selbst. Wer mit KI-gestützter Entwicklung nichts anfangen kann,
> findet bestimmt ein Projekt, das besser zu ihm passt, und das ist völlig in Ordnung.

---

## Was ist neu in 0.1.5?

- **Feuerrot und Blattgrün:** Beide GBA-Editionen sind komplett dabei: 227 Pokémon mit Fähigkeiten, Gen-3-Werten und Ei-Gruppen, 196 Items, 39 Kapitel Komplettlösung inklusive Sevii Eilande, Attacken-Lehrer und Event-Inseln, 474 Trainer und eine Regionskarte aus den GBA-Karten.
- **GBA-Sound:** Musik, Effekte und Rufe über einen nachgebauten Game-Boy-Advance-Soundtreiber, mit eigener Musikbox-Liste.
- **Items im Pokédex:** Umschalten zwischen Pokémon und Items. Jedes Item mit Bild, Fanfare, Preis und allen Fundorten je Edition; TMs zeigen, wer sie lernt.
- **Unterschiede-FAQ:** Jede Spielseite beantwortet die typischen Fragen zu ihrer Edition in aufklappbaren Karten.
- **Kampf-Helfer:** Alle Pokémon des gewählten Typs deiner Edition als Raster unter der Typen-Karte.
- **Musik macht Platz:** Beim Öffnen eines Eintrags pausiert die Musik für Ruf oder Fanfare und läuft dann weiter.
- **Regionen statt Jahreszahlen:** Die Startseite sortiert die Spiele nach Region, Neuauflagen stehen bei ihrer Region.
- **Englisch zuerst:** Eine neue Installation startet auf Englisch; die Sprache aus den Einstellungen bleibt über Updates hinweg erhalten.

Ältere Versionen und ihre Änderungen stehen bei den [Releases](https://github.com/baneoffafnir/pocket-guide/releases).

## Fixes

- 22 Attacken (z. B. Raserei, Eierbombe, Geduld) zeigten statt ihrer Beschreibung einen Hinweis neuerer Spiele.
- Beim Wischen zum nächsten Pokédex-Eintrag blieb im LCD-Display der Name des ersten Pokémon stehen.
- Öffnete man aus der Pokédex-Suche einen Eintrag, blieb die Tastatur offen.
- Neuauflagen standen bei der falschen Region (Feuerrot/Blattgrün bei Hoenn, Let's Go bei Alola).
- Komplettlösung und Tipps Rot/Blau/Gelb: Donner- und Seelenorden-Bonus waren vertauscht, Doppelkick auf Level 12 gibt es nur in Gelb, Mistys Starmie kennt keine Genesung, Surfer ist eine VM, einige Fundorte stehen jetzt je Edition.
- Kleine Beschriftungen waren teils winzig und zu blass; sie sind jetzt größer und kontrastreicher.
- Deutsche Kategorien wie „Raupe“ heißen jetzt „Raupe-Pokémon“.

## Funktionen

| | |
|---|---|
| 📟 **Pokédex-Gehäuse** | Sieht aus und fühlt sich an wie ein echter Pokédex: Linse, LEDs, LCD, klickende Tasten. |
| 🎮 **Regionen und Spiele** | Region wählen, dann die Edition als Modul mit Original-Cover. |
| 📕 **Pokédex** | Alle Pokémon auf einem Rad wie bei einer Smartwatch: Werte, Attacken, Entwicklungen, Fundorte, Rufe. |
| 🎒 **Items** | Jedes Item mit Preis, Fanfare und Fundorten. |
| 🔀 **Unterschiede** | Was jede Edition besonders macht, als kurze FAQ. |
| 🗺️ **Komplettlösung** | Kapitel für Kapitel, mit Originalkarten, Trainern und Items. |
| 🧭 **Regionskarte** | Kanto zum Zoomen, von der Übersicht bis zur Originalkarte; Fundorte jedes Pokémon. |
| ⚔️ **Kampf-Helfer** | Typen-Mindmap für jede Ära, Konter für jedes Pokémon. |
| 🔊 **Original-Sound** | Musik, Effekte und Rufe aus nachgebauten GB- und GBA-Soundengines. |
| 🌍 **Englisch und Deutsch** | Umschaltbar in den Einstellungen, samt aller Namen. |
| 🕹️ **Controller** | Für Handhelds gemacht: A, B, Start, L/R und Querformat. |

## Installation

1. Die APK aus dem [neuesten Release](https://github.com/baneoffafnir/pocket-guide/releases/latest) herunterladen.
2. Öffnen und „Unbekannte Apps installieren“ für den Browser oder Dateimanager erlauben.
3. Beim ersten Start lädt die App die Spieldaten für Musik und Karten (etwa 11 MB), danach läuft fast alles offline.

Benötigt Android 12 oder neuer. Getestet auf aktuellen Android-Smartphones und im Android-16-Emulator.

### Updates mit Obtainium

Die App aktualisiert sich nicht selbst. Am bequemsten geht es mit [Obtainium](https://github.com/ImranR98/Obtainium):

1. In Obtainium **App hinzufügen** wählen.
2. `https://github.com/baneoffafnir/pocket-guide` einfügen und bestätigen.

Obtainium meldet und installiert jedes neue Release. Weil jede Version mit demselben Schlüssel signiert ist, fragt
Play Protect höchstens bei der ersten Installation nach. In der App führen die **GitHub**-Tasten in den Einstellungen
zum neuesten Release und zum Projekt.

**Dev-Builds:** Zwischen den Releases erscheinen Fixes und neue Funktionen als Vorabversion (z. B. `0.1.5-dev.1`).
Wer sie testen will, schaltet in Obtainium bei der App **Vorabversionen einbeziehen** ein. Ohne den Schalter kommen
nur die richtigen Releases.

## Selbst bauen

```sh
./build.sh            # APK nach out/pocket-guide.apk
./build.sh data       # Spieldaten neu erzeugen (aus pret und PokeAPI)
./build.sh test       # Musik und Soundeffekte prüfen, Beispiele als WAV nach .build/wav
./build.sh install    # bauen und per adb installieren
./build.sh release    # Release v$(cat VERSION) mit APK und Quellcode-ZIP auf GitHub veröffentlichen
```

Voraussetzungen: JDK 21 und das Android SDK (Build-Tools und Plattform 36) unter `~/Android`, dazu Python 3.
Gradle wird nicht gebraucht.

<details>
<summary><b>Releases einrichten (einmalig)</b></summary>

Einen Fine-grained Token nur für dieses Repo mit **Contents: Read and write** erstellen, dann im Projektordner:

```sh
echo 'baneoffafnir/pocket-guide' > .signing/github-repo
(umask 077; cat > .signing/github-token)   # Token einfügen, Strg+D
```

Neue Version: `VERSION` erhöhen, committen, `./build.sh release`.

**Den Ordner `.signing/` sichern!** Er enthält den Signaturschlüssel. Ohne ihn lassen sich installierte Apps nicht mehr
aktualisieren, nur neu installieren. Git ignoriert den Ordner.
</details>

## Aufbau

```
src/app/pocketguide/
├── core/audio     Game-Boy-Sound: Assembler für die Notendaten, Port der Original-Soundengine, APU-Emulation
├── core/io        Lesen der GitHub-Quellarchive
├── data           Daten, Sprache, Einstellungen, Downloads, Karten-Renderer, Sound-Ausgabe
├── ui             Pokédex-Gehäuse und Navigation
├── ui/kit         Tasten, Icons, Linse, Module, Typ-Abzeichen, Zoom-Ansicht
└── ui/screens     Übersicht, Region, Spiel, Pokédex und Items, Einträge, Lösung, Kapitel, Karten, Kampf, Einstellungen
tools/             gen1.py (Spieldaten), types.py (Typentabellen aller Generationen), kanto.py (Regionskarte)
content/gen1/      Handgeschrieben: Komplettlösung und Tipps (de/en), Editionen, Geschenk-Pokémon
assets/data/       Erzeugte Daten und die Generationen-Übersicht
```

## Woher die Inhalte kommen

PockétGuide steht auf den Schultern großartiger Community-Projekte:

| Inhalt | Quelle |
|---|---|
| Werte, Typen, Attacken, Lernsets, Fundorte, Trainer, Items, Karten (auch Regionskarte und Dungeons, mit den Super-Game-Boy-Farben), Musik und Soundeffekte | [pret/pokered](https://github.com/pret/pokered), [pret/pokeyellow](https://github.com/pret/pokeyellow) und [pret/pokefirered](https://github.com/pret/pokefirered) |
| Deutsche und englische Namen, Pokédex-Texte, Attacken- und Item-Beschreibungen | [PokeAPI](https://github.com/PokeAPI/pokeapi) |
| Animierte Sprites, 3D-Bilder, Artworks und Item-Bilder | [PokeAPI/sprites](https://github.com/PokeAPI/sprites) |
| Cover der Editionen | [libretro-thumbnails](https://github.com/libretro-thumbnails/Nintendo_-_Game_Boy) (Game Boy und [Game Boy Advance](https://github.com/libretro-thumbnails/Nintendo_-_Game_Boy_Advance)) |
| Faktenprüfung der Komplettlösung und der Typentabellen | [Serebii](https://www.serebii.net), [PokéWiki](https://www.pokewiki.de), [Pokémon Database](https://pokemondb.net) |
| Pixelschrift | [Press Start 2P](https://fonts.google.com/specimen/Press+Start+2P) (SIL Open Font License, siehe `licenses/`) |

Grafiken, Cover, Musik und Klänge der Spiele liegen **weder in diesem Repo noch in der APK**. Die App lädt sie beim ersten
Start direkt von den genannten Quellen. Alle Quellen sind auf feste Versionen gepinnt.

## Rechtliches

**PockétGuide ist ein inoffizielles Fanprojekt von Fans für Fans.** Es ist nicht mit Nintendo, Creatures Inc.,
GAME FREAK inc. oder The Pokémon Company verbunden und wird von ihnen weder gesponsert, unterstützt noch geprüft.

Pokémon und alle zugehörigen Namen, Figuren, Orte, Geschichten, Musik, Grafiken und sonstigen Inhalte sind Marken
beziehungsweise urheberrechtlich geschütztes Eigentum von **Nintendo, Creatures Inc., GAME FREAK inc. und
The Pokémon Company**. Nichts davon ist meine Idee oder mein geistiges Eigentum: Die Welt, ihre Figuren und alles
Gedankengut dahinter gehören allein ihren Schöpfern. Die Spieldaten stammen aus den oben genannten
Community-Projekten, die Komplettlösung und die Tipps sind eigene Beschreibungen dieser Spiele.

Das Projekt ist kostenlos, enthält keine Werbung und verfolgt keine kommerziellen Zwecke. Wenn du Rechteinhaber bist
und etwas entfernt haben möchtest, eröffne bitte ein Issue: Es wird umgehend umgesetzt.

*Pokémon © Nintendo / Creatures Inc. / GAME FREAK inc. · Unofficial fan project, not affiliated with or endorsed by
Nintendo, Creatures, GAME FREAK or The Pokémon Company.*
