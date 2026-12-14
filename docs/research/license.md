# Which license for Skyblock Ultimate

Written 2026-12-14. Marc asked for a researched decision. **Decision: LGPL-3.0-or-later**, with a
written permission for add-ons. Not legal advice; the reasoning is below so it can be challenged.

The choice is cheap to change until the first public release or the first outside contribution,
because until then Marc and his friend hold all rights in the code. After that it is hard.

## 1. The options

| | MIT | Apache-2.0 | MPL-2.0 | LGPL-3.0-or-later | GPL-3.0 |
| --- | --- | --- | --- | --- | --- |
| Others may fork and keep changes closed | Yes | Yes | Only new files; changed files stay open | No: a distributed fork publishes its source | No |
| Add-ons (separate jars using our API) may have any license | Yes | Yes | Yes | Yes | No |
| Works for a Minecraft mod at all | Yes | Yes | Yes | Yes | Not cleanly: GPL wants everything it links with to be open, and Minecraft is not |
| Patent grant | No | Yes | Yes | Yes | Yes |
| We may copy code **from** MIT / Apache-2.0 projects | Yes | Yes | Yes | Yes | Yes |
| We may copy code **from** LGPL-3.0 projects (Skyblocker, NotEnoughUpdates) | **No** | **No** | **No** | **Yes** | Yes |

## 2. What the surrounding ecosystem uses

- SkyBlock mods: Skyblocker LGPL-3.0-or-later, NotEnoughUpdates LGPL-3.0, SkyHanni LGPL-2.1,
  SBO Apache-2.0 with some LGPL-derived files (our own studies in `docs/mods/`). Copyleft is the
  norm in this niche.
- Libraries we use or may use: Fabric Loader and Fabric API Apache-2.0, Hypixel Mod API MIT,
  Gson Apache-2.0, YACL LGPL-3.0, Mod Menu MIT. All of these can be used and shipped alongside
  under any of the candidate licenses. (Apache-2.0 code can go into an LGPL-3.0 project; it cannot
  go into an LGPL-2.1-only one, which is one reason to pick version 3.)
- Client launchers such as Lunar already ship LGPL SkyBlock mods in their packs, so LGPL does not
  block that distribution path.

## 3. Why LGPL-3.0-or-later

1. **It is the only choice that lets us reuse the biggest body of SkyBlock code.** Skyblocker is
   Java 25 on the same Minecraft version as us and is LGPL-3.0-or-later. Under the same license we
   may adapt its solvers, room data tooling or parsers file by file, keeping its notices. Under MIT
   or Apache we could never take a line of it. For a mod meant to grow far past the existing ones
   with two people, that option is worth more than anything a permissive license offers us. Our
   default stays "re-implement the idea"; this keeps the door open where re-implementing is waste.
2. **Nothing permissive is lost.** LGPL-3.0 can absorb MIT and Apache-2.0 code. The reverse is not
   true. So LGPL gives the widest set of code we may legally draw on.
3. **Forks stay open.** Anyone who distributes a modified Skyblock Ultimate must publish their
   changes. In a community where closed forks of popular mods are a known way to ship malware or
   paid re-skins, "the source must be available" is a useful norm for players, and improvements
   made in forks can flow back.
4. **Add-on authors are not restricted.** LGPL was written for exactly this: code that merely uses
   a library may be under any license. To remove any doubt we say so in writing
   (`LICENSE-ADDONS.md`), using the additional-permission mechanism the license provides.
5. **"Or later"** keeps us compatible with future versions and with other "3.0 or later" projects.

## 4. What it costs us, and why that is acceptable

- **The source must be available to anyone who gets the mod.** The repository is private today.
  At the first public release it must become public (or the source must be offered another way).
  The data repository has to be public then anyway.
- **We cannot later take the whole mod closed** once it contains code from outside contributors
  or from Skyblocker. We can still do anything with code we wrote ourselves.
- **A later server (cosmetics, sync) is unaffected.** It is a separate program and can have any
  license, including none.
- **Contributions**: outside contributors license their work to the project under the same
  license. If Marc and his friend ever want the freedom to relicense, they need a contributor
  agreement before accepting the first outside pull request. Decide that when opening the repo.
- **Why not MPL-2.0**, the usual middle ground: it has the open-forks property per file and is
  simple, but it still locks us out of Skyblocker's and NotEnoughUpdates' code, which is the main
  practical gain.
- **Why not MIT** (simplest): it maximises what others can do with our code, and minimises what we
  can do with theirs. It also gives no patent grant.
- **SkyHanni is LGPL-2.1.** Whether its code can be combined depends on whether its files say
  "or any later version". Check per file before reusing any; until checked, treat SkyHanni as
  ideas only.

## 5. What was done

- `COPYING` (GPL-3.0 text) and `COPYING.LESSER` (LGPL-3.0 text) in the repository root, as the
  license requires both.
- `LICENSE-ADDONS.md`: the plain-language add-on permission.
- `fabric.mod.json` declares `LGPL-3.0-or-later`.
- Working rule 4 in CLAUDE.md updated: code from LGPL-3.0-compatible projects may be adapted if
  the file keeps the original notice and the source is recorded; everything else stays ideas only.
