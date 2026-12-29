# Halo HUD for Quest

## Build
Push these files (including .github) to a GitHub repo. Open Actions, pick "Build APK", download "halo-hud" and unzip it.

## Install (developer mode on, headset connected to a PC)
    adb install app-debug.apk
    adb shell pm grant com.halo.hud android.permission.READ_LOGS
    adb shell appops set com.halo.hud GET_USAGE_STATS allow

The first line installs, the second enables FPS, the third enables the game name.
If Android asks to allow log access when the app opens, allow it.

## Use
Start a game, press the Meta button, open Halo HUD from your library (Unknown Sources) and move the window to the side.

Debug builds are signed with a new key each time, so uninstall the old version before installing a new one, then repeat the two setup commands.
