# Guided recording: install, walk through every menu, send it back

The mod reads SkyBlock from the sidebar, tab list, chat and menus. Every text pattern it relies on
must be seen once on the live server before we mark it **verified**. `/sbu record` captures what
the game shows while you play, and the `/sbu guide` checklist tells you what is still missing and
where to find it. One careful session (about an hour) covers almost everything. Issue #48.

**Testing features and giving feedback by voice?** Use the guided playtest instead
([playtest.md](playtest.md), `/sbu playtest`): it runs this recording for you and adds a step-by-step
route through every feature with spoken notes.

## 1. Install the test build (10 minutes, once)

1. Get the newest **test build** from GitHub releases:
   <https://github.com/Maltenn/SkyblockUltimate/releases> (a pre-release named `test-…`; download
   the `skyblockultimate-test-….jar`). New ones are announced in Discord `#activity`.
2. In **Prism Launcher**: Add Instance > Minecraft **26.4** > Mod loader **Fabric** (0.20.1 or newer).
3. Right-click the instance > Folder > open `minecraft/mods` (create `mods` if missing) and put in:
   - the `skyblockultimate-test-….jar`
   - **Fabric API** `0.169.4+26.4` (Modrinth: "Fabric API", the 26.4 file)
   - **Hypixel Mod API** `1.0.3+build.1+mc26.1` (Modrinth: "Hypixel Mod API")
4. Start the instance, log in, join `mc.hypixel.net`. Type `/sbu status`: it should answer with a few
   lines (hooks, data, location). If it does not, post a screenshot in `#dev-chat`.

Updating later: swap the old `skyblockultimate-test-….jar` for the new one. Your checklist progress
stays (it is saved in `config/skyblockultimate/recording_guide.json`).

## 2. Record (about an hour, can be split)

1. Go to SkyBlock (your own island or the Hub). Run **`/sbu record start`**.
2. The **checklist panel** appears top left: each line is something not yet captured, with a hint
   where to find it. Lines tick off by themselves with a chat message when the recording sees them.
   `/sbu guide list` prints the whole list in chat. Move the panel with `/sbu hud` if it is in the way.
3. Work through it. Open a menu and **stay a second** so the contents load; hover is not needed.
   **What a prompt wants, one by one, and which ones can never tick: [recording-prompts.md](recording-prompts.md).**
   The following route includes already verified examples. Only repeat a step when the panel requests it.

   | Where | What to do |
   | --- | --- |
   | Hub | `/ah` then Auctions Browser; Elizabeth's Community Shop; the Hub Selector; Maddox in the tavern (Slayer menu, then an RNG Meter); Museum: Curator > Your Museum; an Enchanting Table; an Anvil; Collections > Crafted Minions |
   | Anywhere | `/wardrobe`, `/accessories`, `/equipment`, `/pets`; right-click one of your minions; any confirmation screen (e.g. buying something that asks to confirm) |
   | Garden | stand in it (Brass and plot lines in the sidebar); Composter > Composter Upgrades |
   | The Rift | enter it (Motes in the sidebar) |
   | Dungeon Hub | open the Party Finder board; Croesus if you have a finished run |
   | The Park | Go to Melody’s Plateau, talk to Melody and start a harp song |
   | Equipment | Open Armor Sets and Loadouts from the wardrobe, then Equipment Sets. Use your Abiphone item if you have one |
   | Other islands | visit each island you can reach: Park, Mines, Crimson Isle, Garden, Jerry's Workshop when it is open (North Stars) |
   | NPCs and bosses | stand near the ones a quest shows for a few seconds; the recording notes their look for the quest menus ([skins.md](../progression/skins.md)) |
   | Chat | do the everyday things: sell to an NPC, pick up a drop, level a skill, start or finish a slayer quest; the checklist names the chat lines it still wants |

   Earn skill XP (for example, by mining) while recording to capture a skill gain on the action bar.
   Ironman appears as ♲ in the scoreboard title. Ignore old area-icon prompts in older builds.
   Lines marked **"if you can"** depend on your profile (Ironman or Bingo, an Abiphone, a finished
   dungeon). Skip what you do not have; another profile can do them later.
4. **`/sbu record stop`** when done or for a break. Starting again later adds to the same checklist
   (each start writes a new file; send all of them).

The mod only watches. It never clicks, moves or sends a command for you, so this is safe under
Hypixel's rules.

## 3. Send it back

The files are in the instance folder: `minecraft/skyblockultimate/recordings/*.jsonl`.
**They contain other players' names** (tab list, chat), so never post one in a public channel or
commit it as is. Two ways, pick one:

- **With your assistant (preferred):** ask it to follow "Recordings" in
  [working-together.md](working-together.md). It scrubs the names, adds the scrubbed file to the
  tests, marks what it proves as verified and opens a pull request. The raw file never leaves your PC.
- **Without:** drop the raw `.jsonl` in `#dev-chat` (only developers see it) and say "recording for
  #48". Marc's assistant scrubs it and does the rest; delete the message afterwards.

Then `/sbu guide list` in game shows what is still open; the next test build drops everything your
recording verified from the list.
