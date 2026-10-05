# How Rain-island works

A short log for a designer. Each step says what was built, how it behaves, which files are involved, why that approach was chosen, and what it still cannot do. The brief is [MASTER_PROMPT.md](MASTER_PROMPT.md). How to install a build on the phone is in [README.md](README.md).

## Step 1 — A home screen you can select

### What was built

Rain-island can be chosen as the phone's home app. The first screen shows the time, the date, a search bar, and a dock. Swipe up to see every app you can open. Double-tap the wallpaper, or tap the search bar, to search by name. Long-press an app in the drawer to pin it or take it off the dock. The dock holds five apps.

The island near the camera cutout is phase 2. It is not part of this step.

### How it works

Pressing Home opens `HomeActivity`, because the manifest registers that screen with the HOME category. It also has the LAUNCHER category, so you can open it from the current home screen before you switch the default.

The activity window is transparent and asks Android to show the wallpaper behind it. Rain-island paints only a soft black fade at the top and bottom, so the clock and the search bar stay readable on a light or a dark wallpaper. The clock follows the phone's 12-hour or 24-hour setting and updates when the minute changes.

Each time you come back to the home screen, the app asks Android for every activity that can be launched, draws that app's own icon, and sorts the labels. While that first read is still running, the drawer shows "Reading your apps…". After the list exists, later visits keep the previous icons on screen until the new read finishes, so the grid does not flash empty.

Search compares your text with each label, ignoring capitals and surrounding spaces. A few hundred names is small enough to filter on every keystroke, so there is no delay added on top.

The dock stores up to five activity keys in the app's private preferences on the phone. If an app is uninstalled, its key is removed the next time the home screen resumes. Opening an app uses a normal launch intent. If Android cannot start it, a short message says so.

Gestures on the wallpaper:

- A finger moving up at least 72 dp opens the drawer without focusing the field.
- Two taps inside the system's double-tap window open the drawer and place the cursor in search after the sheet has finished traveling.
- The search bar and the dock sit above that gesture layer, so a tap on an icon opens the app.

Closing the drawer clears the search text, so the next visit starts from the full list.

Motion numbers live in one file:

| Token | Value | What it is tied to |
| --- | --- | --- |
| `DrawerTravelMs` | 240 ms | The drawer sheet moving on or off screen. The list is already in memory, so this is only the travel. |
| `TravelEasing` | cubic (0.2, 0, 0, 1) | The sheet starts quickly and settles without a bounce. |
| `ContentArriveMs` | 160 ms | Reserved for the moment a loaded list becomes visible. The grid currently appears as soon as the read finishes. This duration is not applied yet. |

The 240 ms travel is also how long Rain-island waits before focusing the search field, so the cursor appears when the field is on screen.

### Files

- `app/src/main/AndroidManifest.xml` — HOME registration, and permission to see every launchable app
- `app/src/main/java/app/rainisland/launcher/HomeActivity.kt` — the screen Android opens, and the reload when you return
- `app/src/main/java/app/rainisland/launcher/LauncherViewModel.kt` — the list, the search text, the dock, and opening an app
- `app/src/main/java/app/rainisland/launcher/InstalledApps.kt` — reads installed apps and paints their icons
- `app/src/main/java/app/rainisland/launcher/DockStore.kt` — saves the five dock keys on the phone
- `app/src/main/java/app/rainisland/launcher/LauncherRules.kt` — search, pin, and dock rules
- `app/src/test/java/app/rainisland/launcher/LauncherRulesTest.kt` — checks those rules
- `app/src/main/java/app/rainisland/launcher/motion/MotionTokens.kt` — durations and easing
- `app/src/main/java/app/rainisland/launcher/ui/HomeScreen.kt` — clock, dock, drawer travel
- `app/src/main/java/app/rainisland/launcher/ui/AppDrawer.kt` — search field and app grid
- `app/src/main/java/app/rainisland/launcher/ui/SearchBar.kt` — the search bar on the home screen and the field in the drawer
- `app/src/main/java/app/rainisland/launcher/ui/HomeGestures.kt` — swipe up, double tap, swipe down on the drawer handle
- `app/src/main/java/app/rainisland/launcher/ui/AppCell.kt` — one app icon, with a long-press in the drawer
- `app/src/main/res/drawable/ic_launcher_foreground.xml` — Rain-island's own icon

### Why this approach

- One module, and no dependency-injection framework. The code stays readable while you are learning Kotlin, and phase 2 can be a second app later.
- The search bar is a Rain-island control that filters installed apps. A Google search widget would put the fixed bar back.
- Icons are drawn from the packages on the phone, at 192 px. Shipping a copied icon pack would put someone else's artwork in the repo. If an icon cannot be drawn, the cell shows the first letter on a plain tile.
- The wallpaper is the one already set on the phone, shown through a transparent window. A bundled wallpaper file would have the same problem.
- Five dock keys live in shared preferences. A database is more machinery than a short list needs.
- The list reloads when the home screen resumes. A background poll would keep working while you are in another app, which this screen does not need.
- `minSdk` is 34 so a closed test can use recent Galaxy phones. `compileSdk` is 37 because current Jetpack Compose requires it. `targetSdk` is 36, the current Play target.

### Known limitations

- There are no widgets, folders, or extra home pages.
- The dock does not reorder by dragging. Long-press pins and unpins only.
- Double-tap opens search. Screen-off is a separate system action and is not wired up.
- The app list does not refresh while you remain on the home screen. Leave and come back after installing or removing an app.
- `ContentArriveMs` is written down and unused. The grid does not fade in.
- Release builds are unsigned. When you create the Play upload key, keep the keystore outside this repo.
- Play Console will ask about `QUERY_ALL_PACKAGES`. A launcher needs it so the drawer can list every app the person can open.
- This version is plain on purpose, so daily use can show what to change next.

### Try it on your phone

Install a build using the steps in the README. After Rain-island is the home app, check:

- Swipe up on the wallpaper. The drawer covers the screen in about a quarter of a second, and the keyboard stays down.
- Double-tap the wallpaper, or tap **Search apps**. After the sheet arrives, you can type.
- Type `cam`, or any fragment of a name. The grid narrows immediately. A name that matches nothing shows "No apps match that search."
- Long-press an app. It appears on the dock, and a message says it was pinned. Long-press it again to remove it. Pinning a sixth app says the dock is full.
- Press Back, or drag the handle at the top of the drawer down. You return to the clock, and the search text is cleared.
- Pull down the notification shade and confirm Settings still opens, including the control that sets the home app back to One UI Home.
