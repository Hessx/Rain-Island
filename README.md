# Rain-island

Rain-island is an open source Android home screen for a Galaxy S26 Ultra. It replaces the fixed Google search bar with its own search, and it opens the apps installed on the phone. A later phase will add an island near the camera cutout. That part is not built yet.

The phone does not need root, and the bootloader stays locked.

## Run it on the phone

1. Install Android Studio (current stable, with Android Gradle Plugin 9.4).
2. Open this folder and let Gradle sync. Studio writes `local.properties` with your SDK path. That file stays on your machine.
3. On the Galaxy S26 Ultra, turn on Developer options and USB debugging.
4. Plug the phone in, pick the `app` run configuration, and press Run.
5. Rain-island opens like a normal app. Swipe up for every app. Double-tap the wallpaper, or tap **Search apps**, to type a name. Long-press an app to pin it to the dock.
6. To use it as the home screen: Settings → Apps → Default apps → Home app → **Rain-island**.
7. To go back to One UI Home, open the notification shade, go to Settings, and choose One UI Home again.

## Secrets stay out of git

Never commit a signing keystore, a password, or an API key. `local.properties` and `*.jks` are already in `.gitignore`.

The upload key for Play has to stay in your control. If that file is lost, Play will not accept updates for this listing. See `local.properties.example` for the names of the fields, and keep the real keystore outside this repository.

## Samsung's assets stay out too

Do not add Samsung icons, wallpapers, or fonts. The home screen uses the wallpaper already set on the phone. App icons come from the apps themselves. Rain-island's own icon is drawn in this repo.

## License

[MIT License](LICENSE) © 2026 Vitor Hesse

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). The project brief is [MASTER_PROMPT.md](MASTER_PROMPT.md). What each step does, and why, is in [HOW_IT_WORKS.md](HOW_IT_WORKS.md).
