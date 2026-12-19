# Website

The public site for skyblockultimate.com: one landing page (`index.html`) plus `privacy.html`
and `terms.html`. Plain HTML, CSS and a small script; no build step and nothing loaded from
other hosts (Space Grotesk is self-hosted under the OFL, `fonts/OFL.txt`).

- Look (redesign, 2026-12-19): the mod's blocky Overhaul from round 8 and 9 (square, outlined,
  bevelled surfaces, purple and grey, `docs/design/overhaul/mocks/r8-kit.css`), the Oxanium font
  (self-hosted, OFL, `fonts/OFL.txt`), and the island logo (`img/mark.svg`, copied from
  `docs/design/overhaul/logo/`). Rule 12 in CLAUDE.md: few words.
- Pictures are real screens from our client game test (offline test world, no Hypixel server
  pack): `img/*.webp`. The Vanilla, Lite and Overhaul pause menus wipe into each other in the
  Looks section. Never commit Hypixel pack art, Hypixel NPC skins (keep the dialogue portrait out)
  or Minecraft and Hypixel logos. The Vanilla pause shot is from 2026-12-18 and its background
  does not match the other two; swap in a matched set (same scene, Vanilla, Lite, Overhaul) when
  the overhaul game test produces one.
- Claims: only what is built or decided. Pricing follows decisions.md 2026-12-19 (client about $10
  once for one Minecraft account, Ultimate+ about $3 to $5 a month, cosmetics sold on their own);
  it says "set at launch". The compare table keeps "years on the live server: not yet".
- Required notices (footer and terms): Mojang's "not an official Minecraft product" line and
  "not affiliated with Hypixel".
- Placeholders until the beta: downloads and checkout. `privacy.html` and `terms.html` are drafts.

## Preview

Open `index.html` in a browser, or `npx serve website`.

## Deploy (Cloudflare Pages, Marc's account)

1. Cloudflare dashboard → Workers & Pages → Create → Pages → Connect to Git →
   `Maltenn/SkyblockUltimate`.
2. Production branch `main`; framework preset None; build command empty; build output
   directory `website`.
3. Custom domains → add `skyblockultimate.com` and `www.skyblockultimate.com`. Cloudflare adds
   the DNS records itself. Leave the Email Routing MX, SPF and DKIM records alone.

Every push to `main` then redeploys, and every pull request gets a preview URL. `_headers` sets
security headers and long caching for the font.

## Next (Marc, 2026-12-17)

First version 2026-12-17 (drawn pictures, Space Grotesk). Marc: too wordy; show real in-game
examples and how a screen moves from vanilla to Lite to Overhaul. Redesigned 2026-12-19 once the
look was settled. Still to do: a matched Vanilla, Lite and Overhaul set for more screens (chat,
tooltip, HUD) and short motion clips, then deploy on Marc's go.
