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

## Phase 2, step 1 — The island app and its permissions

### What was built

A second app, **Rain Island**, lives in the `island/` folder next to the launcher. It installs on its own and runs alongside whichever home screen you use. This step has no island on screen yet. It has a setup screen that walks you through the four permissions the island needs, and two services that will feed and draw the island in the next steps.

The setup screen shows four cards:

1. **Allow restricted settings.** Android blocks the next two permissions for apps that don't come from the Play Store. The button opens App info, where the ⋮ menu has *Allow restricted settings*.
2. **Notification access.** Lets the app read notifications. Nothing leaves the phone.
3. **Island overlay.** Turns on the accessibility service, which is used only for its window type. It reads no screen content.
4. **Keep it running.** Asks One UI to stop putting the app to sleep.

Each card turns to "Done" when you come back from Settings with the permission granted. Below them, a line shows the last notification the app saw, so you can check that the listener works.

### How it works

- `RainNotificationListener` is Android's `NotificationListenerService`. When a notification arrives it reads the app name and title and stores them in `IslandState`. Group summaries are skipped because they repeat their children.
- `IslandOverlayService` is an `AccessibilityService`. Step 2 will use it to add the island window. For now it only reports that it is connected.
- `IslandState` is one shared object with a `StateFlow`. Both services write to it, and the screens read from it.
- `Permissions` checks each permission and builds the Intent that opens the right Settings page.
- The setup screen checks the permissions again every time the app returns to the front, using `LifecycleResumeEffect`.

### Files

- `island/build.gradle.kts`: the second app, with the same SDK levels as the launcher
- `island/src/main/AndroidManifest.xml`: the two services and their permissions
- `island/src/main/res/xml/island_accessibility.xml`: says the service reads no window content
- `island/src/main/java/app/rainisland/island/IslandState.kt`: shared state
- `island/src/main/java/app/rainisland/island/Permissions.kt`: checks and Settings shortcuts
- `island/src/main/java/app/rainisland/island/service/RainNotificationListener.kt`: reads notifications
- `island/src/main/java/app/rainisland/island/service/IslandOverlayService.kt`: will own the island window
- `island/src/main/java/app/rainisland/island/ui/OnboardingScreen.kt`: the setup screen
- `island/src/main/java/app/rainisland/island/ui/Theme.kt`: colors from the Vitor Hesse brand book v2.2
- `island/src/main/java/app/rainisland/island/motion/MotionTokens.kt`: island durations and easings
- `.github/workflows/build.yml`: builds both debug APKs on every push

### Why this approach

- **A separate app, as the brief asks.** The island keeps working if you switch back to One UI Home, and a crash in one app can't take down the other. Keeping it in the same repo means both apps share the Gradle setup.
- **An accessibility overlay instead of "draw over other apps".** Android always draws the status bar above normal overlay windows, so only the accessibility window type can sit around the camera. The cost is Play review: Play limits this API to accessibility tools. That is fine for sideloading and a closed test, and needs a decision before a public release.
- **The brand book's motion.** Shape changes use `ease.settle` at 300 ms (`dur.quick`): weight, barely any overshoot. Values live in `MotionTokens.kt`, next to the launcher's own tokens file.
- **No background polling.** Android calls the listener when something changes, so the app does no work while nothing happens.

### Known limitations

- There is no island on screen yet. That is step 2.
- "Allow restricted settings" can't be checked directly. The card counts as done once either of the next two permissions is on, since neither can be turned on without it.
- The app uses the system serif and sans-serif fonts for now. Geist and Fraunces come in a later step.
- Debug builds only. Release signing waits for the Play upload key.

### Try it on your phone

1. On the phone, open https://github.com/Hessx/Rain-Island/releases/download/latest/rain-island-island.apk and install it, or run the `island` configuration from Android Studio.
2. Open **Rain Island** and follow the cards from top to bottom. Each card turns to "Done" when you come back.
3. Send yourself a message. The last line of the screen should show that app's name and the title within a second.
4. Restart the phone and open the app again. Notification access and the overlay should still say "Done".

## Phase 2, step 2 — The pill around the camera

### What was built

Once the island overlay is on, a black pill sits around the front camera, above every app. It has three shapes:

