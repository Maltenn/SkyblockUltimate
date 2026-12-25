# Sweep 7c: Bazaar tax, Accessory Power, launcher offline play, data rights of banned players

Read: a112c4003, 7f76e7d91, PR 1448, PR 1449.

| Where | What was wrong | Now |
| --- | --- | --- |
| `BazaarTaxReader` | After a profile switch the new profile's id comes seconds late. A Bazaar page read before it was thrown away, and the new profile got its older rate or the setting | The reading goes to the profile whose id comes next |
| `TuningCard`, setting `items.accessories.alert_per_mp` | Two texts still said MP after the rename | AP |
| Launcher, `auth::restore` | The saved player now shows at once, so Sign out can be pressed while Microsoft is still being asked. The late answer signed the player in again and saved the token again | An answer for a sign-in that is gone or replaced is dropped; the same for Play |
| Launcher, saved profile | Microsoft says the account has no licence any more (Game Pass ended): the launcher kept showing it as signed in, without a Sign in button, and it could still start the game offline | The saved profile goes. A broken answer or no internet does not remove it |
| Launcher, licence request | `requestId` was a random text. Other launchers send a UUID; if Mojang ever checks it, every owner would be locked out | A UUID. A precaution, not a fault seen |

The app side of the launcher fixes (`launcher/app/src/main.rs`) is compiled but has no test of its own; the rules behind it are tested in `core`.

## Checked, nothing to fix

- Tax: every consumer (selling prices, flips, craft cost, recipe book, NPC and chocolate shops, accessories, coupons, Garden shops) takes it
  off once. NPC and auction prices are not taxed. "Before tax" cards say so. The setting keeps its id, so saved choices hold.
- Rename: value, trigger, widget and setting ids are unchanged; patterns read both names.
- Backend: the uuid comes from Mojang only, a nonce counts once, a ban gives no session, the marker keeps the ban after a delete, a delete that
  failed can be repeated, limits count per address and per account, a shadow flag never shows.

## Needs a live check or a decision

- Flipper I takes 1.125 %, but the page is said to show 1.1 %. We use what the page shows. Compare one sale with the coins paid.
- The flip ledger's own saved rate is not taken over by the shared tax: until the next Bazaar page the setting counts (1.25 % by default).
- Sign in with a real Game Pass account, and once after it has ended.
