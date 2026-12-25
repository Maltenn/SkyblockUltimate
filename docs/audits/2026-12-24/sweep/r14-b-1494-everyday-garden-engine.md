# Sweep r14-b: PR 1494, everyday, garden, engine and platform

Each test below failed on the old code and passes now.

| Severity | Fault | Fix | Test |
| --- | --- | --- | --- |
| Medium | With "Offer to invite whoever boops you" on: a friend boops, then invites you. One press joined them, and the same key then offered to invite that friend. A second press sent `/party invite` to the player whose party you were joining | An invite from the one who booped answers the boop | `whoeverInvitesAfterABoopNeedsNoInvite` |
| Low | With the 12 hour clock the to-do list said "at 5 PM", its edit field said "at 17", and typing "5 PM" or "17:00" was refused | The field shows the chosen clock. An hour is read as 17, 17:00, 5 PM or 5pm; anything else is still refused | `commands`, `todo` |
| Low | In `/sbu mute`, changing the level of a sound with a path (`pack:mob/growl`, possible in resource packs) saved the change but reported "Invalid sound id" | A game sound may hold a `/`, as Minecraft allows | `theNewLevelIsHeardAtOnce` |

## Read without a fault

- Invites and offers: one command per press, only for the card in view and after it could be read; a name from chat must be
  1 to 16 word characters twice over (pattern and registry); invite and boop are never offered together.
- To-dos: day 31 in short months, February, old saves without the new parts, the joined "Counts on" field, codes of ours,
  SkyHanni and NotEnoughUpdates.
- Chat words (old lines, files with spaces), narrator warning (once per start), portal owner, pest pace (breaks, warps, profile
  switch, paused trackers), contest flash (once per contest, only in the background), clock format and all its users, pictures page.
- Smooth cracks: optional hook, the 26.4 method has exactly one `BlockPos` to capture, a few comparisons per crack and frame,
  nothing sent or written; never behind the server's own crack.

## Left as it is

- A chat text that itself begins with `event:` cannot be typed in "Counts on": it is read as an event.
  `/sbu todo chat` still takes it.
- A boop from somebody else comes back on the card after you joined a party, for what is left of its 30 seconds. Useful when all may
  invite, refused by Hypixel otherwise.
- A sound that only a server's pack knows cannot be played by us: the level is saved, and a ping is heard instead.

## Only live Hypixel can settle

- Smooth cracks: mine ten blocks of one kind. The last crack must show about when the block goes, not long before.
- `/boop` from a friend with a rank, and one without: the card must name the right player.
