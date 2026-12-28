# Dungeon bosses: what to do in each phase

Researched on 2026-12-24 for the [boss phases](../dungeons.md#boss-phases-dungeonsboss_guide) on the Next card. **Nothing here was
checked in a live run by us.** Who does what on Floor VII up to the core is in [dungeon-speedrun-roles.md](dungeon-speedrun-roles.md);
the questions for Lucas (#1365) stay open and none of them is answered here.

## What the card says

"Wait" is the time from the line until the boss can be hit. The times are the ones SkyHanni counts down on its damage
indicator (`MobFinder.kt`, commit 38124de), except Thorn's, which is the wiki's. Since 0.27.2 (October 2026) bosses talk for a shorter
time when everyone in the party has cleared the floor; these are
the long ones, so the card says "within". How much shorter the talks are needs a recording.

| Floor | Starts on | Wait | Normal | Master |
| --- | --- | --- | --- | --- |
| 1 | `Gratz for making it this far` | 11.25 s | Kill Bonzo. He comes back once | same |
| 1 | `Oh I'm dead!` | 4.2 s | Kill him again. Pillars stop his balloons | same |
| 2 | `ARISE, MY CREATIONS!` | 3.5 s | Priest first: he heals the others | Two of each: both Priests first |
| 2 | `Don't get too excited though.` | 6.3 s | Priest first, then Scarf | Nothing hurts Scarf until 4 undead are dead |
| 3 | `I was burdened with terrible news` | 15.4 s | All four guardians within 10 s, else they revive at 80% | within 7 s, revive at 90% |
| 3 | `You found my Guardians' one weakness?` | 10.3 s | Kill the Professor, to 25% health | same |
| 3 | `I see. You have forced me` | 10.5 s | Again, as a guardian. The room floods if it takes long | same |
| 4 | `Welcome Adventurers! I am Thorn` | 15 s | 25 animals, then the Spirit Bear, its bow, one shot. 4 hits | 30 animals, 6 hits |
| 5 | | | [Livid](../dungeons.md#livid-dungeonslivid-473) has its own card and step | same |
| 6 | `So you made it all the way here` | none | Kill Terracottas: the phase lasts 2 minutes, each kill takes 1 s off | same |
| 6 | `ENOUGH!` | 7.8 s | Kill the four giants | Mutant giants, 600M each. They come back with Sadan |
| 6 | `You did it. I understand now` | 11.5 s | While he comes a hole is open: falling in kills you and every Tank. Then kill Sadan | same, with the giants |
| 7 | `The Core entrance is opening!` | none | Kill Goldor in the core | same |
| 7 | `You went further than any human before` | none | The Mage hits Necron first and draws him. At 80% and 5% he charges in the middle: damage makes the blast smaller | same, then the dragons |

Necron drops 3 s after `I'm afraid, your journey ends now` (OdinLegacy `TickTimers.kt`, 60 ticks), so the ultimate hint waits for that. How long he talks
before that line is in no source.

The words in chat come from SkyHanni (`MobFinder.kt`), Skyblocker (`DungeonSplitsWidget.java`) and Odin (`SplitsManager.kt`),
which read them live. Giants fall 0.9 s apart, so the last one can be hit about 2.7 s after the first.

## By class

Only where a source names the class. Everything else shows the general line.

| Fight | Healer | Mage | Berserk | Archer | Tank |
| --- | --- | --- | --- | --- | --- |
| M4 | Stun Thorn (Tribal Spear, Bonemerang) | Kill the bears | Decoys, kill the bats | Kill the animals | Middle, animals and the bow |
| M6 Terracottas | | First Gyrokinetic Wand | | | |
| M6 giants | Wish (only as the hint below) | | | | Castle of Stone |
| M6 Sadan | | Hold him with the Gyrokinetic Wand | | | |

Source: the wiki's Master Mode guide. An older guide (2021) shares M4 and M6 differently: Berserks stun Thorn, the Tank uses the
first wand. For M5 the wiki describes two different tactics, so we name no jobs there.

**Ultimates.** The game writes `Ragnarok is ready to use! Press DROP to activate it!`, and the same for Rapid Fire,
Castle of Stone and Thunderstorm (SkyHanni `DungeonChatFilter.kt`). The Dungeoneering menu calls Rapid Fire Machine Gun Bow, so both names count. No mod we read has the Healer's line, so Wish is a guess
until it is recorded. No line says that one was used. The card therefore names it once per ready line, for six seconds, when it fits:

- Wish: a teammate at 25% or less, or two who are low. Players advise it when somebody is in the red or several are hurt (2023).
- Castle of Stone: a teammate is low in the boss fight.
- Rapid Fire, Ragnarok, Thunderstorm: a boss can be hit (on F7 only from Goldor in the core on). Thunderstorm also for the Terracottas, because it hits an area.

## Where sources disagree

- **Scarf, second phase:** the wiki says the Priest first. A forum guide (2022) says to ignore the undead and hit Scarf.
- **M2 order:** Priests, then Warriors (2021); a solo player kills the Warriors first (2022).
- **Spirit Bear:** 25 and 30 kills on the wiki and in Odin. The number 50 is only in old guides.
- **Terracottas:** the wiki lets them come back after 10 s, Odin counts 15 s and 12 s in Master Mode. Our timer keeps Odin's.
- **Guardians:** NamuWiki has about 6 s on F3, the wiki 10 s.

## Not done, and why

- **Sadan's meter as a countdown.** 120 s less one per kill could be worked out from the flower pots, but nobody says when the
  meter starts after his greeting. Our timer keeps learning from the player's own runs.
- **When a Priest is dead**, Scarf's 4 undead, giants left, Necron at 80%: no reference shows a name tag or line for them that we could trust.
- **Reviving:** no source says what a Healer has to do for a dead teammate, so nothing is said.
- **Digging into the wall for a faster Necron** ("instamid"), in the wiki's guide: a trick with the arena, not ours to teach.

## Sources

- Minecraft Wiki, read as stored between 2026-12-23 and 2026-12-24:
  [Bonzo](https://hypixelskyblock.minecraft.wiki/w/Bonzo), [Scarf](https://hypixelskyblock.minecraft.wiki/w/Scarf),
  [The Professor](https://hypixelskyblock.minecraft.wiki/w/The_Professor), [Thorn](https://hypixelskyblock.minecraft.wiki/w/Thorn),
  [Livid](https://hypixelskyblock.minecraft.wiki/w/Livid), [Sadan](https://hypixelskyblock.minecraft.wiki/w/Sadan),
  [Necron](https://hypixelskyblock.minecraft.wiki/w/Necron), [F7 guide](https://hypixelskyblock.minecraft.wiki/w/Adg),
  [Master Mode guide](https://hypixelskyblock.minecraft.wiki/w/Tutorial:Master_Mode_Guide) (last edited 2026-11-22).
- [NamuWiki, dungeon bosses](https://en.namu.wiki/w/%ED%95%98%EC%9D%B4%ED%94%BD%EC%85%80/SkyBlock/The%20Catacombs/%EB%8D%98%EC%A0%84%20%EB%B3%B4%EC%8A%A4) (2026-10-30).
- Older guides: [all floors](https://hypixel.net/threads/extreme-effort-full-dungeons-guide-entrance-f7.4777276/) (2022-01, edited 2023-01),
  [solo M1 to M6](https://hypixel.net/threads/solo-m1-m6-guide.5220745/) (2022-12-31), [healer](https://hypixel.net/threads/healer-guide.5297057/) (2023-03),
  [Master Mode](https://www.sirknightj.com/blog/2021/10/11/master-mode-guide-hypixel-skyblock/) (2021-10).
- Mods in source, 2026-12-24: SkyHanni 38124de, Skyblocker a82a6ab, Odin 925f086. We found no line there that tells the player what to do in a phase.
