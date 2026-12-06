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

[![Deutsch](https://img.shields.io/badge/Deutsch-aktiv-DC0A2D?style=for-the-badge)](README.md)
[![English](https://img.shields.io/badge/English-switch-555E6B?style=for-the-badge)](README.en.md)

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

- **Feuerrot und Blattgrün:** Die beiden Game-Boy-Advance-Editionen sind komplett dabei, als GBA-Module mit Original-Cover. Pokédex mit 227 Pokémon (Kanto, die Johto-Pokémon der Sevii Eilande, Zucht und Events) samt Fähigkeiten, Gen-3-Werten, Geschlecht, Ei-Gruppen, Lehrer- und Ei-Attacken und den Original-Sprites (normal und schillernd); 196 Items mit allen Fundorten; 39 Kapitel Komplettlösung bis zu den Sevii Eilanden und Mewtu, dazu alle Attacken-Lehrer und die Event-Inseln; handgeschriebene Tipps zu einzelnen Pokémon; 474 Trainer mit Teams und Bildern; Regionskarte von Kanto und den Sevii Eilanden aus den GBA-Karten; Unterschiede zwischen beiden Editionen.
- **GBA-Sound:** Musik, Effekte und Rufe von Feuerrot und Blattgrün laufen über einen nachgebauten Game-Boy-Advance-Soundtreiber mit den Original-Samples. Die Musikbox hat eine eigene Feuerrot/Blattgrün-Liste.
- **Items im Pokédex:** Ein Schalter oben in der Lünette wechselt zwischen Pokémon und Items. Dort stehen alle 125 Items, die Rot, Blau und Gelb hergeben: Bälle, Medizin, Kampf-Items, Steine, Basis-Items, alle VM und TM. Gefiltert wird nach Kategorie, gesucht nach Name oder TM-Nummer. Jedes Item hat eine eigene Seite mit Bild, Fanfare aus dem Spiel, Beschreibung, Preis und allen Fundorten der Edition (herumliegend, versteckt, im Laden, als Geschenk, in der Spielhalle, am Automaten). Bei TMs stehen Attacke und alle Pokémon, die sie lernen, bei Steinen die Pokémon, die sich damit entwickeln.
- **Editions-Unterschiede bei Items:** „≠ Gelb“ bzw. „≠ Rot/Blau“ markiert Items, die die andere Edition woanders hergibt. Auf der Item-Seite sind Fundorte, die es nur in deiner Edition gibt, markiert, darunter steht, was die anderen Editionen stattdessen haben.
- **Musik macht Platz:** Öffnest du einen Pokédex- oder Item-Eintrag, hält die Musik kurz an, damit Ruf oder Fanfare gut zu hören sind, und läuft danach an derselben Stelle weiter.
- **Regionen statt Erscheinungsjahre:** Die Startseite sortiert die Spiele nach ihrer Region. Feuerrot, Blattgrün und Let's Go, Pikachu!/Evoli! stehen jetzt bei Kanto, HeartGold/SoulSilver bei Johto, Omega Rubin/Alpha Saphir bei Hoenn, Strahlender Diamant/Leuchtende Perle und Legenden: Arceus bei Sinnoh, Legenden: Z-A bei Kalos. Jede Kachel zeigt die Generationen ihrer Spiele (z. B. „Gen I · III · VII“), die Jahreszahlen sind weg.

Ältere Versionen und ihre Änderungen stehen bei den [Releases](https://github.com/baneoffafnir/pocket-guide/releases).

## Fixes

- **0.1.5:** Nach manchen Fanfaren (z. B. bei TMs und Basis-Items) blieb ein Dauerpiepen hängen.
- **0.1.5:** 22 Attacken (z. B. Raserei, Eierbombe, Geduld) zeigten im Pokédex statt ihrer Beschreibung den Hinweis neuerer Spiele „Diese Attacke kann nicht eingesetzt werden“.
- **0.1.5:** Beim Wischen zum nächsten Pokédex-Eintrag blieb im LCD-Display der Name des ersten Pokémon stehen.
- **0.1.5:** Öffnete man aus der Pokédex-Suche einen Eintrag, blieb die Tastatur offen.
- **0.1.5:** In Feuerrot/Blattgrün fehlten bei vielen Pokémon der zweite Typ, die zweite Fähigkeit und die zweite Ei-Gruppe (Bisasam war nur Pflanze); Schwächen, Konter und Typ-Raster stimmen jetzt.
- **0.1.5:** Komplettlösung Rot/Blau/Gelb: Donner- und Seelenorden-Bonus vertauscht, Doppelkick auf Level 12 gibt es nur in Gelb, Mistys Starmie kennt keine Genesung, einige Fundorte jetzt je Edition.
- **0.1.5:** Baby-Pokémon wie Kussilla oder Pichu galten als verfügbar, standen aber unter „Nur per Tausch“; jetzt steht dort, welches Pokémon du in die Pension bringst. Event-Pokémon (Lugia, Ho-Oh, Deoxys) zeigen „Event“ statt ✗.
- **0.1.5:** Deutsche Kategorien wie „Raupe“ oder „DNS“ heißen jetzt „Raupe-Pokémon“ und „DNS-Pokémon“.
- **0.1.5:** Kleine Beschriftungen waren teils winzig und zu blass; sie sind jetzt größer und kontrastreicher.
- **0.1.5:** Tipps korrigiert: Glurak lernt keine Flug-Attacke von selbst, Surfer ist eine VM.
- **0.1.5:** Feuerrot und Blattgrün standen bei Hoenn, Let's Go bei Alola, obwohl alle in Kanto spielen; ebenso die anderen Neuauflagen.

## Funktionen

| | |
|---|---|
| 📟 **Pokédex-Gehäuse** | Die App sieht aus wie ein Pokédex: rote Schale, weißes Display, leuchtende Linse, LEDs, LCD-Titel und echte, eindrückbare Tasten mit Klick und Haptik. Läuft im Vollbild und startet mit einer Aufklapp-Animation. |
| 🎮 **Regionen und Spiele** | Erst die Region wählen, dann die Edition: Spiele als Game-Boy- oder GBA-Module mit Original-Cover, Neuauflagen bei ihrer Region (Feuerrot, Blattgrün und Let's Go bei Kanto). Rot, Blau, Gelb, Feuerrot und Blattgrün sind komplett, weitere folgen. |
| 📕 **Pokédex** | Alle Pokémon der Edition (151 in Rot/Blau/Gelb, 227 in Feuerrot/Blattgrün) auf einem Rad wie auf einer Smartwatch, mit Klick beim Drehen, Suche und Typ-Filter. Jeder Eintrag mit scharfem 3D-Bild und Original-Ruf: Werte, Attacken (Level, TM/VM, Gelb getrennt), Entwicklungen, Schwächen, Fundorte pro Edition, Original-Sprites und Tipps; in Feuerrot/Blattgrün auch Fähigkeiten, Geschlecht, Ei-Gruppen, Lehrer- und Ei-Attacken. Wischen blättert. |
| 🎒 **Items** | Alle Items der Edition (125 bzw. 196) auf demselben Rad, mit Kategorie-Filter, Suche, Preis, Fanfare und allen Fundorten; Unterschiede zwischen den Editionen sind markiert. TMs zeigen, wer sie lernt. |
| 🔀 **Unterschiede** | Pro Edition die Pokémon, die dort fehlen, und in welchen Editionen es sie gibt, dazu die Besonderheiten von Gelb. |
| 🗺️ **Komplettlösung** | 32 Kapitel (Rot/Blau/Gelb) bzw. 39 Kapitel bis zu den Sevii Eilanden (Feuerrot/Blattgrün), von Alabastia bis Mewtu. Jede Karte wird aus den Originaldaten gezeichnet, mit Trainern, Items und versteckten Items, dazu Bosse mit Teams und die wilden Pokémon jeder Karte. Fortschritt und Orden werden gespeichert. |
| 🧭 **Regionskarte** | Ganz Kanto zum Zoomen, in Feuerrot/Blattgrün mit den Sevii Eilanden: moderne Übersicht mit Städten, Routen, Dungeons und den acht Arenen, beim Reinzoomen die Originalkarte der Edition in ihren Super-Game-Boy-Farben mit bewegtem Wasser bzw. die GBA-Karten, dazu alle Dungeons Etage für Etage. Pokémon-Name eintippen, schon pulsieren seine Fundorte. |
| ⚔️ **Kampf-Helfer** | Eine Typen-Mindmap: Welcher Typ schlägt welchen? Mit den Typentabellen von Gen 1, Gen 2 bis 5 und ab Gen 6. Konter für ein Pokémon stehen im Pokédex-Eintrag. |
| 🔊 **Original-Musik** | Musik, Soundeffekte und Rufe laufen über nachgebaute Soundengines von Game Boy und Game Boy Advance, mit Musikbox nach Edition. Musik und Effekte stören sich nicht, alles ist einzeln abschaltbar. |
| 🌍 **Deutsch und Englisch** | Umschaltbar in den Einstellungen, inklusive aller Pokémon-, Attacken- und Ortsnamen. |
| 🕹️ **Controller** | Für Handhelds wie den Retroid Pocket Duo: A bestätigt, B geht zurück, Start führt zur Übersicht, L/R blättert. Im Querformat sitzen Linse und Tasten seitlich. |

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
