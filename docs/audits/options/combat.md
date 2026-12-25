# Options: combat, Slayer, Crimson Isle, Kuudra (2026-12-25)

Every option of the rivals in this area was read next to our code and sorted by hand: ours does it, build it,
a whole new feature, or not useful. Nothing here was checked on the live server.

| Rival | Read | Options, about |
| --- | --- | --- |
| SkyHanni | config `combat`, `slayer`, `crimsonisle`, `itemability`, `markedplayer` | 340 |
| Odin | modules outside dungeons: Kuudra, boss, render, skyblock | 100 |
| Skyblocker | Slayers, Crimson Isle, teleport overlay and combat HUD options | 60 |
| Skysoft | combat | 41 |

About half of each list is position, colour, line width, prefix and sound pickers, which the editor, the looks
and `/sbu rule` cover once for everything.

## Built

- **Tier V Wolf:** built here too, then dropped for `combat.packmaster` from issue 34, which does more. The line to your
  boss follows it into the possessed wolf.
- **Shield colours:** the box of a Blaze boss and its demons takes the colour of the Hellion Shield.
- **Lines to your boss and your miniboss,** off by default. Theirs shine through walls, ours stop at blocks.
- **Rare bosses outlined** on their own island without typing a name, on by default.
- **Time after every kill** on by default, now with the time of the whole quest.
- **RNG Meter chat line hidden** once a drop is chosen, because the card shows it. On by default.
- **Name and price of valuable drops on the ground** during a quest, on by default from 50,000 coins.
- **Damage numbers hidden** in your boss fights, or always.
- **Names of unhurt ordinary mobs hidden** during the fight. This was blocked by Mob type names, which now yields.
- **Short teleport preview** (Aspect of the End, Wither Impact, Sinseeker, Leech), off by default.
- **Smaller ones:** cocoons for the quest only, a line when a tagged player leaves, summon tags hidden,
  smooth teleport knows the third Leech.

Defaults changed: `slayer_best.every_kill` is on. Estimates under a second stay silent.

## Open

| What | Rival | Why not now |
| --- | --- | --- |
| Hide spawn puffs | SkyHanni | Particle packets carry no owner and a mob's death has no position in our api |
| ~~Hide fireballs near a Demonlord~~ | SkyHanni | Built: [Clear view of your boss](../../combat-fishing.md#clear-view-of-your-boss-combatslayer_focus) fades or leaves them out |
| ~~Warn when no RNG drop is chosen~~ | SkyHanni | Built: "No RNG drop selected", one line after a boss, only once a menu proved it |
| Block the profile viewer in Kuudra | SkyHanni | Needs a guard on clicking players, a change to the click hook. A note without one comes too late: the menu is open by then |
| Diagonal walls in the short teleport preview | Skyblocker | Their rule is a guess that depends on direction. Needs landings from a recording |
| ~~Warn before Twinclaws by a chosen delay~~ | SkyHanni | Built: `combat.vampire.twinclaws_cue_seconds`, a second message at that moment |

## Not taken

- **Against the rules or our own:** marks through walls, automatic party chat (Fresh Tools, mana, requeue,
  Ragnarock), server position box for Etherwarp.
- **Leftovers:** Enderman teleport hiding (the server moves them now), swing on abilities.
- **Covered better elsewhere:** Slayer boss bar (the card), flashing screen (small line and rules),
  deployable type list (our card shows the best one), Bestiary in Roman numerals.
- **Other teams in this round:** fading and fog in Slayer fights, Zealot outlines, Kuudra mana and supply times.
