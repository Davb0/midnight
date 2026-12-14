<div align="center">

<img src="fastlane/metadata/android/en-US/images/icon.png" width="128" alt="Midnight logo" />

<h1>Midnight</h1>

<h3>A pure-black YouTube Music player for me and my friends</h3>

<p>
  <a href="https://github.com/Davb0/midnight/releases/latest"><img src="https://img.shields.io/github/v/release/Davb0/midnight?style=for-the-badge&labelColor=000000&color=222222" alt="Latest release" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/Davb0/midnight?style=for-the-badge&labelColor=000000&color=222222" alt="License" /></a>
</p>

</div>

Midnight is a fork of [Metrolist](https://github.com/MetrolistGroup/Metrolist) for Android and iPhone. It keeps everything Metrolist does and adds a darker look, livelier motion and a few things to do with friends.

> [!WARNING]
> Using a third-party client to access YouTube Music may break YouTube's Terms of Service. Use it at your own risk.

## What's different

**Look and feel**

- Pure black everywhere, with frosted glass bars and cards on top
- A floating glass navigation bar
- Album art that relaxes when you pause and comes back when you press play
- A heart that pops when you like a song, and rows and cards that bounce slightly when pressed

**Listening**

- **Smart shuffle** moves songs you usually skip, and songs you heard in the last couple of hours, towards the end of the queue
- **Always skipped**: an automatic playlist of the songs you skip most, so you can clean them out
- **Car mode**: huge buttons, swipe anywhere to skip, and the screen stays on. Open it from the player menu

**Friends**

Make a private group with a few friends and an invite code:

- **Listening now**: see what everyone is playing and tap to play it too
- **Takes**: rate a song 1–5 stars with a few tags and a short note, then agree or disagree with each other
- **Crates**: a shelf of the albums you play most, with badges such as Night owl, Superfan, Explorer and On a streak
- **Taste match**: how much your crate overlaps with each friend's

Groups live on a small server you host for free on Cloudflare. See [server/README.md](server/README.md) for setup. Nothing is shared until you join a group, and you can turn off sharing what you play at any time. Leaving a group deletes everything you posted.

Everything else comes from Metrolist: playback with or without an account, no ads, lyrics, Listen Together, casting, imports from other services, music recognition and more.

## Install

### Android

Download the APK from the [latest release](https://github.com/Davb0/midnight/releases/latest) and open it. Android may ask you to allow installs from your browser or file manager.

Midnight installs next to Metrolist and doesn't replace it.

### iPhone

Midnight isn't on the App Store, so it's sideloaded with [SideStore](https://sidestore.io) (or AltStore) using a free Apple ID.

1. Install SideStore by following its guide.
2. In SideStore, add this source:
   ```
   https://github.com/Davb0/midnight/releases/latest/download/midnight-altstore.json
   ```
3. Install Midnight from the source. SideStore will show new versions there.

With a free Apple ID, apps have to be refreshed in SideStore every 7 days.

## Building

The Android app builds with Gradle:

```sh
./gradlew :androidApp:assembleFossRelease
```

The iPhone app is built by the **Release iOS** workflow on GitHub Actions. It publishes the IPA and the SideStore source as a release. Bump `appVersion` in `gradle.properties` before each release.

The developer docs in [docs/](docs/README.md) come from Metrolist and still apply.

## Credits

Midnight is built on [Metrolist](https://github.com/MetrolistGroup/Metrolist) by the Metrolist development team, which in turn uses [InnerTubeX](https://github.com/MetrolistGroup/innertubex), [MusicRecognizer](https://github.com/aleksey-saenko/MusicRecognizer) and other open-source projects. All credit for the player itself goes to them.

Like Metrolist, Midnight is licensed under the [GPL-3.0](LICENSE).

## Legal

This project is not affiliated with, funded, authorized or endorsed by YouTube, Google LLC, Metrolist or their affiliates. All trademarks belong to their respective owners.
