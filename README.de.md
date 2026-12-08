<div align="center">

# PockétGuide

**Dein Pokédex für die Hosentasche: Pokédex, Komplettlösung, Regionskarte und Kampf-Helfer für jede Pokémon-Edition.**

[![Neuestes Release](https://img.shields.io/github/v/release/baneoffafnir/pocket-guide?label=Release&color=DC0A2D)](https://github.com/baneoffafnir/pocket-guide/releases/latest)
[![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)](#installation)
[![Obtainium](https://img.shields.io/badge/Updates-Obtainium-7B61FF)](#updates-mit-obtainium)
![Sprachen](https://img.shields.io/badge/Sprachen-Deutsch%20%7C%20English-2A75FF)
![Status](https://img.shields.io/badge/Status-Kanto%20fertig-FFCB05)

[**Download**](https://github.com/baneoffafnir/pocket-guide/releases/latest) ·
[Neu in 0.1.6](#was-ist-neu-in-016) · [Funktionen](#funktionen) · [Installation](#installation) · [Bauen](#selbst-bauen) · [Rechtliches](#rechtliches)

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

## Was ist neu in 0.1.6?

- **Gold, Silber und Kristall:** Johto ist da, mit Pokédex und Items aller drei Editionen: 251 Pokémon mit Fundorten nach Tageszeit, Kopfnuss-Bäumen, Schwärmen und Käferturnier, dazu 192 Items mit allen Fundorten und der Kampf-Helfer mit Stahl und Unlicht. Musik und Rufe kommen aus einem Nachbau der Gen-2-Soundengine, die Einträge zeigen die Original-Sprites von Gold, Silber und Kristall in Farbe. Die Lösung führt in 37 Kapiteln von Neuborkia über Kanto bis zum Silberberg, mit den Unterschieden der drei Editionen, allen 16 Orden und den Karten in ihren originalen Game-Boy-Color-Farben. Die Regionskarte zeigt Johto und Kanto als eine Welt, verbunden am Tor zur Siegesstraße wie im Spiel, mit allen Städten, Routen und Dungeons, und findet, wo ein Pokémon lebt.
- **Querformat:** Gedreht nutzt jede Seite die Breite. Einträge zeigen links das Bild und rechts die Infos, der Kampf-Helfer das Typ-Rad neben den Stärken. Regionen, Kapitel und Abenteuer stehen in zwei Spalten, alle Module einer Region in einer Reihe. Beim Drehen bleibt die Seite offen, wo sie war.
- **Fortschritt pro Edition:** Markiere Pokémon als gesehen oder gefangen und hake jedes Item ab, das du eingesammelt hast, im Item-Eintrag oder direkt im Kapitel. Das Pokédex-Rad zeigt Markierungen und filtert nach Fortschritt, Spielseite und Abenteuer zählen mit. In den Einstellungen lässt sich jede Edition neu starten.
- **Teamplaner:** Der Kampf-Helfer plant pro Edition ein Team aus sechs Pokémon. Er fasst zusammen, was das Team stark macht, zeigt für jeden Arenaleiter, die Top Vier und den Champ, wer im Team mit seinem Level und den bis dahin gelernten Attacken am besten dasteht (oder bis zu welchem Level man trainieren sollte und welcher Typ helfen würde), und in einer Matrix, wie hart jeder Typ jedes Mitglied trifft. Markiert werden nur echte Schwachstellen; die nächsten Gegner stehen offen, spätere klappen auf. Ein Tipp auf einen vorgeschlagenen Typ zeigt passende Pokémon für freie Plätze. Level lassen sich eintippen, Entwickeln und Entfernen kann man rückgängig machen. Über seinem Entwicklungslevel entwickelt sich ein Mitglied mit einem Tipp (oder bleibt, wie beim Abbrechen mit B). Einträge nehmen ein Pokémon mit einem Tipp ins Team.
- **Speicher:** Die Einstellungen zeigen, was die App auf dem Gerät ablegt, nach Teilen mit ihrer Größe, und löschen Bilder, Cover oder gezeichnete Karten oder laden die Spielarchive neu.
- **Nationaler Pokédex:** Auf der Startseite alle 252 Pokémon aller Editionen auf einem Rad. Jeder Eintrag zeigt Edition für Edition, wie man das Pokémon dort bekommt (Fundort, Entwicklung, Ei, nur Tausch, Event); ein Tipp zeigt die Fundorte auf der Karte der Edition, eine kleine Taste öffnet ihren Eintrag.

Ältere Versionen und ihre Änderungen stehen bei den [Releases](https://github.com/baneoffafnir/pocket-guide/releases).

## Fixes

- Im Querformat brach der Titel im LCD-Display mitten im Wort um („ÜBERSI/CHT“), und die Seitenleisten waren unterschiedlich breit.
- Beim Öffnen eines Eintrags ruckelte das hineinfliegende Bild; jetzt landet es nahtlos.
- Kennzeichnungen wie „≠ GELB“ im Pokédex-Rad wurden rechts abgeschnitten, und unter „Nicht in …“ verdeckten sie die Pokémon.
- Item-Bilder ohne Artwork erscheinen geglättet statt als grobe Pixel und laden im Hintergrund vor.
- Einige Namen stammten aus späteren Spielen: Feuerrot/Blattgrün sagen wieder Detektor, X-Abwehr und X-Spezial (englisch Itemfinder, X Defend, X Special).
- Pokédex-Texte verloren echte Bindestriche am Zeilenende („Urzeit-Pokémon“ stand als „URZEITPokémon“, „Anfänger-Trainer“ als „AnfängerTRAINER“).
- In Gelb zeigte Melanies Haus in Azuria City, wo es Bisasam gibt, seinen internen Namen.
- FireRed/LeafGreen: Attacken ohne Genauigkeit (Dunkelnebel, Schutzschild, Sternschauer, Regentanz ...) zeigten „0 %“ und zeigen jetzt einen Strich; der Text zu Route 22 behauptet nicht mehr, dort lebten Nidoran (dort sind Menki, Rattfratz und Habitak; Nidoran gibt es auf Route 3).

## Funktionen

| | |
|---|---|
| 📟 **Pokédex-Gehäuse** | Sieht aus und fühlt sich an wie ein echter Pokédex: Linse, LEDs, LCD, klickende Tasten. |
| 🎮 **Regionen und Spiele** | Region wählen, dann die Edition als Modul mit Original-Cover. |
| 📕 **Pokédex** | Alle Pokémon auf einem Rad wie bei einer Smartwatch: Werte, Attacken, Entwicklungen, Fundorte, Rufe. |
| 🌐 **Nationaler Pokédex** | Alle Pokémon aller Editionen, und wie man jedes in welcher Edition bekommt. |
| 🎒 **Items** | Jedes Item mit Preis, Fanfare und Fundorten. |
| ✅ **Fortschritt** | Gesehene und gefangene Pokémon, eingesammelte Items, je Edition. |
| 🔀 **Unterschiede** | Was jede Edition besonders macht, als kurze FAQ. |
| 🗺️ **Komplettlösung** | Kapitel für Kapitel, mit Originalkarten, Trainern und Items. |
| 🧭 **Regionskarte** | Kanto zum Zoomen, von der Übersicht bis zur Originalkarte; Fundorte jedes Pokémon. |
| ⚔️ **Kampf-Helfer** | Typen-Mindmap für jede Ära, Konter für jedes Pokémon, ein Teamplaner. |
| 🔊 **Original-Sound** | Musik, Effekte und Rufe aus nachgebauten Soundengines von GB, GBC und GBA. |
| 🌍 **Englisch und Deutsch** | Umschaltbar in den Einstellungen, samt aller Namen. |
| 🕹️ **Controller** | Für Handhelds gemacht: A, B, Start, L/R und Querformat. |

## Installation

1. Die APK aus dem [neuesten Release](https://github.com/baneoffafnir/pocket-guide/releases/latest) herunterladen.
2. Öffnen und „Unbekannte Apps installieren“ für den Browser oder Dateimanager erlauben.
3. Beim ersten Start lädt die App die Spieldaten für Musik und Karten (etwa 16 MB), danach läuft fast alles offline.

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
content/gen1/      Handgeschrieben: Komplettlösung und Tipps (de/en), Editionen, Geschenk-Pokémon (ebenso frlg/, gen2/)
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
