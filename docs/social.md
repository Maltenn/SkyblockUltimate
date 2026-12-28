# Social

| Feature | Islands | What appears |
| --- | --- | --- |
| [Discord status](#discord-status-socialdiscord) (`social.discord`) | All SkyBlock islands | Two lines, a logo and an optional elapsed timer on Discord |
| [Real players only](#real-players-only-socialreal_players) (`social.real_players`) | All SkyBlock islands | Filtered Social Interactions list and All count |

## Real players only (`social.real_players`)

Press **P** on SkyBlock. The default filter removes tab filler, version 2 NPC profiles and duplicate
account names before vanilla search and sorting. Names allow 1–16 ASCII letters, digits or underscores.
A version 4 account wins over an unprotected alias. Other UUID versions alone are inconclusive.
The filter preserves local, muted and blocked profiles, signed chat participants, verifiable chat
and draft report targets even when their names collide. Minecraft still controls all social actions.

Players who join while the list is open are added at its end, as in vanilla, and the list stays where you scrolled.
Only an account that replaces its own alias builds the list again.

Switch off `social.real_players.enabled` to restore vanilla rows immediately. The optional hook
appears as **Social players** in `/sbu diagnostics`. No polling or network requests.
Live check pending in the Hub. Press P, compare the list and count with the switch off and on,
and verify which UUID versions Hypixel uses for plain-name NPCs and nicked accounts.

## Discord status (`social.discord`)

Off by default. Enable it in settings after [app setup](guides/marc-steps.md#7-discord-application-for-rich-presence-qol-discord).
The mod writes only to the local Discord desktop app over IPC. Discord can display that
activity publicly. Nothing goes to Hypixel. The advanced `app_id` override accepts digits only.

- `details` defaults to island and `state` to activity. Either can show island, activity, area,
  the item in hand, purse, bits, level, custom or none. Activity uses the first that fits: away, dungeon
  floor, slayer boss, the crop you farm with its milestone, the stacking enchantment in your hand with
  its count, then area. `away` (on) shows `Away for 7 min` after five minutes without moving, looking
  around or using an item, so somebody who fishes on one spot is not away. Without the publishing features those values are absent. Island names use Mod API modes.
- `custom_details` and `custom_state` use widget templates such as `{skyblock.purse:short} coins`.
  Hidden or missing inputs suppress a line. Treat your own text and chosen values as public.
- `privacy` defaults to `normal`. Server, party and player identifiers are excluded. Private islands
  and Gardens omit the raw area. `no_coins` hides purse, bits, bank, gems, coins and prices.
  `no_location` hides island, area, dungeon and slayer values. `streamer` shows only Playing SkyBlock.
- `skycrypt` (off) adds one button, `Open SkyCrypt`, to `https://sky.shiiyu.moe/stats/<your name>`. Everybody on Discord can
  then see your Minecraft name, and your coins and items on that page, whatever `no_coins` hides in the two lines
  (Marc, 2026-12-28). There is no button while streamer mode is on (`everyday.streamer_mode` or `privacy` on `streamer`),
  on the Alpha network, or without a valid account name. The switch never travels in a pack. **Discord does not show you
  your own button:** ask a friend or look from a second account. Discord allows two buttons of 32 characters each.
- `timer` defaults to `session`, retained across Discord restarts and gaps under ten minutes.
  `island` resets when the canonical island changes. `off` and streamer mode omit the timer.

Run `/sbu discord` for status or `/sbu discord retry` to reset retries. Diagnostics and
`social.discord_status` show the connection state. `social.discord_connected` is a Boolean.
Missing app IDs prevent connection. A refused ID waits for a retry or a new ID.

Observers rebuild changed choices. Every 20 ticks core renders cached templates and compares
the JSON. A dedicated daemon sends immediately on connect, then only the newest change at
15-second intervals or longer. Allow up to 15 seconds for privacy changes. Quiet retries wait
5, 10, 20, 40, 80 and then 120 seconds indefinitely. Leaving starts a 10-second grace before
clearing at the next allowed send. During idle periods the worker checks for a missing pipe
or a replaced socket every five seconds. If the OS hides that change, use `/sbu discord retry`. The pipe closes after 60 seconds away.

### Not verified yet

- Windows named pipe access through RandomAccessFile, sequential replies and shutdown within
  500 ms with a frozen Discord client.
- Linux and macOS socket discovery, including Flatpak and Snap on Linux.
- That Discord shows the SkyCrypt button to others for our application, and that the link opens the profile.
- Visible lines, logo, timer, updates within about 15 seconds and silent recovery on restart.
- Readability of `dungeon.floor` and `slayer.boss` and a flicker-free Hub lobby hop.

### Not done yet

Island artwork (needs pictures uploaded to the Discord application) and Flatpak diagnosis.
Invites and join or spectate secrets are deliberately omitted.
