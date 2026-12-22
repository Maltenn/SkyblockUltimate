# Fourth pass: Share key, bestiary highlights, Bazaar depth, remembered pictures, 2026-12-22

Scope: PR 1012, the listed classes read whole, with most of their tests. Nothing was checked on the live server.

## Fixed

Each has a test that fails without the fix. The one for the Share key covers the press rule, not the real keyboard.

| Where | What was wrong | Now |
| --- | --- | --- |
| `world.diana_share`, `ShareBook` | A rare mob killed from more than 20 blocks away was never cleared: an empty spot only counts nearby. The card kept saying "Yours" and the Share key kept offering the dead mob until the next dig or warp. | Its death ends it at any distance. |
| `world.diana_share` | A mob out of sight stayed on the Share key without limit, at its last known point. | Offered while seen in the last minute, as for Vanquishers. `!inq` still fills the last point. |
| `ShareOfferKey` (platform) | A letter still held down when the server closed a menu could count as a press of the Share key, because the keyboard repeats it. With the card on screen that would have sent the line. Found by reading. | A key held from inside a screen counts only after it was let go (`PressOnce`). |
| `combat.bestiary` | The variant names read on a mob's page were forgotten at every warp. `/sbu bestiary Enderman` in the End, after reading the page in the Hub, left out Nest Enderman. | Kept until the game closes. |

## The Share key, checked step by step

- **One press, one message.** Only `ShareRegistry.press` reaches the sender, and only `ShareOfferKey` calls it. Several
  clicks in one tick and a held key are one press. A refused press is not queued.
- **Never by itself.** Features get a handle that can offer and withdraw. No rule, timer or event has a way to send.
- **Not stale.** An offer ends by time, on `ServerChanged` (coordinates), and when its feature stops. A warp or profile
  switch is a new connection, which stops every feature, so nothing crosses over; a new test shows it for Diana.
  A line that appeared less than 0.4 s ago is only shown at the first press.
- **Once per subject.** A sent mob or catch is not offered again on that server.
- **Not while typing.** With any screen open nothing is sent, now also right after it closes.
- **Known gap:** a kill time (20 s) is not tied to the server. That matters only if Hypixel ever changed server without a
  new connection.

## Checked, nothing to fix

- **Vanquisher, kill times, fishing:** offers end with a kill, after a minute unseen, 20 s and 60 s. Only your own, fully
  measured kill times are offered.
- **Highlights:** quoted whole names, prefixes, `/sbu highlight` beside picked mobs, marks after a click.
- **Ability areas:** disc and sphere, the counting radius, reset on a warp.
- **F7 timers:** 520, 55, 64 and 60 ticks and the lines they start on match Odin `TickTimers.kt`. Only the first charge
  line counts, edges never repeat after a clock correction.
- **Invincibility:** Phoenix length by level, cooldowns over a warp.
- **Bazaar fill:** which side fills which order, the switch between page and live book, the two-minute feed delay, an
  order missing from the book, zero rates, alerts after a warp.
- **Equipment:** tooltip saves, saves from before tooltips, damaged saves, profile switch, Rift set, one command per click.
- **Superpairs:** remembered pictures belong to the open menu only, and the final reveal is not learned.
- **Panels:** `PanelSpot`, `MenuPanelRegistry` parts, `SlotOverlayRegistry` pictures, `RoundMesh`.

## Needs a live check or a decision

- **Two Vanquishers:** your own one, alive but unseen for over a minute, hides a nearby one from the Share key for up to
  five minutes. Should the visible one win?
- **A dug mob never seen** (killed within its first moments) is offered as approximate for the set time, 60 s by default.
- **`!catch` after a profile switch** can still fill the last catch from the other profile for five minutes.
- **Bazaar weekly volume:** instant sells and buys are read from Hypixel's weekly numbers as the API doc comment
  assumes. Compare one product with the game.
