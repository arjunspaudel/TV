# आशा & अर्जुन TV

A personal Android TV home screen, based on
[Himalayan Dawn](https://github.com/theganeshlife/himalayan-dawn) (MIT licence, see `LICENSE`).
Photo, font and data credits: `THIRD_PARTY_NOTICES.md`.

## Build the APK on GitHub

1. In **Settings > Secrets and variables > Actions**, add two repository secrets from your
   `signing-secrets.txt`: `SIGNING_KEYSTORE_BASE64` and `SIGNING_PASSWORD`.
2. Open **Actions > Build APK > Run workflow**.
3. Open the finished run and download the **aasha-arjun-tv** artifact. Unzip it to get the APK.

## Install

Copy `scripts/setup-tv.ps1` and the APK into your `platform-tools` folder.

    powershell -ExecutionPolicy Bypass -File .\setup-tv.ps1 -Apk .\tv-release.apk

After testing, make it the home screen:

    powershell -ExecutionPolicy Bypass -File .\setup-tv.ps1 -MakeHome

To restore the Google home screen:

    powershell -ExecutionPolicy Bypass -File .\setup-tv.ps1 -Undo

## Customising without rebuilding

- **Launcher > Customize Launcher** (the first round button on the home screen) controls names, colours, the
  colour sweep, what is shown or hidden, tile and glass settings, photo timing and poster choices.
- **Photos from your phone or laptop:** Launcher > *Add or remove photos...* shows an address and a key.
  Open the address on a device on the same Wi-Fi, type the key, then add or remove pictures. The page only
  works while that TV screen is open. The same page edits the names and tagline and saves your TMDB key.
- **Photos with adb:** `adb push photo.jpg /sdcard/Android/data/app.ashaarjun.tv/files/backgrounds/`
- **Movie posters:** create a free account at themoviedb.org, copy your API key (Settings > API) and paste it
  on the phone page. It is stored only on the TV.

## Network use

This version asks for the INTERNET permission, for two things only: downloading posters from TMDB, and the
local web page above (home Wi-Fi only, key-protected, running only while its TV screen is open).
There is no analytics, advertising or account.
