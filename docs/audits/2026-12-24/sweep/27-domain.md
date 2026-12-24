# Sweep 27: domain, processor, testkit and bench

New this time: every recording in `testkit` was played through the readers damaged (each row missing once, neighbouring rows
swapped, an empty update, a warp in the middle). `DamagedRecordingsTest` keeps doing that. Played from recordings only, not on
live Hypixel today.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| **The area was never read in the Rift.** The sidebar there has no time line, and the reader only looked below the time. In the live recording of 2026-12-14 "Wizard Tower", "Wyld Woods" and "Enigma's Crib" were all missed, so Rift features that wait for an area stayed silent. Their own tests used the old `ф` line, which is no longer sent. | The line with Hypixel's area glyph is the area wherever it stands (U+E067, in the Rift U+E020: the recording, Skyblocker `SkyBlockIcons.java`) | `DamagedRecordingsTest.theAreaIsReadInTheRiftAndNeverFromAnotherSection` |
| **"Slayer Quest" was read as the area.** Hypixel can leave the area line blank for a while (at least 160 ticks in the Hub in the same recording). The reader then took the first line of the next section. Area alerts, Discord status and shared coordinates could show it. | A blank line ends the search, and the last known area stays | same test, and `aMissingRowInventsNothing` |
| "www.hypixel.net" was read as the objective when the objective's text came late | The same | `aMissingRowInventsNothing` |

Both tests were seen to fail on the old reader and pass on the new one.

## Read without a fault

- **Session and state:** `GameSession`, `SidebarState`, `TabState`, `TabListParser`, `TabSheet`, `MenuState`, `ProfileState`,
  `PublishedValues`, `ActionBarState`, `PetReader`. After a warp in the middle of any recording no value of the old server is left,
  and one whole update after a damaged one puts every value right.
- **Mobs:** `MobState`, `MobReader`, `KillCredits`, `BiteMarker`, `AreaFact`. The recordings hold no entities, so these were read, not played.
- **Chat and commands:** `ChatDispatcher`, `ChatClassifier`, `ChatPatterns`, chat history, `CompletionEngine`, `CompletionLearner`,
  `CompletionMemory`, `SkyblockCompletions`, `StashWaiting`, `WarpCatalog`.
- **Rest:** `CleanText`, `PatternCatalog`, `ItemReader`, `LoreLayout`, `MenuTypes`, `GuardMenus`, `BossBarText`, `FactCodec`, `FactQueue`,
  `FactWindow`, `NetworkWindow`, `Playtest*`, `RecordingGuide`, `RegistrationProcessor`, `ReplayHarness`, `Recording`, `AfterEveryTest`.

## Only live Hypixel can settle

- **Rift features now wake up.** Walk from the Wizard Tower to the Wyld Woods, West Village and the Colosseum: the area in
  `/sbu values` follows, and each guide appears only in its own place.
- **"None" as an area.** Hypixel sends it for a moment after a warp and we publish it as it is, as before. Watch whether a card ever shows it.
- **An action bar gain that comes back** after an ability line covered it would count twice. No recording shows it happening: use an
  ability right after a kill while recording.

## Not read

`Bench`, `LongSession`, `Scenes`, `AreaScenes`, `FirstHours`, `Budget`, `FixedPrices`, `Scene`, `Walker` and `PatternCoverage` (tools, not in the mod).
