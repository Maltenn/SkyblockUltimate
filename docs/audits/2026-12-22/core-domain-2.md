# Core, domain and api, the files not read before (third pass, 2026-12-22)

The files [engine.md](engine.md) lists under "Not read", plus the api module's own logic. No game text
was changed, and nothing looks different.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `ItemCatalog` (item list) | An update time that is not a number lost the whole list. In a damaged cached copy the error went uncaught, and no download was planned until the file was gone, so item names, NPC prices and upgrades stayed empty. In a download the list was refused. Not seen live. | An unreadable time counts as unknown and the list loads. |
| `WaypointWriter`, text format | A waypoint name with a semicolon made the exported text unreadable: the import splits at semicolons and refused the whole text. | The semicolon in a name is written as a comma. |
| `CollectionLogPage` | Scroll down in search results, then click the tab that is already open: the search closed but its scroll stayed, so a short source looked empty until you scrolled up. | The grid starts at the top. |

Each fix has a test that fails without it.

## Checked, nothing to fix

- **Game and file input:** `TabSheet`, `TabListParser`, `LoreLayout`, `MenuTypes`, `GuardMenus`, `ChatClassifier`,
  `ChatDispatcher`, `ItemReader`, `FactoryCatalog`, `CleanText`, `CompletionEngine`, `SkyblockCompletions`, `CompletionLearner`,
  `CommandLine`, `WarpCatalog`, `PlaytestScript`, `PlaytestLog`, `Playtest`, `RecordingGuide`, `GameDataParser`, `RecipeRegistry`,
  `RecipeData`, `CraftGraph`, `WaypointReader`, `WaypointCodec`, `WaypointImport`, `WaypointStore`, `StyleCode`, `StyleCatalog`,
  `SavedStyles`, `LookPreset`, `ThemeCodec`.
- **Pages and diagnostics:** `DiagnosticsReport`, `Scrubber`, `RecentProblems`, `NotePage`, `NoteDraft`, `CardLog`, `NpcDialogue`,
  `NpcSkins`, `Board`, `IslandLook`, `SettingsPage`, `EditorChrome`, `HudEditorView`, `EditHistory`, `Activities`.
- **UI:** `UiRoot`, `ScrollList`, the text field, slider, dropdown, segmented, button, toggle, label and `FillColumn` widgets,
  `Feel`, `Marks`, `ElementLayout`, `DrawList`, `CanvasMotion` and the animation classes, `Theme`, `Themes`, `Surfaces`,
  `ContainerLook`, `CardEffect`, `AlphaPainter`, `Colors`, `Contrast`, `Glyphs`.
- **api:** `TextPattern`, `Setting`, `SkyblockCalendar`, `SkyblockEvent`, `SkyblockDate`, `PetLeveling`, `SoundChoice`, `Election`,
  `Kept`, `AcrossWarps`, `TextMemo`, `RenderLimits`, `Mobs`, `MarkerLook`, `NameTagText`, `ChatFilter`, `DisplayMasks`, `MenuScale`,
  `Ui`, `Element`, `HudWidget`, `Placement`, `Prices`, `RecipePlan`, `SkyblockItem`, `Menu`, `MenuItem`, `TabList`, `TabWidget`,
  `Rect`, `Box`, `BlockArea`.

## Needs a live check or a decision

- **Long NPC lines** (`DialogueView`): the box draws three rows, by estimate about 135 characters on a wide screen and fewer at a small
  window or large GUI scale. A longer line is cut without a mark; the whole line is still in chat. The longest lines found in
  the reference mods (about 115 characters) fit at full width but can be cut on a narrow screen. Splitting a line over two
  pages changes how the box behaves, so it is Marc's call.

## Not read

- Core: the end of `Panel`, `PixelArt`'s drawing half, and the classes neither this pass nor engine.md names.
- api: `ThemeTokens` (names only), the text pattern holders (`DojoPatterns`, `WeirdoPatterns`, `NucleusPatterns`, `EssencePatterns`
  and the rest, covered by the pattern audits) and the small value records and service interfaces not listed above.
