# Website

The public site for skyblockultimate.com. Plain HTML, CSS and a small script; no build step and
nothing loaded from other hosts.

| File | What |
| --- | --- |
| `index.html` | Landing page: hero, Make it yours (style builder sketch), presets wipe, features, launcher, pricing, comparison, FAQ |
| `features.html`, `guides.html`, `help.html` (+ `features.css`, `guides.css`) | Feature list, guides and help, reusing `style.css` |
| `download.html` | Launcher and mod downloads (placeholders until the beta) |
| `privacy.html`, `terms.html` | Drafts |
| `404.html` | Not-found page; Cloudflare Pages serves it for unknown paths (root-relative links) |
| `style.css` | Shared look for every page. Add to it; never rename or remove a class other pages use |
| `main.js` | Header menu on phones, presets wipe, style builder, reveal on scroll. Every part checks its elements exist, so any page may include it |
| `robots.txt`, `sitemap.xml` | Search engines; the sitemap lists the seven pages by their clean URLs |
| `_headers` | Security headers (CSP: scripts and fonts from this site only) and caching (fonts a year, `img/` a month) |
| `img/` | Game-test pictures (1600 x 900 webp), `launcher.webp` (signed-out launcher, no account name), `og.png` (1200 x 630 link preview) |
| `fonts/` | Oxanium plus the four sketch fonts, all OFL |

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
  pack): `img/*.webp`. The Vanilla (no mod), Classic, Lite and Overhaul pause menus wipe into each
  other in the preset section. "Classic" is the mod's preset with the game's own look (its id is
  `classic`, called Vanilla in the game's setup); the site calls it Classic so "Vanilla" can mean no
  mod. Never commit Hypixel pack art, Hypixel NPC skins (keep the dialogue portrait out)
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

## Changes on 2026-12-24

- Home brought up to the current alpha: setup tour on first launch, HUD tabs per activity, styles
  shared as a code, collection log, "hundreds of tools", Microsoft sign-in, and links to Features,
  Guides and Help. The compare table and FAQ are plain HTML now (readable without JavaScript and by
  search engines), with a "Share your look" row.
- New pictures from the 2026-12-22 game test: `hud.webp` in the hero, Classic as a fourth preset,
  `value`, `setup-looks` and `tooltip` in the features row (the busy editor shot is out).
  `launcher.webp` is the signed-out launcher, so no account name shows.
- Phones: a menu button opens the nav under 860 px (pages without `main.js` keep the Download
  button), the sketch stays in view while the option rows scroll sideways, the compare table
  stacks, tap targets are at least 44 px.
- Accessibility: skip link, landmarks and headings, tabs and option groups work with the arrow
  keys (roving tabindex), the wipe and the cursor tour pause on hover or focus and stop for
  reduced motion, muted text raised to AA on every surface.
- Speed: sizes on every picture, lazy loading below the fold, `fetchpriority` on the hero, one
  font preload. The sketch fonts only download when the tour (or a click) picks them.
- Search previews: canonical URLs, Open Graph and Twitter cards with `img/og.png`, JSON-LD
  (`SoftwareApplication`) on the home page, `robots.txt`, `sitemap.xml`, `404.html`.
- Other pages get the phone menu by adding the same `<button class="menu-bt" ...>` after the
  header's Download link, `id="site-nav"` on the nav, and `<script src="main.js"></script>`.

## Before going live (check every item)

1. **Remind Marc to replace the screenshots** (his ask, 2026-12-19: the current ones are messy,
   "Put anything anywhere" has too much going on). Swap `img/*.webp` for clean, matched shots.
2. Downloads: give `#get-launcher`, `#get-modrinth` and `#get-github` in `download.html` real
   `href`s, drop `aria-disabled`, `role` and the "At beta" tags, and the chip.
3. The style builder sketch matches the options the mod really ships (fonts, colours, parts).
4. Prices and the pricing note match what is decided; privacy and terms are no longer drafts.
5. Real download links everywhere (`download.html`, and any "At beta" tag on other pages).
6. Link previews: `img/og.png` still matches the look and wording; check one URL in a preview
   tool (Discord, X card validator) after deploy.
7. `sitemap.xml` and every canonical URL use the live domain and the clean URLs Cloudflare Pages
   serves (`/download`, not `/download.html`); add new pages to the sitemap.
8. Marc says go (he chose "Wait until I review").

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
security headers and caching for fonts and pictures.

## Next (Marc, 2026-12-17)

First version 2026-12-17 (drawn pictures, Space Grotesk). Marc: too wordy; show real in-game
examples and how a screen moves from vanilla to Lite to Overhaul. Redesigned 2026-12-19 once the
look was settled. Second round the same day: themed around customization, Downloads page,
leaner comparison. Still to do: the checklist above, then deploy on Marc's go.
