# Free My TV — Android TV launcher

A clean, remote- and air-mouse-friendly home screen for Android TV boxes.
Big centered app tiles, a clock, a rotating landscape wallpaper, D-pad navigation,
and on-screen tools to manage the home — all in a lightweight WebView launcher that
runs on cheap boxes (tested down to WebView / Chromium 74).

Package: `com.freemytv.launcher` · Current build: **v2.7**

![version](https://img.shields.io/badge/version-2.7-blue)

## Features

- **App tiles** — large, centered, focus-highlighted; opens via D-pad **OK** or mouse click.
- **Clock + date** and a **wallpaper slideshow** that rotates every 10 minutes.
- **Air-mouse support** — the pointer works on the home screen too (hover + click), not just inside apps.
- **Free RAM** (top-right) — closes background apps and frees memory.
- **Add app** (bottom-left) — pick any installed app to add to the home.
- **Remove** (bottom-right) — apps wobble and show an ✕; pick one to remove it from the home.
- **Rearrange** — hold **OK** on a tile; it jiggles with ◀ ▶ arrows, move it, **OK** to place.
- Layout (added / removed / reordered apps) is **saved on the device** and survives reboots.
- **Back** stays on the launcher (closes the picker / exits rearrange or remove mode).

### Remote map
| Key | Action |
|-----|--------|
| Arrows + OK | move between tiles / open an app |
| Hold OK | rearrange the focused tile |
| Up | focus **Free RAM** |
| Down | focus **Add app** |
| Down → Right | focus **Remove** |
| Back | close picker / exit rearrange or remove |

## Repository layout

```
app/
  AndroidManifest.xml
  src/com/freemytv/launcher/MainActivity.java   # WebView host + JS↔Java bridge
  assets/
    index.html                                   # the entire UI (HTML/CSS/JS)
    wp1.jpg … wp8.jpg                             # wallpapers
dist/
  FreeMyTv-AndroidBox-v2.7.apk                    # prebuilt, debug-signed
build.ps1                                         # build script (Windows / PowerShell)
```

The launcher is a single `Activity` hosting a `WebView` that loads
`file:///android_asset/index.html`. All UI and logic live in `index.html`;
`MainActivity.java` exposes a small `Android` JS bridge (list/launch apps,
icons, open Settings, free RAM).

## Install (prebuilt APK)

Enable **Developer options → ADB / Network debugging** on the box, then:

```sh
adb connect <TV-IP>:5555
adb install -r dist/FreeMyTv-AndroidBox-v2.7.apk
adb shell cmd package set-home-activity com.freemytv.launcher/com.freemytv.launcher.MainActivity
```

Optional tweaks:

```sh
adb shell settings put system pointer_speed 7   # air-mouse at max speed (-7..7)
```

Reset the saved home layout back to defaults:

```sh
adb shell pm clear com.freemytv.launcher
```

## Build from source

No Android Studio required — the included `build.ps1` uses `aapt2`, `javac`, `d8`,
`zipalign` and `apksigner` directly. You need a JDK (17), the Android build-tools,
and an `android.jar` platform (API 33 used here). Edit the paths at the top of
`build.ps1`, then run it from PowerShell. It links assets, compiles, dexes,
aligns and signs a debug APK.

> Keep your debug keystore if you want `adb install -r` to update an installed
> box in place (same signature). The keystore is **not** committed to this repo.

## Notes

- Default home list seeds on first run and then becomes editable on the device.
- Built for broad compatibility (old WebView engines): no CSS `inset`/`gap`
  shorthands, `-webkit-` animation prefixes, etc.
- Live-TV apps that render on a hardware/secure video surface may show black in a
  screenshot while playing fine on the TV.

---

*Hobby project for managing a few Android TV boxes on a home LAN.*