- **Rest:** 124 × 40 dp, wrapped around the camera. Empty for now.
- **Compact:** 260 × 52 dp. The app's colored dot and a name on the left, a short detail on the right. A message stays compact for 4 seconds, then shrinks back to rest. Music, timers and calls stay compact until you clear them, with a small pink dot that means "live".
- **Expanded:** up to 380 × 220 dp. Title, text, a progress bar for music, a live countdown for timers, and two 48 dp buttons. The main action is Rainlight.

Tap the pill to expand it, tap again to close it, and long-press to clear it. Taps within 12 dp around the pill still count, so you don't have to hit it exactly.

The pill only shows sample content in this step. The setup screen has a **Try the island** card with Message, Music, Timer, Call and Clear buttons. Real notifications arrive in step 3.

### How it works

- `IslandOverlayService` adds one window of type `TYPE_ACCESSIBILITY_OVERLAY` when the service connects, and removes it when the service stops. It gives Compose the lifecycle that a service doesn't have on its own.
- The window is only as big as the pill plus its touch margin (`WRAP_CONTENT`, `FLAG_NOT_FOCUSABLE`, `FLAG_NOT_TOUCH_MODAL`), so touches anywhere else go to the app underneath.
- **Lining up with the camera:** the service reads the camera's rectangle from the display cutout and centers the resting pill on it. The top edge stays fixed, so the pill grows sideways and downward. On rotation it lines up again. With no cutout at the top, as in landscape, it sits 8 dp below the top edge.
- `IslandState.island` holds the current shape and event. `show()`, `toggleExpanded()`, `settle()` and `dismiss()` are the only ways to change it.
- `RainIsland` animates width, height and corner radius separately, each with `ease.settle` over 300 ms. The content fades in 120 ms later, so text never appears inside a pill that's still too small for it.

### Files

- `island/src/main/java/app/rainisland/island/service/IslandOverlayService.kt`: the window, its position, and the Compose lifecycle
- `island/src/main/java/app/rainisland/island/ui/RainIsland.kt`: the pill, its three shapes, and its sizes (`IslandSize`)
- `island/src/main/java/app/rainisland/island/IslandState.kt`: shapes, events, and the four state changes
- `island/src/main/java/app/rainisland/island/DemoEvents.kt`: the sample message, song, timer and call
- `island/src/main/java/app/rainisland/island/motion/MotionTokens.kt`: adds the content fade and the 4 second hold
- `island/src/main/java/app/rainisland/island/ui/OnboardingScreen.kt`: the Try the island card

### Why this approach

- **One window that resizes with the pill.** A full-width window would block touches on the status bar. A window sized to the pill leaves the rest of the screen alone.
- **Grow from a fixed top edge.** The camera stays inside the pill in every shape, and your thumb always finds the pill in the same place.
- **Separate width, height and radius animations.** Animating them on one curve looks like stretching. With separate animations, the corners stay round while the pill grows.
- **A 4 second hold for messages.** That's long enough to read a name and "1 new" without the pill covering the top of the screen for long. The message stays one tap away afterwards.

### Known limitations

- Content is sample data, and the buttons don't do anything yet. That's step 3.
- The pill doesn't hide during fullscreen video or games yet. That's step 4.
- Resizing a window on every animation frame can stutter on a busy phone. If it does, step 4 can switch to a fixed window with a touch region.
- Size settings and the size slider come in step 4.

### Try it on your phone

1. Install the new island APK and open **Rain Island**. If the island overlay was already on, turn it off and on again in **Acessibilidade → Aplicativos instalados → Rain Island** so the new version starts.
2. A black pill should sit around the camera. Check that it's centered on the hole.
3. In **Try the island**, tap **Message**. The pill grows sideways and down, shows "Ana · 1 new", and shrinks back after about 4 seconds.
4. Tap **Music**, then tap the pill. It opens to a card with a progress bar and two buttons. Tap it again and it goes back to compact. Long-press to clear it.
5. Tap **Timer** and watch the countdown in the compact pill.
6. Open any app and tap near the top of the screen, away from the pill. The app should get the tap.

## Phase 2, step 2b — The entrance, and checking the overlay runs

### What was built

