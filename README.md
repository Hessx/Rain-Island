# Rain-island

Source repository: [github.com/Hessx/Rain-Island](https://github.com/Hessx/Rain-Island)

```bash
git clone https://github.com/Hessx/Rain-Island.git
```

Rain-island is an open source Android home screen for a Galaxy S26 Ultra. It is a daily-use stand-in for One UI Home: your own search bar, the apps installed on the phone, and a dock you pin yourself. The phone stays unrooted and the bootloader stays locked.

This build is version 0.1.0, the first launcher slice. Phase 2, an island near the camera cutout, is a second app in `island/`. Its first step is a setup screen for the permissions the island needs. The island itself comes next.

## What you can do

- Swipe up on the wallpaper to open the app drawer. The keyboard stays closed so you can browse.
- Double-tap the wallpaper, or tap **Search apps**, to open the drawer with the cursor in the field.
- Type any part of an app name. Capitals do not matter, and the grid updates as you type.
- Long-press an app to pin it on the dock. Long-press it again to remove it. The dock holds five apps.
- Drag the handle at the top of the drawer downward, or press Back, to return to the clock.

The window is transparent, so the wallpaper already set on the phone shows through. A dark fade at the top and bottom keeps the clock and the search bar readable.

## Run it on your phone

You need Android Studio (a stable release that supports Android Gradle Plugin 9.4) and a phone on Android 14 or newer. The daily device for this project is a Galaxy S26 Ultra.

1. On the phone, open **Settings → About phone → Software information** and tap **Build number** seven times. Then open **Settings → Developer options** and turn on **USB debugging**.
2. In Android Studio, choose **File → Open** and select this folder. Wait until Gradle sync finishes. Studio writes `local.properties` with your SDK path. That file stays on your machine.
3. Plug in the phone and accept the USB debugging prompt. Select the `app` configuration and press **Run**.
4. Rain-island installs and opens like any other app. Leave it from Recents, or open another app from the drawer.
5. Make it the home screen: **Settings → Apps → Default apps → Home app → Rain-island**. The first time you press Home, the phone may ask you to choose.
6. To go back to One UI Home, pull down the notification shade, open **Settings**, and choose **One UI Home** as the home app again.

### Install without a computer

Every change merged into `main` publishes debug APKs on the [Releases page](https://github.com/Hessx/Rain-Island/releases/tag/latest). Open one of these links on the phone and install it:

- Island: https://github.com/Hessx/Rain-Island/releases/download/latest/rain-island-island.apk
- Launcher: https://github.com/Hessx/Rain-Island/releases/download/latest/rain-island-launcher.apk

The first time, Android asks you to allow installs from your browser.

You can also build the debug APK from this folder:

```bash
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The search and dock rules have unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

## Layout of the repo

| Path | What it is |
| --- | --- |
| `app/` | The launcher |
| `island/` | Rain Island, the phase 2 island app |
| `MASTER_PROMPT.md` | The project brief |
| `HOW_IT_WORKS.md` | What each step does, which files it touches, and why |
| `local.properties.example` | Names for a future Play signing setup. Real passwords stay out of git |

## Secrets

Never commit a signing keystore, a password, or an API key. Losing the Play upload keystore means Play will not accept updates for this listing. Keep that file outside the repository.

`.gitignore` already includes:

- `*.jks`
- `*.keystore`
- `keystore.properties`
- `google-services.json`
- `.env`

`local.properties` is ignored as well.

## Artwork

Samsung's icons, wallpapers, and fonts stay out of this repo. Those are theirs. Rain-island's own icon is the rain-and-island mark in `app/src/main/res/drawable/ic_launcher_foreground.xml`. App icons in the grid come from the installed apps. The wallpaper is the one already on the phone.

## License

[MIT License](LICENSE) © 2026 Vitor Hesse

Contributing notes are in [CONTRIBUTING.md](CONTRIBUTING.md).
