<div align="center">

<img src="src/main/resources/assets/jukepad/icon.png" width="96" alt="">

# JukePad

A soundpad for [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat).<br>
Click a pad and everyone near you hears it.

Minecraft 26.3 and 26.4.1 · Fabric · client only

**English** | [Türkçe](README.tr.md)

</div>

![The JukePad menu with two sounds playing](docs/menu.png)

## What it does

- **Pads.** Every mp3 and wav file in your `sounds` folder is a pad. Click to play, click again to stop. The pad fills up as the sound plays.
- **No freeze.** Files are read while they play, so even a long song starts without stopping the game.
- **Downloads.** Paste a link from YouTube, Spotify, SoundCloud, TikTok or any other site [yt-dlp](https://github.com/yt-dlp/yt-dlp) knows, or just type the name of a song.
- **Live.** Send what plays in Spotify, in your browser or on your whole computer straight to voice chat, with the volume evened out. Windows 10 and 11 only.
- **Sound wheel.** Hold a key, point at a sound, let go.
- **Your own keys.** Give a sound one key or several held together. Volume, loop, colour and name are set per sound.
- **English and Turkish.** Follows the language of the game, or the one you pick.

| Edit a sound | Sound wheel |
| --- | --- |
| ![A sound opened for editing](docs/sound.png) | ![The sound wheel](docs/wheel.png) |

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/), [Fabric API](https://modrinth.com/mod/fabric-api) and [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat).
2. Put the JukePad jar for your Minecraft version into the `mods` folder.
3. Join a server that has Simple Voice Chat and press `Y`.

The server does not need JukePad.

## Keys

| Key | What it does |
| --- | --- |
| `Y` | Opens the menu |
| `B` (hold) | Sound wheel |
| not set | Turns live on or off |
| not set | Stops everything |

All of them can be changed in the game's Controls screen.

In the menu, left-click plays a sound and right-click edits it. Drag mp3 and wav files onto the window to add them. `Ctrl` + `V` puts a copied link straight into the box.

## Good to know

- **Spotify links** are not taken from Spotify itself. JukePad reads the name and length of the song and downloads the matching recording from YouTube.
- **One link is one sound.** Playlists and albums are not downloaded. A YouTube mix gives you the song it is built around.
- **yt-dlp** (about 25 MB) is fetched from its official GitHub releases on the first download, checked against the published SHA-256 sum and kept up to date.
- **Some sites** need [ffmpeg](https://ffmpeg.org) on your computer. YouTube does not.
- **Live from the computer** sends everything outside the game. If you are in a Discord call, that call is sent too.
- **Your files** stay where they are: sounds in `sounds`, settings in `config/jukepad`.

## Build it yourself

You need Java 25.

```sh
./gradlew build                # Minecraft 26.3
./gradlew build -Pmc=26.4.1    # Minecraft 26.4.1
```

The jar ends up in `build/<version>/libs`.

The menu can be drawn without starting the game, which is how the pictures above are made:

```sh
./gradlew test --tests "*ReadmePictures" -Ppreview=docs
```

<details>
<summary>Where things are</summary>

| Package | What is in it |
| --- | --- |
| `audio` | Reading, resampling and mixing sounds |
| `library` | The `sounds` folder and its waveforms |
| `download` | Links, Spotify pages, yt-dlp and making mp3 files |
| `live` | Capturing audio from Windows |
| `voice` | The connection to Simple Voice Chat |
| `input` | Keys held together |
| `ui` | The menu, the wheel and the in-game display, without any game classes |
| `mc`, `mixin` | The connection to Minecraft |
| `compat` | What differs between versions, in `src/mc26.3` and `src/mc26.4` |

`tools/Assets.java` draws the letters and icons the menu uses.

</details>

## Licence

Copyright (c) 2026 NullMan. All rights reserved, see [LICENSE](LICENSE).

JukePad uses the [Geist](https://github.com/vercel/geist-font) typeface (OFL 1.1), [Lucide](https://lucide.dev) icons (ISC) and [JLayer](https://github.com/libgdx/jlayer-gdx) (LGPL 2.1). It is not affiliated with Mojang, Spotify or YouTube.
