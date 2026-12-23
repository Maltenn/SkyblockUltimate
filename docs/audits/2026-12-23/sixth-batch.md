# Sixth pass: the 18:43 batch and Smart skip

Read whole: PR 1098 (`combat.sacrifice`, `social.real_players`, `world.block_outline`, `items.head_size`, with their api, core
registries, hooks, mixins, unit and game tests), the Smart skip part of PR 1103 (`UnseenWork`, `SolidBox`, `ScreenGrid`, `BackFaces`,
`ModelTexture`, their mixins, `CrowdFrames`, `CrowdGameTest`) and PR 1070 (benchmark and numbers). Checked against the bytecode of 26.4.

| Where | What was wrong | Now |
| --- | --- | --- |
| `social.real_players` (on by default) | Every real player who joined the lobby while the Social Interactions screen was open built the whole list again. In 26.4 that scrolls it back to the top, so in a busy Hub the list could not be scrolled. | A join goes the game's own way: one row at the end. The list is built again only when the newcomer replaces a shown alias. `SocialProfilesTest`, and a new check in the social game test. |
| Smart skip, far sides of models (on by default) | The far sides were left out from 0.3 blocks. The game cuts off everything nearer than 0.05 blocks straight ahead, which in the screen's corners is up to 0.77 blocks with a wide field of view that speed widens further (90 or more, times 1.5). There a mob right at the camera could be seen through instead of showing its inside. | The distance follows the field of view and the window's shape (`ScreenGrid.reach`); at normal settings it stays 0.3. `SolidBoxTest`. |
| Crowd benchmark | A graphics card that reports no times gave "NaN, clear: 15 of 15 pairs lower"; an unchanged pair counted as lower. | Only pairs that differ count, so this says "unclear". |

## Checked, nothing to fix

- **Smart skip:** the poses are relative to the camera, so third person and spectating work the same. Scaled, turned and
  mirrored boxes are covered by a random test; flat ones are built whole. Half-visible players, improved transparency, textures
  with holes, glints, menus and the own hand are not touched. A glowing outline has the same shape from the near sides. Boxes
  another mod changed are built whole. A failure switches it off for the session.
- **`ScreenGrid` does not know about view bobbing.** The bob also tilts the view, so edges are then rarely exactly straight. At worst a
  line one pixel wide for one frame while walking.
- **Head size:** the pose is restored in a `finally`; an error draws the game's icon and turns the feature off for the session. Ghost
  slots, counts and marks keep their size.
- **Block outline:** cancels the game's outline only after its own was handed over; an error or no target leaves the game alone.
- **Mixins:** the new injections are optional, and the game draws or lists as usual when one is missing. If the new field in
  `SocialPlayersMixin` is ever renamed, that whole mixin is left out and the screen is vanilla.
- **Draconic Altar:** patterns match SkyHanni's `DraconicSacrificeTracker.kt` examples; lines about other players are ignored. Totals are per
  profile and survive a warp and a restart; the card and the five-second bonus window end with a warp, as intended.
- **PR 1070 numbers:** every percentage was recalculated from its table and fits. Its frame loop was replaced by PR 1103's.

## Needs a live check or a decision

- Draconic Altar: that bonus lines follow the sacrifice within five seconds, and names with stars or reforges (they stay unpriced).
- Social screen: which UUID versions Hypixel gives NPCs and nicked players (already in docs/social.md).
- The game tests were compiled, not run, in this pass: run `:platform:runClientGameTest` (social) and `-PsbuCrowd=pictures`.
