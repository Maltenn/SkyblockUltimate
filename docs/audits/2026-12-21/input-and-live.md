# Audit 2026-12-21: input handling and live capture

Second-pass audit (brief: shared audit brief of 2026-12-21) for `platform/` (not `platform/ui` looks)
and the behaviour that only shows on the live server. Branch `claude/audit2-input-live`.

## 1. Input handling inventory

"Game test" means `./gradlew :platform:runClientGameTest` drives it with the real keyboard or mouse
(Fabric's test input), not by calling our code directly. New = added in this audit
(`platform/src/gametest/.../InputGameTest.java`).

| Input | Code | Game test |
| --- | --- | --- |
| HUD details key (Left Alt held) | `SkyblockUltimateClient` `hudDetailsKey` | yes (holds the key) |
| HUD editor key (unbound) | `hudEditorKey` | no: the editor is opened with `setScreen`; everything inside it (click, drag, Tab, Escape, the percent field) is driven by the real mouse and keys |
| NPC dialogue: Enter, Escape, Space | `KeyboardHandlerMixin`, `NpcDialogueHost` | yes |
| Command keys 1 to 10 | `CommandKeys`, `CommandSend`, `core.keys.KeyBook` | **new**: a bound key sends `/pets` as `pets` once; with a menu open it sends nothing |
| `/sbu key ...` (setting the keys) | `SbuCommands` | no (unit tests: `CommandKeysTest`) |
| Slot lock key K, hotbar and over a menu slot | `ItemKeys`, `SlotLock` | **new**: K locks the held slot, K over the slot in the inventory unlocks it, the menu stays open |
| Item wiki key F4 over a menu item | `ItemKeys`, `ItemWiki`, `PlatformLinks.confirm` | **new**: F4 over a SkyBlock item in a chest opens the link prompt |
| Fishing share keys (catch, spot) | `chat/ShareKeys` | partly: `ShareKeys.press` is called directly (not the key); the Enter that stays local is real |
| Playtest keys next / back / mark | `PlaytestHost` | no |
| Price sign Tab fill | `item/PriceSign` | yes (`signPrice`, the fix for #509) |
| Sign calculator Enter | `chat/InputHints`, `Calculator` | **new**: `12*3` on Hypixel's amount sign, Enter writes `36` |
| Chat calculator Enter | `chat/InputHints`, `Calculator` | **new**: `=12*3`, Enter writes `36` and sends nothing |
| `!here` coordinate share Enter | `CoordShare` through `TextInputs` | yes |
| Command autocomplete | `mixin/CommandSuggestionsMixin`, `chat/CommandCompletion` | no (unit tests: `CommandCompletionTest`) |
| Chat tab clicks, HUD card clicks with chat open | `mixin/ChatScreenMixin`, `ChatSheet`, `HudHost.click` | yes |
| Chat copy (right click a line) | `mixin/ChatCopyMixin`, `chat/ChatCopy` | **new**: right click on a fresh line copies it |
| Chat history | `mixin/ChatHistoryMixin`, `chat/ChatHistory` | yes |
| Menu search box: click to focus, typing, Backspace, Enter | `item/MenuExtras`, `ui/KeyText` | **new, not run yet**: a click focuses, letters type from key presses, E is kept from the menu while typing, Enter leaves the box and E closes the menu again |
| Menu search box: Ctrl+F, right click clears | `MenuExtras` | no: Fabric's test input sends every key with modifier bits 0, so no Ctrl shortcut can be tested (also true for any Shift/Ctrl/Alt variant of our keys) |
| Quick navigation tabs (clicks, burst gate, warp confirm) | `item/MenuButtonsHost`, `QuickNav` | yes |
| Item guard, menu click (Huntrap) | `item/ItemGuardHook`, `mixin/MultiPlayerGameModeMixin` | yes (click, shift-click, number swap) |
| Item guard, drop key (Q) | same | **new** (through a locked slot) |
| Item guard, container move | same | **new** (click on a locked slot keeps the item) |
| Item guard, use (right click) | `ItemGuardHook.mayUse` (`UseItemCallback`), `UseGuard` | no |
| Item guard, NPC sell / salvage / trade / quick craft | `ItemGuardHook`, `GuardMenus`, `ItemProtection`, `DungeonSalvage`, `QuickCraftGuard` | no (unit tests only) |
| Item guard, Ctrl+Q throw in a menu, click outside the menu | `ItemGuardHook` | no |
| Menu clicks the solvers watch (Chronomatron, Ultrasequencer, Superpairs, terminals) | features through `ItemGuard` / menu facts | no |
| Sign suggestions from features (Bazaar quantity and reorder, auction undercut, Rancher's boots) | `SignSuggestions` providers | the mechanism yes (a test provider), the providers no |
| Settings screen, title screen, pause menu, welcome tour | `ui/*` | yes |
| Waypoint import and export (clipboard), `/sbu sound`, `/sbu diagnostics copy`, `/sbu nav` | `SbuCommands` | yes (through `sendCommand`) |
| Collection log screen keys | `ui/CollectionLogScreen` | no |

Not added, and why: the use guard needs a SkyBlock item whose right click the test world turns
into an item use without side effects (doable, next pass); the NPC sale, salvage and trade guards
need a fake shop menu matching `GuardMenus` (also doable, but each case repeats the Huntrap
pattern already covered); playtest keys and the collection log need their own fixtures.

**A test gap to know about:** `TestInput.typeChars` sends character events straight to the screen.
Live on Minecraft 26.4 (SDL3), character events arrive only while a vanilla text box asked for
text input; our own boxes type from key presses (`KeyText`, the reason typing failed in the
2026-12-17 playtest). So a check that uses `typeChars` on one of our own boxes can pass while the
live game types nothing. The settings screen test ("typing edits the text setting") uses
`typeChars`; the new menu search test uses real key presses (Fabric's test input fills the SDL
keycode from the scancode, as the live game does). The sign and chat fields are vanilla boxes, so
`typeChars` is right there.

## 2. Capture layer: live differences

Compared with Skyblocker (`sources/Skyblocker-main`) and SkyHanni 9.8.0, and with the committed
live recordings (`testkit/src/test/resources/recordings/live/*.jsonl`, 2026-12-14).

Fixed:

| Where | What was wrong | What changed |
| --- | --- | --- |
| `capture/ChatFilterHook.decorate` | Gave up on any line with a `§` code inside its literal text. Hypixel puts codes inside literal text (live recordings: action bar and sidebar), so chat inserts (profile icons, #622) most likely never showed live. | Codes split into styles the way the font renderer reads them (Skyblocker `ChatRuleConfigScreen.java` does the same with `applyLegacyFormat`); click and hover kept; unchanged line when offsets do not line up. Tests in `ChatFilterHookTest`. |
| `capture/GameCapture.register` | Chat was captured in Fabric's `ALLOW_GAME` default phase. Fabric stops at the first listener that returns false, so a line another mod hides first (SkyHanni or Skyblocker chat filters, both common next to ours) never reached our features. Player chat used `CHAT`, which never fires for a hidden line. | Capture registers in its own `skyblockultimate:capture` phase ordered before the default phase, on `ALLOW_GAME` and `ALLOW_CHAT`. Our own filter still runs after capture. |

Live risks found (not fixed here, one line each):

1. **Hypixel's resource-pack glyphs replace the text symbols.** The live action bar carries
   private-use characters (U+E010 for health, U+E003 for mana, U+E008, U+E017, U+E028) where
   ❤, ✎, ❈ used to be; the sidebar location uses U+E067 and others. Skyblocker `utils/SkyBlockIcons.java`
   and SkyHanni `SkyblockStat.kt` show the same glyphs in chat, lore and gemstone names. Only
   `ActionBarState`, the sidebar area reader and a few patterns (MobTypePatterns, Gem) know them;
   domain and feature patterns still use ❤ (23 files), ✦ (27), ✯ (19), ☘, ⸕, ⏣, ❁, ❈, ф, ✎, ☣.
   Each area audit has to add the glyph variant where the reference mods show one. Biggest single
   risk for "worked in tests, dead live".
2. The live recordings hold no tab list, no menu contents and no ordinary chat (scrubbed away),
   so those channels are proven by reference mods only, never by our own capture.
3. Formatted text differs from SkyHanni's: we write `§r` only where the style changes and keep a
   leading `§f`; SkyHanni writes `§r` after every part. Their formatted REGEX-TEST strings will not
   match our `formatted()` byte for byte. Today only `PetReader` reads formatted text.
4. Text display entities (`Display.TextDisplay`) are not captured; newer areas label things with
   them (SkyHanni `WormholeFinder.kt`, Skyblocker `SafariGlowAdder.java`). A name-tag feature for
   such text is dead live.
5. Name tags pass on as plain text plus the first colour; health hearts in tags may be glyphs (1).
6. Sidebar lines join team prefix + owner + suffix; both references join prefix + suffix. Live owners
   are colour-code junk our plain text drops, so no difference today.
7. The sound hook (`SoundManagerMixin`, `SoundManager.play`) also sees sounds the client plays by
   itself; SkyHanni reads the sound packet only. A feature keyed on a sound the client also plays
   locally (UI clicks, the player's own footsteps) can fire on our own actions.
8. Tab header and footer come only from the packet hook; with that mixin missing the polling
   fallback has neither.
9. Opening the player's own inventory sends a menu-opened fact (id 0, title "Crafting"); a feature
   matching titles loosely could react to it.
10. Matches the references: sidebar order and 15 lines, tab list order and 80 entries, action bar
    as overlay chat, menu title read when the screen opens (before the items, the packet order is
    right), lore from the raw lines, titles and subtitles from their packets, Mod API modes passed
    raw (live: `dynamic`, `hub`, `dungeon_hub`, `garden`).

## 3. Island scope

`GameSession` puts the raw Mod API mode in `context.island()`; `Scope.islands(...)` compares it
exactly. A readable id (`galatea`, `the_end`, `kuudras_hollow`, `private_island`, `torrhus_canyon`)
works only because every such list also names the mode, which they all do.

About 210 `islands = {...}` entries and about 90 runtime comparisons were checked against
Skyblocker's `Location` and SkyHanni's `IslandType`. Every annotation scope is right. Fixed:

| File | Old -> new | Why |
| --- | --- | --- |
| `features/fishing/.../FishingBait.java` | `case "park"` -> `case "foraging_1"` | The switch is on the raw mode; "park" is neither a mode nor our id (`the_park`), so The Park never counted as water for the wrong-bait check. |
| `features/everyday/.../Weather.java` | `book.forgetCurrent(id)` -> `book.forgetCurrent(island)` | The weather book is keyed by our id; forgetting by the raw mode missed the page, so a stale reading survived arriving on Spider's Den or The Park. |

Doubtful: `mineshaft` (Glacite Mineshafts). SkyHanni uses it as the mode; Skyblocker's `Location`
says it "might not exist according to the API". Cold, Mineshafts, corpse profit, the scrap tracker,
gem profit, Flowstate and deployables depend on it. Playtest step: enter a Glacite Mineshaft and
run `/sbu status` to read the mode.

## 4. Results

- `./gradlew build` (full, with platform, Java 25): **green** at the last commit.
- `:platform:runClientGameTest`: one run, **stopped early** at the lead's request (Marc recording;
  no game windows until further notice). Up to the stop, every existing check that ran passed, and
  of the new ones these passed live in the game window: slot lock key on the hotbar (locks), drop key
  kept by a locked slot, click kept by a locked slot, lock key over a menu slot (unlocks, menu stays
  open), command key sends `pets` once and nothing with a screen open, wiki key opens the link prompt,
  chat calculator (`=12*3` -> `36`, nothing sent), sign calculator (`12*3` -> `36`), chat copy by
  right click.
- The menu search checks **failed** in that run: Ctrl+F did nothing, because Fabric's test input
  builds every key event with modifier bits 0 (`TestInputImpl.pressOrReleaseKey`), so Ctrl is never
  down. Rewritten to focus with a click on the box (new `MenuExtras.searchBox()` accessor) and to
  check the box is drawn first. **Written, not run yet.** The rest of the full game test after the
  stop point (the tour onwards, chat, NPC dialogue, looks, motion, tooltips) did not run this time.

