# Rico Launcher

A minimal Android home screen built entirely on the phone itself,
in Termux. No Android Studio, no computer, no Gradle.

## Screenshots
<p align="center">
  <img src="https://github.com/user-attachments/assets/eb28dfbe-46ac-4dd6-9c30-b4c99bf18c67" width="30%" alt="Home screen">
  <img src="https://github.com/user-attachments/assets/dccd0377-954c-4de3-af3d-a1e56de8c15b" width="30%" alt="App drawer">
  <img src="https://github.com/user-attachments/assets/4e6c631b-3480-4c9a-9cec-0f25898c955c" width="30%" alt="Search">
</p>

## Features

- Clean home screen with a search box
- App drawer with live search, opened by swiping left
- Typing in the home search box jumps straight into the drawer,
  carrying your text with it
- Long-press Home opens the drawer with the keyboard already up,
  from any app, when Rico Launcher is set as the assist app
- When a searched app is not found on the device, search for it in the app store or on the web instead
- Dynamic color (Android 12+)

## Limitations

Early development, so plenty is still missing:

- No widgets yet, including a clock widget
- No icon packs or theming
- No notification badges
- Long-pressing an app icon in the drawer shows no menu yet, so no App info, Uninstall, and the like from there
- set wallpaper or uninstall app manually to system setting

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
