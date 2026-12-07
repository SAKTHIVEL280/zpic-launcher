# Zpic domain glossary

The words the code and its reviews use for Zpic's concepts. Architecture terms (module, interface, seam, adapter, depth) are not defined here.

**Home arrangement**: everything on the home screen: its items, pages, the main page, and the widget bindings its widgets hold. Every change to home goes through `HomeArrangement` (`data/HomeArrangement.kt`), so page numbers, the undo window and binding lifetimes stay right whichever screen asks.

**Fine grid**: the home screen's grid, 10 × 12 cells by default and up to 16 × 20. An app takes about a fifth of the width by a sixth of the height (`appSpanX`, `appSpanY`). All positions and sizes are in fine cells.

**Launcher cell**: the big cell widgets declare their default size in (`targetCellWidth`/`Height`). Zpic reads it against a typical 4 × 5 phone grid.

**Natural size**: a widget's own size on an axis it can't be resized along: its minimum width or height in fine cells. A widget is placed at its natural size on such an axis and never stretched past it. Example: a search bar is one row tall.

**Widget binding**: the system's allocation behind a placed widget (`appWidgetId`). Released when the widget is gone for good: after the undo window, on reset, or when no page has room for it.

**Undo window**: the five seconds after a removal when Undo can put the item back. Only the latest removal can be undone.

**Surface**: a place an app can be shown: home, app pages, the A to Z list, search, recents, pickers. `AppVisibility` decides which apps show on each.

**Hidden app**: off every app page, search, recents and pickers, and off the pinned list and dock; it stays wherever it was put on home by hand. Different from a focus mode, which hides its apps everywhere while it's on.

**Smart group**: one of the app pages' groups. Built-in groups place apps by whole words of their name and package, what they can handle and their declared category; a **made group** is one someone created, holding the apps moved into it. Every group keeps a fixed place (which can be rearranged) and sorts its own apps by name, use, recency or by hand.

**Clock design**: one of the three looks each clock style comes in (`clockDesigns`), such as the Nothing style's pixel blocks, dot matrix and hollow dots. **Clock motion** is how its digits change: roll, flip, fade, pixels or none.

**Entrance**: the short animation a clock or Zpic widget plays each time home comes back. Skipped with reduced motion, or with Settle in on return off.

**Zpic widget**: one of Zpic's own home items drawn by Zpic (music, battery, date, search, agenda, timer, note, world clock, countdown, quick actions). It has no minimum size and lays itself out for any cell, takes its colours from the theme (`WidgetKit`), and keeps its own options and content in its item's `opts` (a note's text, a timer's end, a world clock's cities). Different from an Android widget, which keeps the size limits its app declares.

**Liquid motion**: Zpic's fluid effects, simulated as a water surface (`FluidSim.kt`): a row of columns with heights and speeds coupled like water, which waves, settles and then sleeps. It drives only the swipe hint at the screen's edge and the app pages' rising edge; nothing inside widgets moves like liquid. One switch; off with reduced motion.

**Edge merge**: widgets and the shelf against a screen edge merge into it (`fusedSidesOf`, `meltToEdges`). How merged they are (`fuseAmount`) follows how far their page is from resting, and drops to none while arranging, so the join draws back and returns smoothly as pages turn. See-through, Glow and photo cards never merge.

**Edge melt**: a Zpic widget or the shelf within a set distance of a screen edge is joined to it by a neck in its own colour (`meltToEdges`), thinning and parting as it moves away.

**Focus mode**: a named set of apps hidden by hand or on a daily schedule.

**Personal setting**: a setting that is this person's own (their apps, habits, permissions, what was measured on this phone), marked `@Personal`. A shared layout never carries one; importing a layout never replaces one. Every other setting is part of the **look**, which a shared layout carries.

**Launch gate**: the decision, on tapping an app, between opening it now and showing the pause first (`LaunchGate`). A distracting app always gets the pause; any app gets it once it reaches the daily open limit.

**Wallpaper facts**: what Zpic knows about the home wallpaper on screen: its id, accent colour, the system's dark-text hint and primary luminance (`WallpaperFacts`). Text colour and protection are decided from these, plus Zpic's own brightness map when it set the wallpaper itself.

**Your colours**: colours a person picks instead of the automatic ones: the clock (Custom clock tint), the text on the wallpaper, the date lines, icon background and symbol, the dock and the app pages. Null means automatic, chosen to suit the wallpaper and theme.

**Item colour**: one home item's own text colour (`tint`) and, for Zpic's widgets, folders and the shelf, its background (`bg`). It wins over Your colours for that item.
