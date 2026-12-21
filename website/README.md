# Website

The public site for skyblockultimate.com: the landing page (`index.html`), the Downloads page
(`download.html`), `privacy.html` and `terms.html`. Plain HTML, CSS and a small script; no build
step and nothing loaded from other hosts.

- Look (redesign, 2026-12-19): the mod's blocky Overhaul from round 8 and 9 (square, outlined,
  bevelled surfaces, purple and grey, `docs/design/overhaul/mocks/r8-kit.css`), the Oxanium font
  (self-hosted, OFL, `fonts/OFL-oxanium.txt`), and the SKYBLOCK ULTIMATE wordmark in text. The island logo
  is only the favicon (Marc, 2026-12-21: no island outside icons such as the shortcut and taskbar). Rule 12 in CLAUDE.md: few words.
- Theme (Marc, 2026-12-19): how customizable everything is, not presets. "Make it yours" is a
  live sketch of the style builder (docs/style-builder.md): a mock game screen in HTML whose font,
  colour, panels, scoreboard, bars and layout follow the chosen options; a cursor tours the options
  until someone clicks (`main.js`, stops for reduced motion). Its extra fonts (Space Grotesk, Chakra
  Petch, Tektur, Zilla Slab) are Latin subsets under the OFL (`fonts/OFL-*.txt`). A recording of the
  tour (mp4 and GIF, for socials) can be re-made with Playwright `recordVideo` on the section.
  Presets follow it as "Start from a preset" (the real pause menu wipe). Never write "three looks".
- Pictures are real screens from our client game test (offline test world, no Hypixel server
  pack): `img/*.webp`. The Vanilla, Lite and Overhaul pause menus wipe into each other in the
  preset section. Never commit Hypixel pack art, Hypixel NPC skins (keep the dialogue portrait out)
  or Minecraft and Hypixel logos. The pause wipe uses the matched set in `docs/design/website/`
  (same farm and camera; retake with `gradlew :platform:runClientGameTest -PsbuWebsite`, its README
  names the files). That set also has chat, tooltip and HUD shots and two motion contact sheets;
  tooltips are being redesigned, so retake before using them.
- Claims: only what is built or decided. Pricing follows decisions.md 2026-12-19 (client about $10
  once for one Minecraft account, Ultimate+ about $3 to $5 a month, cosmetics sold on their own);
  it says "set at launch". The compare table has only rows a player cares about (Marc dropped
  "years on the live server" and "three looks").
- Required notices (footer and terms): Mojang's "not an official Minecraft product" line and
  "not affiliated with Hypixel".
- Downloads (`download.html`, in the top nav): launcher for Windows and the mod (Modrinth,
  GitHub). Buttons are disabled with "At beta" until there is a public file.
- Placeholders until the beta: downloads and checkout. `privacy.html` and `terms.html` are drafts.

## Before going live (check every item)

1. **Remind Marc to replace the screenshots** (his ask, 2026-12-19: the current ones are messy,
   "Put anything anywhere" has too much going on). Swap `img/*.webp` for clean, matched shots.
2. Downloads: give `#get-launcher`, `#get-modrinth` and `#get-github` in `download.html` real
   `href`s, drop `aria-disabled`, `role` and the "At beta" tags, and the chip.
3. The style builder sketch matches the options the mod really ships (fonts, colours, parts).
4. Prices and the pricing note match what is decided; privacy and terms are no longer drafts.
5. Marc says go (he chose "Wait until I review").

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
look was settled. Second round the same day: themed around customization, Downloads page,
leaner comparison. Still to do: the checklist above, then deploy on Marc's go.
