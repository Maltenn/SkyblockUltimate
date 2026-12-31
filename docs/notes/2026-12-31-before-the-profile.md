# Before the profile id (2026-12-31)

- The `Profile ID:` line comes 3.4 seconds after a warp, the profile's name in the tab list after 0.7. The id a name had last is now taken
  at once (`ProfileState.memory`), so a menu opened right after a warp counts. The line still wins.
- A profile the mod never saw has no id for those 3.4 seconds. Tab list and sidebar have come by then and do not repeat themselves: a feature
  that keeps something of them per profile reads them again when `PROFILE_ID` comes.
- `ProfileOrderTest` in `bench` plays every arrival with the id first and with the id last and compares everything. A test about the time
  between name and id calls `game.forgetProfiles(true)` first.
- Measurements, what stays different and why: [before-the-profile.md](../audits/2026-12-31/before-the-profile.md).
