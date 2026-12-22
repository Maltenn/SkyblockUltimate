# Fourth pass: Smart skip and the engine parts of #993 (2026-12-22)

Reviewed: Smart skip (#994, #1010) against the decompiled 26.4 game code, and the core, domain and platform parts of #993. The
game was not started.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `UnseenWork.drawsNothing` (Smart skip) | It took 64 blocks as the farthest a name is drawn. In 26.4 the server can set that distance for each entity, up to 512 blocks, and the same for the score below a name. The name of a bare invisible stand with a larger distance disappeared beyond 64 blocks. Not known whether Hypixel uses this. | The stand's own distances are read. Only named stands beyond 64 blocks cost the extra look. |
| `/sbu pause <minutes>` | Typing the same number again while paused answered "Paused for 30 min", but the old countdown ran on and features came back early. | The countdown starts over. |
| `SlotOverlayRegistry`, second corner | When two features mark the corner of one slot, the later one replaced the first. Only one feature does this today, so nobody has seen it. | The first answer stays, as for every other mark. |

The pause and corner tests were seen to fail without their fix. The name distance has a unit test for the rule, and a new stand in
the crowd game test (named, 75 blocks away, distance 128), which compiles but was not run.

## Checked, nothing to fix

**Smart skip**

- **Stands:** glowing, burning, equipment in any slot, spectators and teams that see invisible friends are drawn as
  usual. Hitboxes (F3+B) never showed invisible entities. Leashes do not apply to stands.
- **Item faces:** mirrored and flattened items are built whole. The camera is the origin in first and third person, and view bobbing,
  hurt tilt and nausea move it less than the margin. Plain and enchanted items use the same back-face rule. Glow outlines, the hand,
  menus and the inventory figure are not touched.
- **Blocks:** only the camera's own pass is limited, with 1.5 blocks to spare. Banners, open chests and hanging signs fit in that.
  Both sides of a sign are drawn; only lines without text are left out.
- **Name tags:** a renamed stand gets its new name in the same frame. Kept tags and widths are cleared every second and on a world
  change, with a cap of 2,048. After a font or resource reload a name can be off centre for up to one second.
- **Minecart search:** looked up again every tick, client side only.
- **Hooks:** each is optional and does nothing when another one is missing. All of it runs on the client thread. An error in the stand
  or item rules turns Smart skip off for the session.

**#993**

- Feature commands: our own words win, a mistyped word after one of them is not taken as a feature command, a word is free again when
  its feature stops, and errors are reported to the feature.
- Moving bars, mark refresh and the hotbar marks. Gem slot costs: unreadable costs stay unknown instead of cheap.
- Heartbeats: order with chat, double packets, a reset on each connection, recording format, and nothing thrown into the packet handler.
- Worn armor: one unreadable slot no longer affects the others.
- The pause countdown is not restarted by a warp (now tested).

## Needs a live check or a decision

- **Run `:platform:runClientGameTest -PsbuCrowd=stands`** for the far name, and `-PsbuSlots` for slot marks and commands.
- **Other mods' layers:** a mod that draws something of its own on a bare, nameless, invisible stand loses it. Already documented in
  performance.md. Shader packs were not tried.
- **Not in the crowd pictures yet:** third person, a spectator, view bobbing while walking, signs with text on the back, banners and chests at
  the edge of the view.
- **Hub, slayer and dungeon** with Smart skip on and off, as performance.md already asks.

## Not read in full

`SbuCommands`, `SkyblockUltimateClient`, `GameSession`, `FactCodec`, `StandardServices` and `ItemCatalog`: the changed parts and what is around them.
`CrowdCost`: not read.