- **The entrance.** When the island overlay turns on, the pill appears in the middle of the screen, compact-sized and labeled "Rain Island" with a thin ring. It travels up onto the camera, then shrinks to its resting size. You see where the island lives, even though the resting pill is black on a black status bar.
- **A running check.** Card 3 on the setup screen is now only "Done" when the overlay is switched on in Settings **and** actually running. If it's switched on but has stopped, the card says so and tells you to turn it off and on again.

### How it works

`IslandOverlayService` adds the window at the middle of the screen, then moves its `y` position to the camera frame by frame with a `ValueAnimator`. While it travels, `IslandState.island.arriving` is true, so `RainIsland` draws the compact size, the label and a 1 dp Mist ring. When the travel ends, `arriving` turns false and the pill shrinks to rest with `ease.settle`. If the phone has animations turned off, the pill appears on the camera directly.

### Why this approach

- **ease.expo over 900 ms** is the brand book's timing for big reveals (`dur.slow` to `dur.scene`). This is the island's one showpiece moment, and it plays only when the overlay starts, for example after turning it on or restarting the phone.
- **The ring only shows during the entrance.** At rest, the pill should blend with the camera, as the design intends.

### Files

- `island/src/main/java/app/rainisland/island/service/IslandOverlayService.kt`
- `island/src/main/java/app/rainisland/island/ui/RainIsland.kt`
- `island/src/main/java/app/rainisland/island/IslandState.kt`
- `island/src/main/java/app/rainisland/island/motion/MotionTokens.kt`: adds `EntranceMs` and `Expo`
- `island/src/main/java/app/rainisland/island/ui/OnboardingScreen.kt`

### Try it on your phone

1. Install the new APK, then turn the Rain Island overlay off and on in **Acessibilidade → Aplicativos instalados**.
2. Go to the home screen. The pill should appear mid-screen and travel up onto the camera in under a second.
3. Open Rain Island. Card 3 should say "Done". If it says the overlay isn't running, that is the bug to report.

## Phase 2, step 2c — Lining the pill up with the camera

### What changed

On the S26 Ultra the first build sat the pill about 10 dp below the camera. Two fixes:

- **A better camera center.** The service used the middle of the cutout rectangle that Android reports. One UI reports a rectangle taller than the hole itself. Since the camera is round, its width is its diameter, so the center is now the rectangle's top edge plus half its width.
- **A nudge in the app.** Once the overlay is running, a **Line up with the camera** card has Higher, Lower and Reset buttons. Each tap moves the pill 2 dp, up to 24 dp either way. The pill moves while you tap, and the setting is saved on the phone.

### Files

- `island/src/main/java/app/rainisland/island/service/IslandOverlayService.kt`: new camera center, follows the nudge
- `island/src/main/java/app/rainisland/island/IslandState.kt`: `offsetDp`, saved in the app's private preferences
- `island/src/main/java/app/rainisland/island/ui/OnboardingScreen.kt`: the nudge card

### Try it on your phone

Install the new APK and turn the overlay off and on. Send a sample Timer so the pill is easy to see. If the camera isn't in its middle, use Higher or Lower until it is, and tell Claude the final number, so the default can be corrected for everyone.

## Phase 2, step 3 — Real notifications, music, and buttons that work

### What was built

- **Messages.** When an app posts a notification, the pill opens with the app's icon, the sender and the app name, then settles after 4 seconds. Tap it to read the whole message. Tap the title area to open the app. **Reply** opens a text field in the island, and **Send** sends the reply the way the notification shade does. The second button is the app's own first action, such as *Marcar como lida*.
- **Calls.** Calling apps' notifications become a live call with the app's own Answer and Decline buttons.
- **Timers.** Countdown notifications, like the Clock app's timer, show a live countdown. A timer leaves 3 seconds after it reaches zero, or as soon as its app removes it.
- **Music.** Whatever is playing (Spotify, YouTube Music, podcasts) shows as "Playing", with the title, artist, progress, **Pause** and **Next**. It leaves when playback pauses or stops.
- **Getting rid of things.** Swipe up on the pill, or long-press it, to hide what it shows. The notification itself stays in the shade. The samples in Try the island now have working buttons too.

### Which one shows when several are going

A new message shows first, for 4 seconds. After that, the most important live event takes the pill back: a call, then a timer, then music. Each kind keeps only its latest event. A song's progress or a call connecting updates the pill without making it jump.

