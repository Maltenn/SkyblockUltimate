# Website

The public site for skyblockultimate.com: one landing page (`index.html`) plus `privacy.html`
and `terms.html`. Plain HTML, CSS and a small script; no build step and nothing loaded from
other hosts (Space Grotesk is self-hosted under the OFL, `fonts/OFL.txt`).

- Look: the `modern` overhaul theme from `docs/design/overhaul/design-language.md` (indigo
  accent, signature gradient only on meters and the headline, grain, slow motion that stops under
  reduced motion). Rule 12 in CLAUDE.md: short labels, minimal wording.
- Pictures are drawn in HTML and SVG (the floating island, HUD cards and the launcher window are
  original art with sample values). Never commit Hypixel resource-pack art, Minecraft or Hypixel
  logos, or game screenshots that show them.
- Claims: only what is built. The compare table and the "Not proven live yet" note follow
  `docs/better-than.md` and `docs/launcher.md` §11; update them when an area is verified live.
  The "135 features" and "484 tracked" numbers come from `@RegisterFeature` classes and
  `docs/parity.md`.
- Required notices (footer and terms): Mojang's "not an official Minecraft product" line and
  "not affiliated with Hypixel".
- Placeholders until the beta: download (Modrinth, CurseForge, launcher installer), Ko-fi and
  GitHub Sponsors. `privacy.html` and `terms.html` are drafts.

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

Wording trimmed after Marc's first look. Once the UI polish rounds settle, replace the drawn
pictures with real in-game examples, and add short clips (GIF or video) that move one screen from
vanilla to Lite to Overhaul. Only our own UI and vanilla visuals; no Hypixel pack art.
