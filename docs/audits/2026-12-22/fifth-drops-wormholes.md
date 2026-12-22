# Fifth pass: Fire Sale, wormholes, tidy inventory, drop size, burrow faces (2026-12-22)

Review of PR 1079 only, by reading its merged code and unit tests, with Minecraft 26.4's own bytecode for the recipe book and
dropped items. The game was not started.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `FireSale` (`everyday.fire_sale`, `FireSaleBook`) | The start was only noticed when the stock came straight after the countdown. One tab update in between with a line we cannot read, or no line, lost it: no `fire_sale.started`, no "Fire Sale started". | The start is remembered until stock is shown or the sale expires. |
| `FireSale` (`FireSaleBook.expire`) | A countdown shown in seconds was forgotten one second after zero, so stock that reached the tab a little later was not seen as a start. | It is kept for at least a minute after zero. The card still goes at zero. |

Both only affect players who turned the start alert on (off by default) or made a rule on `fire_sale.started`. Both tests
fail without the fix. The seconds form of the countdown has no live proof yet; only hours have been recorded.

## Checked, nothing to fix

- **Tidy inventory:** off by default. Off, or outside SkyBlock, the next inventory opened is vanilla. The saved recipe book
  setting is never changed and no settings packet is sent, also when the switch changes while the screen is open. Only
  the player's own inventory is affected. If one of the hooks is missing, book and button both stay.
- **Dropped item size:** off by default. Off or outside SkyBlock the size is 100% from the next frame. Smallest is 50%, so nothing disappears.
  The scale applies inside the item's own pushed pose; name tag, hitbox and pickup are untouched.
- **Mixins:** the config is not required and all new hooks are optional. An error in a hook switches that hook off and
  leaves the vanilla look. `/sbu diagnostics` lists both.
- **Burrow faces:** only cells whose own ray reaches the block face are counted, so nothing hidden by blocks is shown. Patches
  do not show through walls. Only dying, visible mobs count, not armor stands. No division by zero.
- **Fire Sale across warps:** countdown, stock and "already told" survive a warp and are cleared when the feature is turned off.
- **Wormholes:** rings, card and timers go with the server; learned places are saved per profile and island. Nothing is
  announced after a warp. Particle signatures match SkyOcean (`WormholeAPI.kt`).

## Needs a live check or a decision

- Fire Sale: how the tab looks in the last hour and minute before a start.
- Fire Sale: a watched item is told once per game session until a new countdown is seen. If a second sale of the same item starts
  without its countdown ever being in the tab, there is no second alert.
- Wormholes: ring size and position are our estimates. If particles go on after the closing line, the ring could come back for a few seconds.

## Not covered

The two new game tests (`DropSizeGameTest`, `InventoryTidyGameTest`) and `SightGameTest` were neither run nor reviewed.