### How it works

- `RainNotificationListener` passes each notification to `NotificationMapper`, which decides what it is: a call (`CATEGORY_CALL`), a timer (a countdown chronometer), skipped, or a message. It skips:
  - this app's own notifications and group summaries, which repeat their children
  - media notifications, which are read from media sessions instead
  - silent or minimized notifications
  - other ongoing ones, such as downloads, navigation and VPNs
- Actions are plain functions on `IslandEvent`. The island calls `onOpen`, `onPrimary`, `onSecondary` or `onReply` without knowing where they come from. For notifications they send the app's PendingIntents through `Senders`, which fills in the reply text the same way the notification shade does.
- `MediaWatcher` listens to the phone's media sessions. Android only allows that while the app has notification access, which is why it lives in the listener.
- `IslandState` keeps one message and one live event per kind, and picks what to show.
- While the reply field is open, the island's window becomes focusable so the keyboard can open. When the field closes, the window gives focus back.

### Files

- `island/src/main/java/app/rainisland/island/service/NotificationMapper.kt`: what each notification becomes
- `island/src/main/java/app/rainisland/island/service/MediaWatcher.kt`: what is playing
- `island/src/main/java/app/rainisland/island/service/Senders.kt`: open, action buttons, reply
- `island/src/main/java/app/rainisland/island/service/RainNotificationListener.kt`: hands both to the island
- `island/src/main/java/app/rainisland/island/IslandState.kt`: priorities, update and remove rules
- `island/src/main/java/app/rainisland/island/ui/RainIsland.kt`: working buttons, reply field, app icons, swipe up, timer end
- `island/src/main/java/app/rainisland/island/service/IslandOverlayService.kt`: lets the window take the keyboard while replying
- `island/src/main/java/app/rainisland/island/DemoEvents.kt`: samples with working buttons

### Why this approach

- **Media sessions instead of the media notification.** A session gives the real play state, title and controls. The notification is only a picture of them.
- **The app's own buttons.** Rain Island doesn't guess what Answer or Mark as read should do. It presses the same button the app put in the notification.
- **Messages yield to live events.** A song shouldn't hide a message, but a message shouldn't cover your timer for longer than it takes to read.

### Known limitations

- One UI also shows its own pop-up for each message, just under the island. To show messages only in the island, set **Configurações → Notificações → Estilo de notificação pop-up** to **Breve**, or turn pop-ups off for chatty apps.
- The music progress bar updates when the song changes or pauses, not every second.
- Music shows only while playing, so a paused song leaves the island.
- Opening an app from the island depends on Android allowing it from an overlay. If a tap does nothing, tell Claude which app it was.

### Try it on your phone

1. Install the new APK and turn the overlay off and on. Make sure card 2, Notification access, says Done.
2. Ask someone to send you a WhatsApp message. The pill opens with the WhatsApp icon and the sender's name.
3. Tap the pill, then **Reply**. Type something and tap **Send**. It should arrive in the chat.
4. Play a song in Spotify. The pill shows "Playing". Expand it and try **Pause** and **Next**.
5. Start a 1-minute timer in the Clock app and watch it count down in the pill.
6. Swipe up on the pill to dismiss whatever it shows.

## Phase 2, step 3b — Liquid glass

### What was built

The pill is now made of the brand book's liquid glass (chapter 07), using its mobile values:

- **Blur:** 6 dp of what's behind the pill. That's clear glass, not frosted plastic.
- **Tint:** Midnight at 40% when the pill is resting, rising to 68% when it shows text. The brand book says to raise the tint, never the blur, when contrast fails.
- **Edge:** one 1 dp white line along the top edge that fades out down the sides. No thick borders, no rainbow fringes.
- **Fallback:** when Android turns blur off (battery saver, or the accessibility setting that reduces transparency), the pill goes back to solid Midnight, as the brand book asks.

### How it works

Android only offers blur behind a window through `Window.setBackgroundBlurRadius`. A view added straight to the WindowManager has no `Window`, so the island now lives in a `Dialog` window. It never acts like a dialog: it can't be cancelled, doesn't dim the screen, and doesn't take focus. The blur follows the window background's shape. For the pill that's a corner radius large enough to stay a perfect pill at every size. For the expanded card it's 40 dp.

