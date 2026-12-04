<div align="center">

<img src="docs/img/icon.png" alt="Matte app icon" width="120">

<h1>Matte</h1>

<p><b>Solid, readable notification cards. One tap, no root, fully reversible.</b></p>

<p>Made by <a href="https://www.youtube.com/channel/UCW9BqnLNdhOjRBsHnhXZjjA"><b>lazyneil</b></a></p>

<a href="https://github.com/nathanrodrigues2111/matte/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/nathanrodrigues2111/matte?label=release&color=4655d9"></a>
<a href="https://github.com/nathanrodrigues2111/matte/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/nathanrodrigues2111/matte/total?color=4655d9"></a>
<img alt="Platform Android" src="https://img.shields.io/badge/platform-Android-3ddc84">
<img alt="No root" src="https://img.shields.io/badge/root-not%20required-2ea043">
<a href="LICENSE"><img alt="License MIT" src="https://img.shields.io/badge/license-MIT-lightgrey"></a>

<p>
<a href="https://nathanrodrigues2111.github.io/matte/"><b>Website</b></a> &nbsp;·&nbsp;
<a href="https://github.com/nathanrodrigues2111/matte/releases/latest"><b>Download APK</b></a> &nbsp;·&nbsp;
<a href="#how-it-works"><b>How it works</b></a> &nbsp;·&nbsp;
<a href="https://www.youtube.com/channel/UCW9BqnLNdhOjRBsHnhXZjjA"><b>YouTube</b></a>
</p>

</div>

## Before and after

| ColorOS 17 glass | Matte |
| :---: | :---: |
| <img src="docs/img/glass.png?v=0.3.0" alt="ColorOS 17 glass notification card, white text on light grey, hard to read" width="380"> | <img src="docs/img/matte.png?v=0.3.0" alt="Matte on: solid dark notification card with clear white text" width="380"> |

Real screenshots from a OnePlus 15 on ColorOS 17.0.0.102.

## Screenshots

<p align="center">
<img src="docs/img/app-1.png?v=0.3.0" alt="Matte main screen: Matte is on" width="250">
<img src="docs/img/app-2.png?v=0.3.0" alt="Matte setup done with Shizuku, re-apply after restart, Quick Settings tile" width="250">
<img src="docs/img/app-3.png?v=0.3.0" alt="Matte test notification and Experimental notification dropdown slider set to Dark" width="250">
</p>

## Why

ColorOS 17 draws heads-up banners and shade cards as light grey frosted glass with white text. Over light apps they are close to unreadable, and no setting fixes it. Matte makes the cards solid and dark, with full-contrast text.

## Quick start

**On the phone, with Shizuku (recommended)**

