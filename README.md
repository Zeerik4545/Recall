# Recall

Notification history for Android, built in Material 3 Expressive.

Recall saves every notification as it arrives, so you can find what you swiped away, and read chat messages the sender deleted afterwards.

<p>
  <img src="docs/history.png" width="270" alt="History screen">
  <img src="docs/extras.png" width="270" alt="Extras screen">
</p>

## Features

**History**
- A searchable feed of every notification, grouped by day, with a filter for each app
- Chat apps save one entry per message, so a deleted message stays in your history
- Conversation view with chat bubbles
- Swipe to delete (with undo); long-press to copy, open the app, or stop saving it
- Choose which apps to save: everything except some apps, or only the apps you pick
- Skip silent (low-priority) notifications, pause saving, and keep history for 30 days, 90 days, a year or forever
- Filter by date: today, yesterday, last 7 or 30 days, or any range from a calendar; older notifications load as you scroll

**Extras** (need Recall's accessibility helper)
- Charging animation in three styles: Ring, Wave and Pulse
- An edge panel for apps and tools
- Quick Settings tiles: Caffeine, Lock screen, Screenshot and Sound mode

**Design**: Material 3 Expressive with Google Sans Flex, wallpaper colours (Material You), morphing shapes and a floating toolbar.

## Privacy

Everything stays on your phone. Recall has no internet permission, so it can't send your notifications anywhere. Music players, downloads and other ongoing notifications are never saved.

## Install

Download `Recall-1.0.apk` from [Releases](../../releases) and open it on your phone. Then:

1. Open Recall and tap **Open settings** to allow notification access.
2. Optional, for Extras: turn on Recall in **Settings → Accessibility**. On Android 13 and newer, sideloaded apps first need **App info → ⋮ → Allow restricted settings**.

Requires Android 12 or newer. Tested on a OnePlus 12 (ColorOS, Android 17).

## Build

```sh
./gradlew :app:assembleRelease
```

The build needs JDK 17 or newer and Android SDK Platform 37.2.

## Licence

Recall is released under the [MIT License](LICENSE).

## Credits

Uses [Google Sans Flex](https://github.com/googlefonts/googlesans-flex), licensed under the SIL Open Font License 1.1 (see `app/src/main/assets/licenses`).