`IslandOverlayService` listens for `isCrossWindowBlurEnabled` changes and tells `IslandState.glass`, so `RainIsland` can switch between glass and solid.

### What changed with it

- The window is now exactly the size of the pill, because the blur fills the whole window. The invisible 12 dp touch margin is gone. To keep the pill easy to hit, the resting pill grew from 124 × 40 dp to 132 × 44 dp.

### Files

- `island/src/main/java/app/rainisland/island/service/IslandOverlayService.kt`: the Dialog window, blur radius, blur on/off
- `island/src/main/java/app/rainisland/island/ui/RainIsland.kt`: `Glass` values, tint, top-edge highlight
- `island/src/main/java/app/rainisland/island/IslandState.kt`: `glass`

### Known limitations

- Android's blur has no saturation control, so the brand book's `glass.saturate` isn't applied.
- There is no true edge refraction (`glass.refraction`). An overlay window can't read the pixels behind it, so the brand book's fallback (blur, tint, edge) is what ships. That matches what the brand book shows on every iPhone.
- During a shape change, the blurred area snaps between the pill and card shapes, while the drawn pill animates smoothly. If the corners look off mid-animation, say so.

### Try it on your phone

1. Install the new APK and turn the overlay off and on.
2. Open an app with a bright, busy top, like Maps or a photo, and send a sample Music event. The pill should show a soft blur of the app behind it, with a thin light line along its top edge.
3. Turn on battery saver. The pill should turn solid. Turn it off again and the glass returns.

## Phase 2, step 3c — Design review against Apple's island guidelines

### What changed

We checked the island against Apple's guidelines for Live Activities and the Dynamic Island (via the apple-design skill) and the prestige-ui skill. Two fixes came out of it:

- **The compact pill keeps the camera hole clear.** Apple splits the compact island into a leading half and a trailing half, with nothing drawn over the camera. Ours used to push the label toward the middle, so long names ran under the hole. Now the app icon and label sit on the left, the time or count sits on the right, and a 28dp gap stays empty in the middle.
- **The expanded card is only as tall as it needs to be.** Apple's guideline: shrink the card when there's less to show. Messages keep 220dp (title, text, buttons, reply field). Music, timers and calls now open to 172dp.

### Files

- `island/src/main/java/app/rainisland/island/ui/RainIsland.kt`: `IslandSize.CameraGap`, `IslandSize.ExpandedHeightShort`, and the new `CompactContent` layout.

### Why

The whole trick of a Dynamic Island is that the camera disappears into the pill. Text under the hole breaks that illusion and is hard to read.

### Where we kept our own way

- **Tap expands, instead of opening the app.** On iPhone, tap opens the app and long-press expands. A tap is easier to hit on a pill this size, and the title row in the expanded card opens the app, so you're always one tap away.
- **Long-press and swipe up dismiss.** iPhone doesn't let you dismiss a Live Activity from the island; we do, because Android apps can leave notifications behind.

### Try it

Send a sample message with a long sender name. The name should cut off with "…" before the middle of the pill, and the camera should sit in the empty gap.

## Phase 2, step 4a — Spring morph, profile pictures and chats

### What changed

You tried three variations in a prototype and picked **Spring morph**: one solid black shape that stretches. In the app:

- **Springs instead of fixed curves.** The island's width and height now move on a spring (`MotionTokens.ShapeDamping` and `ShapeStiffness`). It settles with one small, soft overshoot, the way a physical object would.
- **It follows your finger.** Drag down on the pill and it grows toward the open card as you pull. Past that it stretches like rubber. Let go after 48dp and it opens. Push up and it squeezes; let go after 24dp and it hides what it shows. A small haptic tick plays when it opens.
- **Solid black, no glass.** Pure black hides the camera hole, so the pill reads as one object around it. The liquid glass from step 3b is removed, along with its blur code.
- **Profile pictures.** In chats, the island shows the sender's photo, with the app's icon as a small badge. Everything else shows the notification's large picture when it has one, such as a YouTube channel's picture.
- **No buttons on regular notifications.** YouTube, email and similar notifications open with no buttons: tap the picture or title to open them, just like in the notification shade.
- **Chat view.** When a notification is a conversation (WhatsApp, Telegram, Messages...), opening the island shows the messages so far, with your messages on the right in Rainlight. Tap "Message" to reply. After you send, the field clears and the island stays open. New messages in that chat slide in at the bottom instead of closing it. Swipe up to close.

