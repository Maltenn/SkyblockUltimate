# Skyblock Ultimate

One all-in-one client mod for Hypixel SkyBlock, for Fabric on Minecraft 26.4: HUD, trackers,
item prices, slayer, fishing, garden, dungeons, mining, chat clean-up and a full visual overhaul,
built to be better than the mods that came before it.

**Status: in development, not released yet.** Most features still need checking against the live
server. Test builds are pre-releases on the Releases page; use them at your own risk.

## Build

Needs JDK 25.

```sh
./gradlew build                  # everything, with tests
./gradlew :platform:runClient    # start the game in development
```

The mod jar is in `platform/build/libs/`. Put it in a 26.4 Fabric instance with Fabric API and the
Hypixel Mod API mod.

## Find your way

- [CLAUDE.md](CLAUDE.md): how the project is laid out and the working rules (people and AI
  assistants both read it first)
- [docs/architecture.md](docs/architecture.md): the design of the mod
- [docs/](docs/): research, decisions, game knowledge and plans
- Issues: the to-do list and ideas

## License

LGPL-3.0-or-later ([COPYING.LESSER](COPYING.LESSER), [COPYING](COPYING)). Add-ons that use only
the public API may use any license: [LICENSE-ADDONS.md](LICENSE-ADDONS.md). Bundled fonts are
under the SIL Open Font License (see the `ofl.txt` next to each font).

Not affiliated with or endorsed by Hypixel or Mojang.
