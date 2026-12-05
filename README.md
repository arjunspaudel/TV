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
