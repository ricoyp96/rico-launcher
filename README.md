# Rico Launcher

Rico Launcher is a minimal Android home screen. No ads, no feeds, no analytics, no accounts, and no cloud
sync.

It is written in pure Java and built entirely from the command
line, without Gradle or Android Studio, using only the Android SDK
and other command-line tools. The whole project is developed and built directly
on an Android phone using Termux.

## Screenshots
<p align="center">
  <img src="https://github.com/user-attachments/assets/27a0467c-a9cb-43af-977b-ac80321c63a0" width="30%" alt="Widget screen">
  <img src="https://github.com/user-attachments/assets/1f24495c-c528-4d70-8f4e-cca1d957ccde"
 width="30%" alt="Home screen">
  <img src="https://github.com/user-attachments/assets/aad40d18-6328-4463-b3cf-8e3c124b19fb"
 width="30%" alt="App Drawer">
</p>

## Features

- Clean home screen with a search box
- Widgets screen, opened by swiping right
- App drawer with live search, opened by swiping left
- Resizable widgets by long-press a widget and pick its size from the menu
- Typing in the home search box jumps straight into the drawer,
  carrying your text with it
- Long-press Home opens the drawer with the keyboard already up,
  from any app, when Rico Launcher is set as the assist app
- When a searched app is not found on the device, search for it in the app store or on the web instead
- Long-press an app icon in the drawer for its shortcuts, App info, and Uninstall
- Long-press empty space on the home screen for Wallpaper, Icon shape, and Launcher info
- Double tap homescreen to sleep on Android 9+ (enable it in Accessibility)
- Icon shape option (system default or circle) in the long-press menu
- Rounded dialogs that follow light and dark mode
- Dynamic color (Android 12+), with a fixed palette on older versions
- Localized in English, Indonesian, Hindi and Japanese

## Design

Rico Launcher is intentionally simple. There are no home screen
icons to arrange, no drag and drop, and no customizable gestures.
Apps live in the drawer and are reached by search or by swiping left.

## Get the app

<p>
  <a href="https://komistore.app/app/?repo=ricoyp96/rico-launcher">
    <img src="https://raw.githubusercontent.com/OpenHub-Store/GitHub-Store/main/media-resources/ghs_download_badge.png" height="48" alt="Komi Store" />
  </a>
</p>

## Build

Prerequisites: an Android device with [Termux](https://termux.dev) installed.

    # Install Java, Git, and the build tools
    pkg install openjdk-21 git curl unzip zip aapt2 apksigner dx

    # Clone the repo
    git clone https://github.com/ricoyp96/rico-launcher
    cd rico-launcher

    # Download android.jar and generate a debug keystore
    bash setup.sh

    # Grant storage access (needed once for copying the APK out)
    termux-setup-storage

    # Build the APK
    bash build.sh

    # Copy it to Downloads so you can install it
    cp build/apk/app.apk ~/storage/downloads/rico-launcher.apk

Then open `rico-launcher.apk` from your Downloads folder and install it.

Signing uses a debug keystore at `~/.debug.keystore`, created outside this repo, so no keys are ever committed.

| Package | Purpose |
| --- | --- |
| `openjdk-21` | Java compiler (`javac`) and `keytool` |
| `git` | Clone the repo |
| `curl`, `unzip` | Download and extract `android.jar` in `setup.sh` |
| `aapt2` | Android resource compiler and linker |
| `dx` | Java bytecode to DEX converter |
| `zip` | APK packaging |
| `apksigner` | APK signing tool |

## Set as default

After installing, set Rico Launcher as your default home app.
Optionally also set it as the default assist app
(Settings > Apps > Default apps > Assist app) to get the
long-press Home shortcut. It will also appear under voice input;
that registration is required for Android to accept it as an
assist app, and it does not record anything.
Package: io.github.ricoyp96.ricolauncher

## Credits

Started from [termux-android-hello](https://github.com/azmaveth/termux-android-hello)
by [azmaveth](https://github.com/azmaveth), a minimal template for building
Android apps in Termux. The build setup comes from there; the launcher
itself is written from scratch on top of it.
