# Third-party code

The files in `src/main/java/com/farmhand/farming/` (except `PatchTracker.java`) are copied from RuneLite's Time Tracking plugin (https://github.com/runelite/runelite, `runelite-client/src/main/java/net/runelite/client/plugins/timetracking`, commit `02c63a4b92ed1d574d604478aa30bc9ad8eaa5ae`). They keep their original BSD-2 licence headers, and only their package name and access modifiers were changed. `PatchTracker.java` is adapted from RuneLite's `FarmingTracker.java` (Copyright (c) 2018 Abex, BSD-2).

This plugin reads (never writes) the patch data that the Time Tracking plugin saves, if that option is on.

The teleport pairings in `Travel.java` and the quest checks in `PatchAccess.java` follow Quest Helper's herb run and tree run helpers (https://github.com/Zoinkwiz/quest-helper, commit `df988ff892503fb1ef1402e45253039f4687d444`, BSD-2, Copyright (c) 2020, Zoinkwiz).

Crop levels, XP values, seeds per patch, smallest harvests and protection payments in `Crop.java` are facts taken from the OSRS Wiki's farming tables (https://oldschool.runescape.wiki), whose text is licensed CC BY-NC-SA 3.0.

How tool leprechaun storage is counted (in `Stock.java`) was checked against Farming Helper (https://github.com/FrederickCampbell/runelite-plugins, BSD-2).

The walking distances and teleport landing spots behind `Travel.java` were measured from Shortest Path's transport data (https://github.com/Skretzo/shortest-path, commit `0effba9d45b114e1c85f243e8dafebe8ca019078`, BSD-2).