### How it works

- `NotificationMapper` reads the conversation with `NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification`. Each message becomes a `ChatLine`. A message without a sender, or from the phone's own user, is yours.
- Apps often send only their newest few messages. So `IslandState` remembers each conversation by its notification key, merges new messages in, and keeps the last 30. It forgets a conversation when its notification is cleared, unless that chat is open in the island right now.
- Your replies show up right away (`IslandState.appendMine`). When the app posts its updated notification, the two copies merge.

### Files

- `ui/RainIsland.kt`: springs, drag handling, `ChatContent`, `Bubble`, `MessageField`, and `AppDot` with the photo badge.
- `IslandState.kt`: `ChatLine`, `avatar`, `chat`, the conversation memory, `expand()` and `appendMine()`.
- `service/NotificationMapper.kt`: reads conversations and pictures, and leaves out the buttons for non-chat notifications.
- `motion/MotionTokens.kt`: spring values.
- `service/IslandOverlayService.kt`: blur code removed.

### Limitations

- Pictures come only from what the app puts in its notification. If WhatsApp leaves out a contact's photo, you see the WhatsApp icon instead.
- The history starts the first time the island sees a conversation. Older messages aren't in the notification, so the island can't show them.
- Sending a photo or sticker isn't possible. Received photos show as their text, like "📷 Photo".

### Try it

1. Tap **Message** in Try the island. The sample is a chat. Drag the pill down slowly and feel it follow, then let go.
2. Tap **Message** in the island, send something, and watch it land on the right while the island stays open.
3. Ask someone to send you a WhatsApp message, and reply from the island.
4. Wait for a YouTube notification. It should show the channel picture and no buttons.

## Phase 2, step 5 — More activities, and a new look

### What was built

- **Several activities at once.** Each ride, song, timer or match has its own slot. The most important shows, and a small icon on the right hints at the next one. Swipe sideways to switch.
- **Hidden means hidden.** A song you swipe away stays away until music stops. Before, the next update brought it back.
- **New cards.** Music has artwork, moving progress, and previous, pause and next. Rides, matches and devices have their own cards. Each kind has one accent color; the shell stays black.
- **Uber, 99 and iFood.** `TripParser` reads the status, the arrival time and the progress, but only when the notification contains them.
- **Quiet moments.** On the lock screen, messages don't show who wrote or what. In landscape, only calls show.
- **Batteries, scores and timers.** Earbuds and charging show for a moment. One team's live match shows while it is played. Timers of 5 and 25 minutes survive a restart.

### Files

- `IslandState.kt`: slots, swiping, hiding, lock state
- `ui/IslandStyle.kt`, `ui/IslandCards.kt`: colors and cards
- `service/TripParser.kt`, `service/RideLog.kt`: rides and orders
- `service/DeviceWatcher.kt`, `service/ScoreWatcher.kt`, `service/RainTimer.kt`

### Why this approach

- Rides are checked before the "silent" and "ongoing" filters, because those filters threw them away.
- The score key is typed into the app. This repo publishes its APKs, so a key inside the build would be public.
- The accessibility service already stays alive, so scores need no extra service.

### Known limitations

- The ride wording is a first guess. Record real notifications with the **Record rides and orders** card, then correct `TripParser`.
- Earbuds show one percentage. Left, right and case need Moondrop's own protocol.
- The earbud battery message is not a documented Android feature.

## Phase 2, step 5b — Following a Counter-Strike team

### What changed

Besides one football team, the island can now follow one Counter-Strike team (for example FURIA). It uses PandaScore's free plan, so it shows **that the match is live, which map is being played and how many maps each side has won**. It doesn't show the round-by-round score, because PandaScore only sells that on a paid plan.

### How to set it up

1. Make a free account at pandascore.co and copy your token.
2. In Rain Island, under **Live scores → Counter-Strike**, type the team name (`FURIA`) and paste the token. Tap **Save**.

The token stays on the phone, like the football key. It is never in the code, the repo or the APK.

### How it works

