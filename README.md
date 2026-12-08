# Zpic Launcher: minimal Android launcher with Material You

<img src="store/icon-512.png" width="96" alt="Zpic Launcher icon">

**[Download the APK](https://github.com/SAKTHIVEL280/zpic-launcher/releases/latest)** · **[Website](https://sakthivel280.github.io/zpic-launcher/)**

<p>
<img src="docs/screenshots/home.png" width="19%" alt="Minimal home screen">
<img src="docs/screenshots/edit.png" width="19%" alt="Arranging the home grid">
<img src="docs/screenshots/app-list.png" width="19%" alt="Text-only A to Z app list">
<img src="docs/screenshots/groups.png" width="19%" alt="Smart app groups">
<img src="docs/screenshots/wallpapers.png" width="19%" alt="Wallpaper designs">
</p>

A minimal Android launcher: stock feel, Material You colour, Material 3 Expressive motion, and deep customization kept out of sight. Kotlin + Jetpack Compose, minSdk 29, about 3 MB.

Install the APK from Releases, open **Zpic**, tap **Set as default**.

## Why Zpic

A free, open-source alternative to launchers like Nova, Niagara, Lawnchair and Olauncher, for people who want a minimal Android home screen that still feels like stock Android. No ads, no account, no tracking: it goes online only to check GitHub for its own updates, which you can turn off.

## Using it

- **Swipe up** for apps. **Swipe down** for notifications. **Double-tap** to lock. **Pinch in** to arrange home, **two fingers down** for quick settings, and pinch out, two fingers up and the side swipes to set as you like (with several pages, the side swipes work past the first and last page). Each can instead open quick settings, recent apps, search, an app, arrange home or take a screenshot. Settings, Gestures shows each one being made.
- **Hold** anything on home and drag it, or hold empty space to arrange. Pull a corner to resize. Drop an app on another to make a folder.
- **Long-press an app** to pin, rename, hide, add a pause, see its shortcuts or uninstall.
- **Four app pages:** names A to Z, icons, custom pages or smart groups (Customize → App pages).
- **Customize:** every page has a bar to jump between its sections, fine-tuning waits under More options, and search, there or on home, finds any option by name. [FEATURES.md](FEATURES.md) lists everything and where it is.

## What's in it

| Area | Options |
|---|---|
| Style | One switch for every surface: Standard, or Blur (frosted widgets, see-through dock, folders and app pages, home blurred behind what opens). One look, corner shape and glow strength for all widgets; 10 typefaces from the phone's own fonts |
| Colour | System colours (Material You, or tools such as ColorBlendr), directly from the wallpaper, or 6 fixed palettes; light/dark, pure black |
| Motion | Expressive, Calm or Reduced, with speed and bounce sliders and a live preview. Calm, solid motion: nothing moves like liquid, nothing melts into the screen's edges. Switches for swipe hints, blur behind, living widgets, entrances, home moving with apps and press feedback (with a depth slider); six home page effects and four ways for the app pages to open; swipe distance; haptics with a strength control |
| Widgets | Zpic's own: Glance (what matters now, from your calendar, music and battery), search bar with voice and Google Lens, music (record, album art, bar, minimal) with a wavy (still, never flowing) track, calendar, date, agenda, timer and stopwatch, note and checklist, world clock, countdown, quick actions (torch, camera, alarms and more), photo, storage and memory, screen time, voice notes, games (noughts and crosses against the phone, pairs, dice), and battery (ring, capsule, bar, number). Material 3 Expressive throughout: wavy progress rings that hold still, shapes that morph. Each fills any size down to half an app space, takes its colours from your theme (Tonal, Frosted, Solid, Accent, Vivid, Glow or none), and has its own accent, background strength, text size, corners and colours |
| Clock | 15 styles picked from live previews: Stacked, Inline, Slim, Bold, Dot matrix (round dots with one red dot, stacked dots, blocks, rings), Two-tone, Condensed, Cards, Analog, In words, Small, Segment (plain, italic, ghost), Rings (rings, arc, minute dots), Editorial and Column, each in its own designs. Digits that roll, flip, fade or rebuild pixel by pixel, an entrance each time you come home (with its own speed), seconds, a pulsing separator. Weight, colour, hour format, leading zero, AM/PM, date format and position. Keeps its shape, or stretches taller to fill a tall frame like a lock-screen clock: only the time adapts, the date stays as it is |
| Home | Fine grid of up to 16 columns and 20 rows, multiple pages, widgets, folders, an advanced dock (search button, music controls above it, calendar and battery panels), widget stacks, a notification shelf, a music player, undo, layout presets, shareable layouts, a layout lock, and a hidden status bar option |
| Search | Apps, contacts, Zpic's own settings (opened at the row), phone settings, app shortcuts if you switch them on, a calculator, and web fallback |
| App pages | Names A to Z, icons with labels, custom pages (drag apps to any cell), smart groups you can add to, rename, rearrange and sort (by name, use, recency or by hand), with a scroll bar that jumps group by group and category chips that show one group at a time. A separate Recent card with how long ago each app was used |
| Icons | Full colour, Tonal, Surface, Two-tone, Glyph only, Monogram; icons that match your widgets; 7 shapes; Nova/ADW icon packs |
| Wallpaper | 8 original scenes that change as you unlock: Daybreak, Eclipse, Bloom, Aperture, Doorway, Orbit, Paper and Signal, each in 3 colour sets. Set one moving and the lock screen's moment turns into home's as the phone unlocks (it draws nothing at rest); set it still and the lock screen gets the first moment, home the second. Each plays its unlock in the picker. Or use a photo; apply to Home, Lock or both; keep the lock screen matched; dim |
| Focus | Focus modes with schedules, a pause before distracting apps, daily open counts, hidden apps, notification dots |
| Backup | Save and restore the whole setup as one JSON file |

Icons drawn as flat PNG or JPG images are converted too: the logo is lifted off its plate and recoloured to match. If an icon has no usable logo, it becomes a monogram rather than a blank block.

Smart groups use the app's name, what it can do (an app that handles `upi://pay` is a payment app) and its declared category. Their order never changes with use, so muscle memory holds. Long-press an app to move it. Any single icon can be changed from its long-press menu.

Still wallpapers are written to home and lock separately, and can be handed to the phone's own wallpaper app. The moving wallpaper is set through Android's own live-wallpaper preview.

Apps open with the phone's own animation. Android lets only the phone's built-in launcher run the shared icon-to-window transition, and since Android 13 it ignores other launchers' custom ones, so Zpic offers none; home eases back with it instead.

## Permissions

Off until you enable them: **Accessibility** (only to lock the screen), **notification access** (for dots, the shelf and the music player), **contacts** (for search), **calendar** (for the next event line) and the **microphone** (only while recording a voice note).
Usage access is optional, for showing apps opened outside Zpic in Recent and for the Screen time widget. `QUERY_ALL_PACKAGES` reads icon packs. `EXPAND_STATUS_BAR` uses a hidden API, so swipe-down could fail on a heavily modified ROM.

## Research behind the design

Sources are reviews, forums and developers' own claims, not user surveys, so treat these as signals.

- People praise fast, ad-free, list-driven launchers, and worry about abandonment after Nova's troubles ([Android Authority](https://www.androidauthority.com/best-android-launchers-3580969/), [SlashGear](https://www.slashgear.com/2237061/best-android-launchers-must-try-2026/)).
- Niagara is criticised for thin customization ([Computerworld](https://www.computerworld.com/article/1700995/android-launcher-ergonomic-efficiency.html)), so Zpic has depth, one layer down.
- Ultra-minimal launchers can be too austere, and KISS lacks widgets ([AlternativeTo](https://alternativeto.net/software/niagara-launcher/)), so Zpic keeps one widget slot.
- Pauses are designed as speed bumps, not walls ([Defang](https://f-droid.org/en/packages/com.defang.launcher/), [Pause](https://www.raftlabs.com/portfolio/pause-screen-time-app), [a Niagara request](https://niagaralauncher.featurebase.app/p/intent-based-delay-for-distracting-apps)). Their effectiveness figures are unverified vendor claims.
- Open [Kvaesitso requests](https://github.com/MM2-0/Kvaesitso/issues) include long-press access to settings and a dead zone near the dock; Zpic's long-press menu covers the first. Weather on the clock is also requested and left out on purpose, to stay minimal.
- Themed icons follow [Android's adaptive icon guidance](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive).

## Building

```
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

Material 3 is pinned to `1.5.0-rc01` because `MotionScheme` is internal in stable 1.4.0. It's a release candidate, so move to 1.5.0 stable when it ships ([release notes](https://developer.android.com/jetpack/androidx/releases/compose-material3), [MotionScheme API](https://developer.android.com/reference/kotlin/androidx/compose/material3/MotionScheme)).

### Signing

Zpic updates itself from GitHub releases (Settings > Updates), and Android only installs an update signed with the same key as the copy it replaces. So every release must be signed with one key, kept forever:

1. Create it once: `keytool -genkeypair -v -keystore zpic-release.jks -alias zpic -keyalg RSA -keysize 4096 -validity 36500`. Keep the file and passwords somewhere safe; losing them means users must reinstall.
2. For local release builds, put `storeFile`, `storePassword`, `keyAlias` and `keyPassword` in `keystore.properties` (gitignored).
3. For GitHub releases, add the repository secrets `ZPIC_KEYSTORE_BASE64` (the output of `base64 -w0 zpic-release.jks`), `ZPIC_KEYSTORE_PASSWORD`, `ZPIC_KEY_ALIAS` and `ZPIC_KEY_PASSWORD`.

Without a key, local release builds use the debug key. The GitHub release won't publish without one, and checks that the APK carries Zpic's certificate (its SHA-256 is in `release.yml`; a fork signing with its own key changes it there). Change `applicationId` before the first release if you want a different one, because it can't change afterwards. Store text, icon and privacy policy are in `store/`.

## Guides

- [Minimal Android launcher, free and open source](https://sakthivel280.github.io/zpic-launcher/minimal-launcher-android.html)
- [Text-only Android launcher with an A to Z app list](https://sakthivel280.github.io/zpic-launcher/text-launcher-android.html)
- [Material You launcher for Android with themed icons](https://sakthivel280.github.io/zpic-launcher/material-you-launcher.html)
- [Launcher that themes every app icon on Android](https://sakthivel280.github.io/zpic-launcher/themed-icons-launcher.html)
- [Open-source launcher alternative for Android](https://sakthivel280.github.io/zpic-launcher/open-source-launcher-alternative.html)

## Contributing

Issues and pull requests are welcome. Run `./gradlew :app:testDebugUnitTest` before opening one.

## License

Apache 2.0. See [LICENSE](LICENSE).
