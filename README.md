<div align="center">

<img src="docs/banner.svg" alt="Loom, your music woven around you" width="100%">

<a href="https://github.com/loommusic/android/releases/latest"><img src="docs/get-apk.svg" alt="Download the APK" height="46"></a>

[![Latest release](https://img.shields.io/github/v/release/loommusic/android?style=flat-square&label=release&labelColor=231008&color=EE7D52)](https://github.com/loommusic/android/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/loommusic/android/total?style=flat-square&labelColor=231008&color=EE7D52)](https://github.com/loommusic/android/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/loommusic/android/ci.yml?style=flat-square&label=build&labelColor=231008&color=EE7D52)](https://github.com/loommusic/android/actions)

[Features](#features) · [Install](#install) · [Build from source](#build-from-source)

</div>

<br>

<p align="center">
  <img src="docs/screens/home.webp" alt="The home page, with the daily mixes and the library" width="24%">
  <img src="docs/screens/lyrics.webp" alt="Synced lyrics over a backdrop drawn from the cover" width="24%">
  <img src="docs/screens/playlist.webp" alt="A playlist whose banner is woven from its covers" width="24%">
  <img src="docs/screens/wrapped.webp" alt="Wrapped, with listening time and the most played track" width="24%">
</p>

Loom is a native music player for Android, made with Jetpack Compose. It learns what you like, weaves a new set of mixes every day and shows the lyrics as they are sung.

## Features

<table>
  <tr>
    <td width="33%" valign="top">
      <img src="docs/icons/sparkles.svg" width="44" alt=""><br>
      <b>Daily mixes</b><br>
      Up to four mixes around your artists, plus Discovery, made of artists you have never played.
    </td>
    <td width="33%" valign="top">
      <img src="docs/icons/shuffle.svg" width="44" alt=""><br>
      <b>Quick picks</b><br>
      Songs for right now, each with the reason it is there. Refresh for another set.
    </td>
    <td width="33%" valign="top">
      <img src="docs/icons/queue.svg" width="44" alt=""><br>
      <b>Endless queue</b><br>
      When the queue runs low, Loom adds songs close to what you are playing.
    </td>
  </tr>
  <tr>
    <td valign="top">
      <img src="docs/icons/lyrics.svg" width="44" alt=""><br>
      <b>Live lyrics</b><br>
      Synced lyrics on a backdrop that takes its colours from the cover.
    </td>
    <td valign="top">
      <img src="docs/icons/sliders.svg" width="44" alt=""><br>
      <b>Studio Tools</b><br>
      Ten-band equalizer, speed, pitch, reverb and a sleep timer.
    </td>
    <td valign="top">
      <img src="docs/icons/devices.svg" width="44" alt=""><br>
      <b>Loom Connect</b><br>
      See your other devices and move playback from one to another.
    </td>
  </tr>
  <tr>
    <td valign="top">
      <img src="docs/icons/import.svg" width="44" alt=""><br>
      <b>Playlist import</b><br>
      Paste a link from Spotify, Apple Music, Deezer, YouTube or Liner.
    </td>
    <td valign="top">
      <img src="docs/icons/wrapped.svg" width="44" alt=""><br>
      <b>Wrapped, all year</b><br>
      Your top artists and songs over 7 days, 30 days, 90 days or all time.
    </td>
    <td valign="top">
      <img src="docs/icons/settings.svg" width="44" alt=""><br>
      <b>Part of the system</b><br>
      Plays in the background, with controls in notifications and on the lock screen.
    </td>
  </tr>
</table>

### A closer look

<p align="center">
  <img src="docs/screens/mix.webp" alt="A daily mix, with its woven cover and its songs" width="24%">
  <img src="docs/screens/player.webp" alt="The player, coloured by the cover" width="24%">
  <img src="docs/screens/search.webp" alt="Search, with the genres to browse" width="24%">
  <img src="docs/screens/equalizer.webp" alt="The ten-band equalizer" width="24%">
</p>

When a song has syllable timing, **Visual Lyrics** adds two more ways to read it: **Tunnel**, a 3D camera flight through the words, and **Book**, where they fill the pages of a novel.

The **equalizer** has presets for genres and for what you listen on, from earbuds to the car. **Sleeper** stops the music after 10 to 90 minutes, or at the end of the song.

### Make it yours

Light or dark, with eight accent colours.

<img src="docs/accents.svg" alt="Loom Peach, Electric Indigo, Emerald Mint, Rose Crimson, Cobalt Sky, Amber Gold, Amethyst and Coral Sunset" width="100%">

## Install

You need Android 8.0 or newer.

1. Download `Loom-<version>-android.apk` from the [latest release](https://github.com/loommusic/android/releases/latest).
2. Open it, and allow your browser to install apps if Android asks.
3. Sign in with a Loom account: email, Discord or Google.

Loom then tells you when a new version is out.

## Build from source

You need JDK 17 or 21 and the Android SDK, with platform 35.

```bash
git clone https://github.com/loommusic/android.git
cd android
sh gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. To run the tests:

```bash
sh gradlew testDebugUnitTest
```

<details>
<summary><b>Where things are</b></summary>

<br>

Everything below is in `app/src/main/java/tech/nordicproject/loom/`.

| Path | What it holds |
| :-- | :-- |
| `ui/screens/` | Pages, player, lyrics and Studio Tools |
| `ui/components/` | Player bar, track rows and woven artwork |
| `ui/theme/` | Light and dark themes, accent colours |
| `state/LoomViewModel.kt` | The state of the app |
| `audio/` | Playback, equalizer, speed, pitch and reverb |
| `data/Mixes.kt` | Daily mixes, quick picks and the endless queue |
| `data/LoomConnectClient.kt` | Loom Connect |
| `data/LoomApiClient.kt` | The Loom server |

</details>

## The rest of Loom

[Desktop](https://github.com/loommusic/desktop) · [Web app](https://github.com/loommusic/pwa) · [Server](https://github.com/loommusic/server)

<br>

<div align="center">
<sub>Album covers, songs and lyrics in the screenshots belong to their owners.</sub>
</div>
