# Sweep 09-everyday-b: `features/everyday`, classes G to P

Read whole: every class from `GiftBook` to `PromptState` and the `profile` package (viewer and net worth).

| Fault | Fix | Test |
| --- | --- | --- |
| **Profile icons.** `remember_minutes` (60) promises marks for players from earlier lobbies, but every warp emptied the memory. Party, guild and private lines lost their Ironman or Bingo mark until that player shared a lobby again. `chat.profile_mode_seen` also fired again for the same names. | The memory, the names already told and the count live as long as the game. The lobby itself starts empty. | `ProfileIconsTest.aWarpKeepsRememberedNamesButNotTheLobby` |
| **Party roster.** After a warp everyone who was not in the new lobby yet stood as "Member" instead of the name. | Known names stay for the game. | `PartyPanelTest.aWarpKeepsNamesAndIsNoNewParty` |
| **Party rules.** Every warp fired `party.joined` for each member and `party.leader_changed`. Someone who left during the warp was never told. | The first official answer is compared with the official roster from before the warp. | same test, and `aJoinLineRightAfterAWarpAddsOnlyThatPlayer` |
| **Hidden Jerry.** Without mayor data (Mayor panel off, or no election answer) the find in chat is the only proof that Jerry is around. A warp forgot it, so "Jerry ready" never came. | The proof stays until another mayor is named, as the doc says. | `HiddenJerryTest.aFindStillCallsReadyAfterAWarp` |
| **Magical Power rules.** `accessory.magical_power_changed` and `tuning_point_gained` stayed silent when a warp lay between two looks at the bag, which is nearly always the case when buying an accessory. | A profile read once in this game can be compared, also after a warp. | `MagicalPowerTest.aChangeAcrossAWarpIsStillAChange` |
| **Menu shortcuts.** With the side layout eight buttons show. `/sbu nav remove pets` (or any other edit) saved the full list of 14 less one, so six new buttons appeared. | Commands start from the buttons shown, as the editor does. | `PlayerListsTest.navCommandsStartFromTheButtonsShown` |

## Read without a fault

Great Spook, Griffin check, Hoppity collection, Hub Selector counts, HUD layer, In water, inventory cards, Island Beacon,
Jerry marker, SkyBlock Level bar state, Mayor panel, Markdown, pet panel, pickup log, ping, reward folding, channel marks,
profit lists, prompts, profile viewer and net worth.

## Only live Hypixel can settle

- **Gifts, "This gift is for ..., sorry!":** it takes back the newest use, as documented. If the line only means that you clicked
  someone else's gift, that is wrong. Place a gift, click another player's gift within two minutes and watch "Used".
- **Island Beacon on a visit:** can a guest open the Beacon menu? If so, the visited island's power would replace your own.
