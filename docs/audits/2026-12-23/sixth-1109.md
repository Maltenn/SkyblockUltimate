# Sixth pass: PR 1109

Chat Markdown (#1088), route optimiser and check route (#1094), held item (#1095), smooth swap (#1096) and
screenshots to the clipboard (#1097). The code was read whole and the hooks compared with the bytecode of
Minecraft 26.4. All five are off by default or only run on a command.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Copy screenshots (`ScreenshotQueue`) | Running out of memory on a huge picture, or an error thrown by a native call, killed the worker without an answer. The game's own "Saved screenshot" line never showed, and neither did any later one until a restart, because the queue still counted as busy | Every failure answers "Not copied" and the next picture is tried as usual |
| Held item (`HeldItemHook`) | Swing speed and "Ignore Haste and Mining Fatigue" stopped in the middle of a swing when the server sent the same held item again. Vanilla keeps drawing in that case | The swing goes on while the item is equal, and ends when it is another item, count or lore |
| Chat Markdown (`ChatFilterHook`) | With the smooth font, bold sent every character our font lacks to Minecraft's Unicode font. Hypixel's private-use icons are not in it and would show as boxes | Private-use icons stay in the server's font, without the bold stroke. Other characters are as before |

Each has a test that fails without the fix. A test with 200,000 random odd messages was added for Markdown: no
error, nothing outside the message, only marks and backslashes ever disappear.

## Checked, nothing to fix

- **Smooth swap, clicks:** the hook only copies the stacks before and compares them after the game's own click,
  which runs once with the same arguments. The item guard runs first. An error in our part is caught and
  switches the effect off. Copying happens only for shift-clicks and hotbar swaps with the feature on.
- **Smooth swap, pictures:** a picture is replaced only while the slot holds exactly the predicted item and
  count, so a refused click falls back to vanilla on the next frame: nothing lost or drawn twice. Drag previews
  are other stacks and stay vanilla. A merge draws the old count in place and moves only the rest. Closing the
  screen, another screen, leaving SkyBlock, a changed setting or a restart of the feature clears all moves.
  Tooltip, hover and cursor stack are not touched.
- **Markdown and the stored line:** the game keeps the original message as the parent of each row (checked in the
  bytecode), so message copy, chat history, tabs, folds and repeats see the marks. Links and clickable marks stay
  literal. Spoiler hover uses the text after streamer masks. Each kind of mark can be open only once, so nesting is
  at most seven deep and the cost grows with the length of the line; lines over 2,000 characters are skipped.
- **Clipboard on Windows:** the memory is freed on every failure and handed over only after Windows took it; the
  clipboard is always closed; the helper window lives only during the call, on the worker thread. Sizes fit a
  signed 32-bit number or the copy fails. A busy clipboard gets three more tries. Nothing leaves the PC and no path
  or error text reaches chat. The game's own line is passed on exactly once.
- **Held item:** off means the game's values untouched. The hand has one pose push and one pop, both the game's; the
  pose is changed only after every step that could fail. Maps and empty hands stay vanilla. No swing, packet or
  player state is changed.
- **Routes:** the first stop stays, every stop is kept once, colours move along, a copy saves in one step or not at
  all, work is capped, original and selection stay. Names cannot collide with a saved group.

## Needs a live check or a decision

- **Whether Hypixel makes the message part of a player line clickable.** If it does, marks stay literal there by
  design. The recordings have no player lines (scrubbed), so this is unproven.
- **The Windows and macOS clipboard calls have never run in a test**: read only, on Linux. Playtest step
  `copy_screenshots`. Windows' own clipboard history and cloud sync, if the player has them on, may see
  the picture like any other copy.
- With no route chosen, the nearest one starts by itself. After `optimize`, original and copy tie at every stop and
  the copy ("... short") wins on the next visit. Probably what the player wants; `/sbu route use <name>` fixes it.
- "Not copied" also shows for an older picture when F2 is pressed twice quickly (documented).
- The client game tests for these features were read, not run.
