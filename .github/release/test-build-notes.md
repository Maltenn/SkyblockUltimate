Test build for recording live Hypixel data. Not a release: only for the team.

## Install (Prism Launcher)

1. Add Instance > Minecraft **26.4** > Mod loader **Fabric** (loader 0.20.1 or newer).
2. Put these in the instance's `mods` folder:
   - the `skyblockultimate-test-….jar` below
   - **Fabric API** `0.169.4+26.4` (Modrinth: Fabric API)
   - **Hypixel Mod API** `1.0.3+build.1+mc26.1` (Modrinth: Hypixel Mod API)
3. Start the game and join `mc.hypixel.net`. `/sbu status` should answer.

## Record

1. Go to SkyBlock, then run `/sbu record start`. The checklist panel appears top left and lists what
   is still missing, with a hint where to find each item. Items tick off by themselves.
2. Work through the list: walk between areas, open the menus it names, visit other islands. Items
   marked "if you can" depend on your profile; skip what you don't have. The mod never clicks or
   runs commands for you.
3. `/sbu record stop` when done (or to take a break: the progress is kept, start again later).
   `/sbu guide list` shows what is left.

## Send it back

The recording is in `.minecraft/skyblockultimate/recordings/` (in Prism: right-click the instance >
Folder). It contains player names, so **do not post it publicly**: put the `.jsonl` file in
**#dev-chat** (only developers see it) or send it to Marc directly. We scrub names before anything
is committed.

Details: `docs/game-state.md` ("Guided recording").
