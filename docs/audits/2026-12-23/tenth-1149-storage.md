# Tenth pass: PR 1149, storage browser and menu search

Scope: `items.storage`, `/sbu storage`, the shared page memory (`StorageStore`), `items.storage_preview`, the menu search
(`MenuSearch`, `ItemSearch`, `SearchText`, `MenuSearchState`), and what the PR changed in `MenuValue`, `Museum`, `ClientMenus`,
`ClientMenuHost`, `MenuExtras` and `ElementLayout`.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `MenuExtras` (platform) | Pressing a page button, a tab or the search box with a stack on the cursor threw that stack on the ground. Carried clicks on command parts were passed to the menu, and 26.4 throws on the **release**, so even a press we did take still threw. Older than this PR, but page buttons beside an open page invite exactly this. | A card beside the menu lets no click through while something is carried, and the release of a press we took is taken too (`TakenPress`). |
| `StorageStore`, `StorageLayout` | An empty or locked slot shown by something other than a glass pane ("Locked Backpack Slot 5", gray dye) counted as a page: a button for it, and "N pages never opened" for good. | Only an icon named as a page counts as one. Gray dye is a placeholder like the panes (Skysoft `StorageOverlayItems.kt`; the locked name also in Skyblocker `AbstractContainerScreenMixin`). |
| `MenuSearchState` | With "keep the words" at 0 seconds, the words `/sbu storage` hands to the page it opens were gone before the page arrived. | Handed words wait up to 5 seconds for their menu. |

## Checked, nothing to fix

- **Saved storage:** same tracker and labels as before. v1 and v2 pages still load and are written as v3 when they next change.
  A damaged page is dropped alone, a damaged `visits` label costs only ages. Pages are per profile.
- **Alpha:** the same profile on Alpha has its own pages and leaves the main ones alone (new test).
- **Size:** a tooltip is cut at 80 lines or 6,000 characters, a page is refused above 1 MiB unpacked. The recorded Jumbo Backpacks
  pack to 1.4 and 4.8 kB, so 27 pages stay well under 300 kB in the profile's file.
- **Clicks:** a page button, a found item and a slot in `/sbu storage` each send one command per left press, through the shared
  sender with its minimum gap. Nothing is sent by a timer, a warp or a render. No command in the Rift.
- **Search:** empty words, colour codes, initials, levels in digits and Roman, `-word`, prices without a value.
- **Other readers:** net worth and the storage values leave Rift Storage out, as before. Only net worth reads `StorageStock`; Museum
  reads the shared memory without changing it.
- **`ElementLayout`:** the flat fill only applies to a full bar whose fill and track are the same colour, and never to the accent.

## Needs a live check or a decision

- **The carried stack** needs a try in the game: pick up a stack in a backpack, press a page button beside it, the stack must stay
  on the cursor. Only the press and release rule has a unit test.
- **Clicks on a plain card while carrying** no longer throw the stack either. Click elsewhere beside the menu to throw.
- **Which item shows a locked backpack slot** is in no recording. The fix goes by its name, so it holds either way.
- **`/sbu storage` with more than 48 letters:** the box shows the first 48, the results use all of them.
- **`/sbu storage` while a server menu is open** (possible from a key) does nothing and says nothing.
- **Museum "owned first"** now also counts items in Rift Storage as owned.
