# Review of what merged after #1590 (2026-12-30)

`git log --first-parent 451782f7..d048568d`, without docs, #1625 and #1641. Read as diffs with the code around them,
looking for state lost or kept wrongly over a warp or profile, wrong numbers for Ironman or a player without data,
features that break when another is off, and game rules. Nothing here was played live.

## Fixed

Each has a test that failed before the fix.

| Where | What the player saw | Test |
| --- | --- | --- |
| `CommissionRoute` (mining) | After another guide had drawn the line once, the commission route kept working out its way at the short pace for the rest of the visit. Nothing looked wrong, it only cost time. | `CommissionRouteTest.theRouteRestsAfterAnotherGuide` |
| `ItemProtection` (items) | Somebody who lowered `min_value` was still not asked before an NPC sale that lost that much: the sale guard only looked at its own, higher limit. | `ItemsTest.aLowerLimitAlsoGuardsSales` |
| `Equipment` (items) | The sum under the equipment said "All four" when only two or three pieces had a price. It now says "2 pieces", and nothing for one. | `EquipmentTest.piecesShowWhatTheyAreWorth` |
| `RareRewards` (dungeons) | On Ironman, Stranded and Bingo a teammate's Necron's Handle and other great drops were weighed by the NPC price, so the chat line would be hidden for any such item a shop buys. Those profiles now use the list of great drops alone. Which of them have an NPC price in Hypixel's list was not checked. | `RareRewardsTest.greatDropsOfOthersStayNewsOnIronman` |

## Read, nothing wrong found

#1593, #1596, #1598, #1599, #1601, #1604, #1606, #1609, #1611, #1615, #1617, #1619, #1620, #1624, #1627, #1628, #1629,
#1631, #1634, #1635, #1640, #1645, #1647, #1648, #1651, #1653, #1654, #1655, #1656, #1667, #1671, #1675, #1676, #1677, #1682.

Only in part, so a fault can still sit there (#1599, #1601, #1613 and #1623 were read on 2026-12-31, [round 5](r2-left.md)):

- #1606: card places and the HUD runtime skimmed. #1593 without `SprintKeyHost`. #1596 without the light shader hook.
- #1611 and #1620 without the end of `GroundDots` and the marker categories. #1682 without the drawing of `RankedScreen`.
- #1599 and #1601: selected features, not every one. #1615, #1629 and #1675: the capture host and file, not every hook.
- #1613 (symbols): the table, the elements and most of the features. #1623 (motion): the features and the moment's stages,
  not the drawing code in `platform`.
- Not reviewed: #1602, #1632, #1637, #1642, #1646 (no main Java code in the diffs looked at).

## Still open

Some of these were fixed the same day: [r2-left](r2-left.md).

Small, seen in the code and not proven with a test:

- `VeinStock` checks one empty place near the player per look, so of two emptied veins side by side the second goes a look later.
- `ListingPrice` can suggest the price of a single overpriced listing while its own estimate is only partial.
- Turning the Sprint feature off sets Minecraft's option to Hold, also for somebody who had Toggle before our mod.
- Accessory Power page on Ironman: "You have everything for it" does not count the coins a shop trade costs as well.
- A player with a nick may have their own rare dungeon reward taken for somebody else's: the game knows only the account name.
