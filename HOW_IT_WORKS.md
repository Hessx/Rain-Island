# How Rain-island works

A log of what was built, written for a designer. The brief is in `MASTER_PROMPT.md`.

## Step 1 — A home screen you can select

### What was built

Rain-island can be chosen as the phone's home app. The first screen shows the time, your own search bar, and a dock. Swipe up to open every app. Double-tap the wallpaper, or tap the search bar, to search. Long-press an app in the drawer to pin or unpin it. The dock holds five apps.

The island near the camera cutout is phase 2 and is not in this step.

### How it works

Android opens `HomeActivity` when the person presses Home, because the manifest registers that screen as a HOME app. The window is transparent, so the wallpaper already on the phone shows through. A dark fade at the top and bottom keeps the clock and the search bar readable. Nothing from Samsung is bundled.

When the screen resumes, Rain-island asks Android for every launchable app, draws each app's own icon, and sorts the names. Search filters that list as you type. There is no network call and no wait added to make it feel busy. The spinner stays only while the list is still empty.

The dock is five package names saved in private app storage on the phone. Uninstalled apps are dropped from the dock the next time you come home.

Motion lives in one file, `MotionTokens.kt`:

- The drawer takes **240 ms** to travel. The list is already loaded, so this is only the sheet moving.
- Content that has just arrived fades in over **160 ms**.

### Files

- `app/src/main/AndroidManifest.xml` — home-screen registration, and permission to list apps
- `HomeActivity.kt` — the screen Android opens
- `LauncherViewModel.kt` — list, search text, dock, and opening an app
- `InstalledApps.kt` — reads installed apps and their icons
- `DockStore.kt` — remembers pins on the phone
- `LauncherRules.kt` — search, pin, and dock rules, covered by unit tests
- `motion/MotionTokens.kt` — durations and easing
- `ui/HomeScreen.kt`, `ui/AppDrawer.kt`, `ui/SearchBar.kt`, `ui/HomeGestures.kt` — what you see and the gestures

### Why this approach

- One app module, no dependency-injection framework. Phase 2 can become a second app later without untangling a framework first.
- The search bar is ours. It opens the app list. It does not embed Google.
- Icons are loaded from the installed packages. Copying Samsung's icon set into the repo would use assets that are not ours.
- The wallpaper is the one already set on the phone, shown through a transparent window, for the same reason.
- Shared preferences for five dock keys. A database would be more machinery than the data needs.
- The app list reloads when you return home, instead of a background poll. A home screen should not spend battery while you are in another app.
- `minSdk` 34 so the closed test can use recent Galaxy phones. `compileSdk` 37 because the current Compose release requires it. `targetSdk` 36 matches the current Play target.

### Known limitations

- No widgets, folders, or extra home pages yet.
- The dock does not reorder by dragging. Long-press pins and unpins only.
- Double-tap opens search. It does not turn the screen off.
- The list does not update while you sit on the home screen. Leave and come back.
- Release builds are unsigned. Create the Play upload key outside this repo when you are ready. Do not commit it.
- Play Console will ask why the app uses `QUERY_ALL_PACKAGES`. The reason is that a launcher must list every app the person can open.
- This is the plain first version, so daily use can show what to change.

### Try it on your phone

See the steps in `README.md`. After it is the home app, check these:

- Swipe up on the wallpaper: the drawer opens and the keyboard stays down.
- Double-tap the wallpaper, or tap **Search apps**: the drawer opens and you can type.
- Type `cam` or any fragment of a name: the grid narrows immediately.
- Long-press an app: it pins. Long-press again: it leaves the dock. A sixth pin tells you the dock is full.
- Back, or drag the drawer handle down: you return to the clock.
- Pull down the notification shade and confirm you can still reach Settings and switch the home app back.
