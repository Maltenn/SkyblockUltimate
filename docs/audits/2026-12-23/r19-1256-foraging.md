# Nineteenth pass: PR 1256, foraging, performance and render limits

The own-cost review of `features/foraging`, `features/performance` and `RenderLimitRegistry`. Every changed method was compared with
the old one. No fault found, so no code changed.

## Checked, nothing to fix

- **Old against new, run side by side** (throwaway tests, not kept): Sludge hiding over 180,000 reads with moving, hurt, starred, missing and
  aimed-at mobs and shared labels gave the same hidden ids every time. Hunting Box, Attribute Menu and fusion pages, forest perks, the
  saved box, honeyhives and the Sweep curve gave the same readings and the same saved text over random menus and visits.
- **Kept visible ids (`IdSet`):** compared in full, so any added or removed mob is seen. Settings and island changes still force a new rule. The dying
  and distance rules clear as before when the feature stops or the island changes.
- **Render limits:** an entry is skipped only when it equals "nothing limited" in every field, so keep-only rules still count. Merging with an
  empty rule gives the other rule unchanged. Closing a handle merges again.
- **Menu icons (`IconMemo`, `HotfIcons`, `TitleMatch`):** compared by slot, name and lore, and dropped when a pattern is corrected or switched off.
  All patterns each reader uses are listed. Matcher groups are taken before the same matcher reads again.
- **Views left open on a repaint:** Hunting Box and fusion views stay only when the page, the book and the age are the same. Prices (also a late
  Ironman reading), settings, sent shards and a profile switch each have their own refresh. Hover cards belong to one view.
- **Heart of the Forest:** each number, perk, price lesson, ability and balance counts as news. A reset or profile change empties the state, so the next
  repaint publishes again. The time of the balance is still saved with each repaint.
- **Saved text made once:** entries cannot change after they are made. Labels of another profile are used only when the whole text is equal.
- **Logs and Park quests:** a new visit or profile starts from a new baseline. Sacks have their own refresh. Snapshots hold slots 0 to 35 only.
- **Read later:** Invisibugs look at the same mobs when the first particle comes. The tree tag literal is dropped with a corrected pattern.
- **Distances and flights:** same formulas and same order of equal results.

## Needs a live check or a decision

Nothing new.

## Coverage

Read: all changed methods, the state and callers they depend on. Unchanged parts of Contest, Critters, the capsule features, Honeyhives and
Throwing Axe were read only around the changes. Cost was not measured, and the game was not started.
