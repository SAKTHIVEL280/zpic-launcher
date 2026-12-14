# Zpic domain glossary

The words the code and its reviews use for Zpic's concepts. Architecture terms (module, interface, seam, adapter, depth) are not defined here.

**Home arrangement**: everything on the home screen: its items, pages, the main page, and the widget bindings its widgets hold. Every change to home goes through `HomeArrangement` (`data/HomeArrangement.kt`), so page numbers, the undo window and binding lifetimes stay right whichever screen asks.

**Fine grid**: the home screen's grid, 10 × 12 cells by default and up to 16 × 20. An app takes about a fifth of the width by a sixth of the height (`appSpanX`, `appSpanY`). All positions and sizes are in fine cells.

**Launcher cell**: the big cell widgets declare their default size in (`targetCellWidth`/`Height`). Zpic reads it against a typical 4 × 5 phone grid.

**Natural size**: a widget's own size on an axis it can't be resized along: its minimum width or height in fine cells. A widget is placed at its natural size on such an axis and never stretched past it. Example: a search bar is one row tall.

**Widget binding**: the system's allocation behind a placed widget (`appWidgetId`). Released when the widget is gone for good: after the undo window, on reset, or when no page has room for it.

**Undo window**: the five seconds after a removal when Undo can put the item back. Only the latest removal can be undone. `HomeArrangement` keeps it (`keepUndoWindow`, run while home is on screen).

**Arrange session**: arranging home, from opening arrange mode to Done (`ArrangeSession`): what's **selected**, what's **lifted** and carried (between pages too), what's being resized, and the rules for **putting it down**. Every way of moving an item (dragging it while arranging, picking it up from the resting home screen, holding an Android widget) goes through it, so all of them land the same way: snapped to the app grid, joining what they're dropped on, sent on to another page when theirs is full. Moved less than half a cell, a lifted item was only held and stays put. The actions offered beside a selected item are its rule too (`arrangeActions`). Changes to home itself go on to the Home arrangement.

**Surface**: a place an app can be shown: home, app pages, the A to Z list, search, recents, pickers. `AppVisibility` decides which apps show on each.

**App choices**: the apps a list offers and their order, the same for the app pages, their search and every picker (`appChoices`, `data/AppChoices.kt`): the apps the Surface shows, A to Z as the rail letters run, or, with a search, those whose name (or, renamed, the name they came with) matches, best first and most opened first among equals. Never matched by package name.

**Hidden app**: off every app page, search, recents and pickers, and off the pinned list and dock; it stays wherever it was put on home by hand. Different from a focus mode, which hides its apps everywhere while it's on.

**Smart group**: one of the app pages' groups. Built-in groups place apps by whole words of their name and package, what they can handle and their declared category; a **made group** is one someone created, holding the apps moved into it. Every group keeps a fixed place (which can be rearranged) and sorts its own apps by name, use, recency or by hand.

**Clock design**: one of the looks each clock style comes in (`clockDesigns`): three for most styles, four for Dot matrix (round dots, stacked dots, blocks, rings). Designs and styles are named for what they look like, never for whose phone they resemble. **Clock motion** is how its digits change: roll, flip, fade, pixels or none.

**Clock fit**: how the clock's time fills its frame on home (`ClockFit`). **Keeps its shape** (the default) grows the time evenly to the frame's smaller side; **Stretches taller** lets the digits grow taller than they are wide when the frame is tall, as a phone's lock-screen clock does, up to `STRETCH_TALL`. Only the time adapts; the date and everything else keep their size.

