# Sharing diagnostics

When something stops working, type `/sbu diagnostics`. Read the summary in chat and click
**Copy short** for Discord. Paste it in **#support** with what you tried and what you expected.
Only you choose where to paste it. The command works locally and never uploads anything.

| Command | What you get |
| --- | --- |
| `/sbu diagnostics` | Up to 12 lines in chat and buttons to copy either version |
| `/sbu diagnostics copy short` | A Discord code block of at most 1,900 characters. A final hint counts any omitted lines. |
| `/sbu diagnostics copy` | The full report with a UTC timestamp for a GitHub issue or a helper who needs more detail |
| `/sbu diagnostics retry` | Starts every failed feature again without restarting the game. The chat report shows it as a button when something failed. |
| `/sbu diagnostics search boulder` | All matches copied and up to 15 shown in chat. Search checks section names, keys and line text, ignoring case. |

### Reading the report

Start with **Summary**. It counts warning signs and names the first few. A clean summary
doesn't rule out a bug. Search for the feature or check the full report next.

- **Game settings** appears only when Minecraft's narrator is on while Narrator/Voice or Master Volume is 0:
  it then speaks every line unheard. It is a hint and never counts as a problem. We have not measured
  what it costs.
- **Features** shows `FAILED` when a feature stopped after errors. Look at the operation,
  exception type and last message. A clickable chat notice appears once per feature per
  session. A kill switch lists the affected versions and reason. `DISABLED` can also mean
  the user switched it off. `ENABLED` can mean it's waiting for the right island.
- **Hooks** flags missing hooks and hooks still unproven after a minute in SkyBlock.
  An unproven hook may simply be waiting for its first event.
- **Data** gives the release, origin, signature status and last check. Bundled data ships
  with the mod. A failed download can leave a good cached release active.
  **Patterns** lists confidence counts and effective overrides and disabled keys.
- **Settings** shows changes and temporary overrides. Check for playtest overrides.
  While paused, `sbu.pause.enabled` appears among the changed settings.
  **Location** helps spot an unknown island. **Session** includes dropped facts,
  uptime, recording and playtest state. **Recent problems** keeps the last 25 distinct
  problems, with a count and time of the latest occurrence.
- Compare Minecraft, Fabric Loader, Fabric API, Java and OS versions. The full report
  lists other mods and versions, including the Hypixel Mod API when installed.

### Privacy

The report masks your account name, UUID, home paths, typed server address, IP addresses
and credential-like strings. Free-text settings show character counts only. It uses
the Mod API's lobby or server label. It doesn't collect chat history, coordinates,
profile names, access tokens, screenshots or recording contents. Read the report before
posting, especially error messages and your mod list.

### Rules

`sbu.failed_features` is a Long count of failed features this session.
`sbu.feature_failed` fires when a feature stops with an error. Its fields are `feature`
(the feature ID) and `during` (the operation).

### Not verified yet

On a normal Fabric 26.4 client on Hypixel, check the actual Fabric API and Hypixel Mod API
versions, that the server label is a lobby or server name, and that the account name,
UUID and Windows user folder are absent. Check Windows clipboard copying and paste the
short form into Discord as one message.

### Not in this run

- Uploads, a settings button or attaching reports to recordings
- A retry command for failed features or per-event performance profiling
- Known conflicts. The list starts empty until real reports confirm a conflict.