1. Install and start [Shizuku](https://shizuku.rikka.app/).
2. Install Matte from [Releases](https://github.com/nathanrodrigues2111/matte/releases/latest) and allow Shizuku access.
3. Switch Matte on, or add the Matte tile to Quick Settings.
4. Optional: under Experimental, pick how dark the notification dropdown is (Dark is the default).

Matte turns itself back on after a reboot once Shizuku is running.

**On a rooted phone, with root**

1. Install Matte from [Releases](https://github.com/nathanrodrigues2111/matte/releases/latest).
2. Open Matte, choose **Use root**, and allow Matte in your root manager (Magisk, KernelSU or APatch).
3. Switch Matte on, or add the Matte tile to Quick Settings.

No Shizuku needed. With "Re-apply automatically" on, Matte turns itself back on after a reboot as soon as the phone has booted. Root is optional: the app runs the same two commands as the adb method through `su`, nothing else changes.

**From a computer, with adb**

```sh
adb shell setprop debug.systemui.gaussblur_level 3 && adb shell am crash com.android.systemui    # on
adb shell setprop debug.systemui.gaussblur_level -1 && adb shell am crash com.android.systemui   # off
```

Or use `scripts/matte.sh` (macOS, Linux) or `scripts\matte.bat` (Windows) with `on`, `off` or `status`.

Getting `adb: more than one device/emulator`? See the [FAQ](#faq).

## How it works

ColorOS 17 picks a blur level for SystemUI (the status bar, notification shade and heads-up banners) based on how powerful the phone is. High-end phones get the frosted glass. Low-end phones get levels that skip blur and paint notification cards solid. Matte asks SystemUI to use one of those, level `3`, on your phone.

```mermaid
flowchart LR
    A[Matte or adb] -->|setprop debug.systemui.gaussblur_level 3| B[System property in memory]
    A -->|am crash com.android.systemui| C[SystemUI restarts]
    B --> C
    C -->|reads level 3 at startup| D[Solid notification cards]
```

1. **Set the override.** SystemUI checks a debug property, `debug.systemui.gaussblur_level`, before its normal blur level. Android lets the shell user (adb, or Shizuku acting as adb) set any `debug.*` property, so no root is needed.
2. **Restart SystemUI.** SystemUI only reads the level when it starts, so Matte restarts it. The screen flickers for a few seconds and Android brings SystemUI straight back.
3. **Solid cards.** With level `3`, banners and dropdown cards are painted solid and dark, with full-contrast text. Levels `4` (grey) and `5` (light) are under Experimental in the app.

Turning Matte off sets the property back to `-1` (no override) and restarts SystemUI again.

Nothing is installed into the system and no files change. The value lives in memory only, so a phone restart clears it. That is also why Matte needs to re-apply after every reboot.

The level logic lives in SystemUI's `ScrimUtil`, found by decompiling SystemUI on a OnePlus 15 running ColorOS 17.0.0.102.

<details>
<summary><b>Why not something else?</b></summary>

- **Overlays:** fabricated overlays are blocked for the shell on Android 16 (`Non-root shell cannot fabricate overlays`).
- **Custom themes:** the theme engine does not load SystemUI colors for these cards.
- **Root + LSPosed:** the [SANWU5/c17-statusbar](https://github.com/SANWU5/c17-statusbar) module works, but needs root.

</details>

## FAQ

<details>
<summary><b>Does it survive a restart?</b></summary>

No. Sleep, lock and SystemUI restarts are fine, a full phone restart resets it. With Shizuku, Matte re-applies it once Shizuku runs. With adb, run the command again.
</details>

<details>
<summary><b>Is it safe?</b></summary>

It sets one debug property SystemUI already supports and restarts the status bar. No system files touched, fully reversible. Root is never needed; the optional root method only uses `su` to run those same two commands.
</details>

<details>
<summary><b>adb says "more than one device/emulator"?</b></summary>

Your phone is listed twice. These commands pick the first one.

**Mac, Linux**

```sh
S=$(adb devices | awk 'NR==2{print $1}'); adb -s $S shell setprop debug.systemui.gaussblur_level 3 && adb -s $S shell am crash com.android.systemui
```

```sh
S=$(adb devices | awk 'NR==2{print $1}'); adb -s $S shell setprop debug.systemui.gaussblur_level -1 && adb -s $S shell am crash com.android.systemui
```

**Windows (PowerShell)**

```powershell
$S=(adb devices)[1].Split()[0]; adb -s $S shell setprop debug.systemui.gaussblur_level 3; adb -s $S shell am crash com.android.systemui
```

```powershell
$S=(adb devices)[1].Split()[0]; adb -s $S shell setprop debug.systemui.gaussblur_level -1; adb -s $S shell am crash com.android.systemui
```

The first command of each pair turns Matte on, the second goes back to glass. The scripts in `scripts/` pick the first phone by themselves.
</details>

<details>
<summary><b>What is the Experimental slider?</b></summary>

With Shizuku, the app has an Experimental section with a "Notification dropdown" slider: Light, Grey or Dark. It changes how see-through the notification dropdown is. Pop-ups stay solid at every setting. Dark is the default. Each change restarts the status bar, so give it a few seconds between changes.
</details>

<details>
<summary><b>How do I undo it?</b></summary>

Switch it off in Matte, run the off command, or restart the phone.
</details>

<details>
<summary><b>Any side effects?</b></summary>

Other SystemUI blur goes flat too: shade background, Quick Settings, volume panel. The status bar flickers for a few seconds while switching.
</details>

<details>
<summary><b>Which phones?</b></summary>

ColorOS 17 on OnePlus, OPPO and realme. Other versions are untested.
</details>

## Disclaimer

Not affiliated with, endorsed by, or sponsored by OPPO, OnePlus or realme. Use at your own risk.

## Credits

Made by [lazyneil](https://www.youtube.com/channel/UCW9BqnLNdhOjRBsHnhXZjjA). Subscribe on [YouTube](https://www.youtube.com/channel/UCW9BqnLNdhOjRBsHnhXZjjA).

## License

[MIT](LICENSE)