**Edge swipe**: with more than one home page, a swipe right on the first page or left on the last has no page to turn to, so it runs that side swipe's gesture. **Two-finger gestures**: pinch in, pinch out, and two fingers swiped up, down, left or right together, each bindable like the one-finger swipes. A one-finger swipe **locks** once its hint has fully shown: turning the finger after that never makes it another swipe, and once its hint has started to show it can no longer become the swipe across from it (sideways into down, or down into sideways). A two-finger gesture is **held** as soon as its hint shows (`TwoFingerPath`): it runs only if the fingers go far enough its own way. Every swipe and pinch but swipe up (where the app pages themselves follow) has a **gesture hint** as it's made (a double-tap, made in an instant, has none); a gesture can be set to run **quiet**, with no hint and home not moving (`gestureQuiet`). These rules live in one place, `ui/HomeGestures.kt`: `SwipePath` for one finger (and the edge swipe, fed the page's pull), `TwoFingerPath` for two; the hint and what letting go runs are read from the same rule, so they can't disagree. **Home touch** (`HomeTouch`) is everything between the fingers and those rules: which two fingers make the pair (a pair that changes fingers makes nothing), a second finger cutting an edge swipe short, one firing distance for one-finger and edge swipes, the start point a side swipe's hint shows above, and letting go of the hint however a touch ends. The screen's pointer handlers only report the fingers to it. A gesture ticks once: as its hint arms, or as it runs when it showed no hint (quiet, or a double-tap).

**Style**: one choice for every surface at once (`SurfaceStyle`): Standard, or Blur, where widgets are frosted, the dock, folders, notification cards and app pages see-through, and home blurs behind what opens over it.

**Widget look for all**: the look a Zpic widget takes when it hasn't been given its own (`baseWidgetLook`): the one picked in Look and feel, else the style's (Blur: Frosted, else Tonal). A widget's own look, then its own colours, win over it.

**More options**: fine-tuning folded under one row in a settings group (`More`), named by what's inside. Show every option keeps every fold open, and opening a folded row from search opens its fold.

**Settings search**: the index of every settings row (`settingsIndex`, `SettingsSearch.kt`). A row's choices are search words read from the list the row itself shows (`choices`), never retyped. `SettingsSearchTest` reads the settings pages' source and fails if a row has no entry or an entry has no row. What makes a row show is a **shown-when rule** (`Shown`, `SettingRules.kt`), written once as both the check the page makes and the words search says it in; the row and its entry name the same rule, and a result says what shows its row only while that row is hidden. Each adjustable setting's range is written once too (`SettingBounds`): its slider's ends and what `sane()` holds a loaded value to.

**Motion**: springs that move and stop, with at most one overshoot set by the bounce slider. Nothing in Zpic moves like liquid: no water, rippling or waving motion, melting, drops or wobble. The one exception, asked for, is the joined shelf meeting the screen's edge (see Joined shelf), and even that slides and spreads, never wobbles. A still shape with a scalloped edge (the battery ring, the shape icons) is a shape, not motion, and is fine.

**Entrance**: the short animation a clock or Zpic widget plays each time home comes back. Skipped with reduced motion, or with Settle in on return off.

**Zpic widget**: one of Zpic's own home items drawn by Zpic (music, battery, date, search, agenda, timer, note, world clock, countdown, quick actions). It has no minimum size and lays itself out for any cell, takes its colours from the theme (`WidgetKit`), and keeps its own options and content in its item's `opts` (a note's text, a timer's end, a world clock's cities). Different from an Android widget, which keeps the size limits its app declares.

**Focus mode**: a named set of apps hidden by hand or on a daily schedule.

**Personal setting**: a setting that is this person's own (their apps, habits, permissions, what was measured on this phone), marked `@Personal`. A shared layout never carries one; importing a layout never replaces one. Every other setting is part of the **look**, which a shared layout carries.

**Launch gate**: the decision, on tapping an app, between opening it now and showing the pause first (`LaunchGate`). A distracting app always gets the pause; any app gets it once it reaches the daily open limit.

**Scene**: one of Zpic's wallpapers (`Scenes`), in one of its three **colour sets** (`Tones`), picked inside its sheet in the picker. It's one of three kinds (`SceneKind`). **Unlock** (Aura): drawn at an unlock progress from 0 (the lock screen's moment) to 1 (home's); set moving, `MotionWallpaper` plays from one to the other as the phone unlocks and draws nothing at rest. **Animated** (the twenty in `Gallery`): its first frame on the lock screen; unlocking plays its motion to its last frame, which stays on home. Each is choreographed over the unlock itself (`selfEased`: its shader is given plain progress 0 to 1 and each part, a `Flow` or `Flight`, eases over its own stretch of it), so things travel, grow and turn rather than a slow loop being sampled. Frames mid-unlock are rendered small by the pixel and scaled up, with what must stay sharp (stars, orbs) drawn over them; the two resting frames are rendered once and kept, like Aura's. **Still** (the sixty in `Gallery`): one picture. Every scene is **lit** by the pixel (`Raster`), in linear light, dithered, with film grain. Nothing in a scene moves like liquid: light drifts, orbs float, halos turn, stars twinkle.

**Wallpaper facts**: what Zpic knows about the home wallpaper on screen: its id, accent colour, the system's dark-text hint and primary luminance (`WallpaperFacts`). Text colour and protection are decided from these, plus Zpic's own brightness map when it set the wallpaper itself.

**Your colours**: colours a person picks instead of the automatic ones: the clock (Custom clock tint), the text on the wallpaper, the date lines, icon background and symbol, the dock and the app pages. Null means automatic, chosen to suit the wallpaper and theme.

**Item colour**: one home item's own text colour (`tint`) and, for Zpic's widgets, folders and the shelf, its background (`bg`). It wins over Your colours for that item.

**Dynamic island**: the black shape Zpic's accessibility service draws around the camera cutout over every app (`IslandHost`, `IslandGeometry`). It is **compact** around the hole (a live activity, music's cover and progress, the torch), **wide** for a moment's news (charging, sound mode, a device) and a **card** when open (the player, a live activity) or for a new notification; a card is as tall as its content, measured. It's sized from the lens, not the cutout's reported box (often far bigger), times the size set, and text on the pill is sized by the pill rather than the phone's text size, ending in an ellipsis where the screen runs out. A hole to one side grows the island toward the middle. It's drawn in a window fixed at the screen's corner that takes no touches, so it never jumps as windows move; touches go to an invisible **touch window** placed exactly over it, which hands them on and hears about taps anywhere else (which close it). It follows Zpic's theme unless set black, staying dark round the lens. It steps aside when the status bar's window leaves the screen (full-screen apps).

**Joined shelf**: the notification shelf against the left or right side of home, slid out to the screen's edge (icons and all) with its end there spread flat on the glass and its corners curving outward along it (`joinedShelf`). Home's pages reach out over the side margins to the glass (`pagesToTheGlass`), so a joined shelf draws within its own page and slides with it, never onto the next. The join melts back into a plain pill as soon as a page moves or anything moves home as a whole (a gesture pulling or pinching it, the app pages, its settle on return: `LocalHomeShifted`), and out again once it settles (`LocalShelfMelt`). Not while arranging. Its shape is the icon shape unless one is chosen for it (`shelfShape`).
