# Rico Launcher

A minimal Android home screen built entirely on the phone itself,
in Termux. No Android Studio, no computer, no Gradle.

The whole app is a single Java file:
src/io/github/ricoyp96/ricolauncher/MainActivity.java

## Features

- Clean home screen with a clock and a search box
- App drawer with live search, opened by swiping up
- Typing in the home search box jumps straight into the drawer,
  carrying your text with it
- Long-press Home opens the drawer with the keyboard already up,
  from any app, when Rico Launcher is set as the assist app
- One permission only: RECEIVE_BOOT_COMPLETED

## Build

You need Termux. First time only, install the toolchain:

    bash setup.sh

Then build:

    bash build.sh

The signed APK lands in build/apk/app.apk. Signing uses a debug
keystore at ~/.debug.keystore, created outside this repo, so no
keys are ever committed.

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