`EsportsWatcher` asks PandaScore for running CS matches (`/csgo/matches/running`) once a minute during a match and every 15 minutes otherwise, only while the screen is on. It picks the match where one side's name contains your team, or matches its short name. Maps won come from the match's `results`. If PandaScore leaves them out, the card shows "vs" instead of a made-up 0 – 0. The football card now does the same.

### Files

- `service/EsportsWatcher.kt`: new.
- `service/ScoreWatcher.kt`: `ScoreSettings` holds the PandaScore token and team too.
- `IslandState.kt`: `Extra.Match` scores can be missing.
- `ui/IslandCards.kt`, `ui/OnboardingScreen.kt`, `service/IslandOverlayService.kt`.

### Limitations

- Not yet tested against PandaScore. The fields and how quickly maps update will be checked during the first real FURIA match.
- PandaScore's free plan may not list every tournament.

## Phase 2, step 5c — First phone test fixes

### What changed

- **The island no longer covers the phone's own pop-ups.** When a message is important enough for One UI to show its own pop-up (importance "high"), the island stays at its small resting size instead of growing over it. The message is still one tap away. A song or ride in the pill keeps its place. If you turn off pop-ups for an app in Settings, the island becomes the pop-up again for that app.
- **Messages no longer stay hidden after you unlock.** On One UI, the keyguard can still report "locked" for a moment while the unlock animation plays. The island now treats the unlock broadcast itself as the answer, and asks again whenever something new appears while it thinks the phone is locked.
- **Tapping music always opens the app.** If the player has cancelled its own "open" link (as Spotify can after you close it), the island opens the app's main screen instead.

### Files

`IslandState.kt` (`peeks`), `service/NotificationMapper.kt`, `service/Senders.kt` (`open`), `service/MediaWatcher.kt`, `service/IslandOverlayService.kt` (lock checks), and 3 new tests in `IslandStateTest.kt`.

### Limitations

Whether turning off an app's pop-up in One UI lowers its importance, so the island grows again, needs checking on the phone.

## Phase 2, step 5d — The empty pill brings back what you hid

### What changed

Before, after you hid something (swipe up or long-press), the pill had nothing to show, so tapping it did nothing. Now a tap or a pull-down on the empty pill opens the last thing you hid, if it's still going: the song that's still playing, or the message that's still in the notification shade. Once the music stops or you clear the notification, there's nothing to bring back and the pill rests.

### Files

`IslandState.kt` (`restore()`, plus a note of what was hidden) and 3 new tests in `IslandStateTest.kt`.

## Phase 2, step 5e — Swiping between activities, for real

### What changed

- **One gesture handler instead of two.** The island used separate detectors for sideways and up/down drags, and they competed for the same finger. On the phone the sideways swipe often lost, so you couldn't get from music back to a timer. Now one handler waits until your finger has clearly moved, then follows the stronger direction: sideways switches, up hides, down opens. A small tick confirms each switch.
- **You can see there's more.** The compact pill already showed the next activity's icon on the right. The open card now also shows small dots at the bottom, one per live activity, with the current one bright.

### Files

`ui/RainIsland.kt` (gesture handler, `PageDots`), `IslandState.kt` (`cycle` reports whether it switched), and a new test: a running timer stays reachable when music starts.

## Phase 2, step 5f — Catching the phone's own pop-up

### What changed

Some apps (WhatsApp, for example) always show One UI's own pop-up, and Rain island can't hide it. So the island now works with it, as Vitor suggested: while the pop-up is on screen the pill stays small at the camera, and when the pop-up should be gone the island grows to the pop-up's size for one frame and springs back down into the compact pill, with a small tick. It looks like the message slides up into the island.

### How it works

- The island can't see when the pop-up leaves: that would need reading other apps' windows, which the brief forbids. So it waits `MotionTokens.PopUpHoldMs` (5 s, about One UI's default) after the message arrives.
- `IslandState.catchFromPopUp(id)` only runs if that message is still the one showing and nothing opened it. Opening, clearing or a newer message cancels it.
- `catching` makes the shape snap to `IslandSize.PopUpHeight` and the screen width, then the normal spring carries it into the pill.

### Known limit

If you swipe the pop-up away early, the catch still waits for the full 5 s. If the timing feels off on the phone, change `PopUpHoldMs`.
