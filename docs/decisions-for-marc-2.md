# Decisions for Marc 2

**Closed on 2026-12-28.** The visual overhaul (#160) answered all three questions. Kept for the record.

Marc's next decision page. Started 2026-12-15 with the three look-and-feel calls he moved here from
[Decisions for Marc](decisions-for-marc.md) (he picked "Other" on all three). Until he answers, the
current defaults stay as they are ([design-system.md](design-system.md), `core/ui/Themes.java`).
Add new Marc-only calls here; the page can be generated with the same generator as the first one.

Answers go into [decisions.md](decisions.md). Urgency: **Blocks work now**, **Before beta**, **Can wait**.

## Look and feel

All three are one-line changes in `core/ui/Themes.java`. Best answered with the HUD editor open
(`/sbu hud`) or with the screenshot from the self-test (`platform/run/screenshots/sbu-hud-editor.png`).

### 1.1 Accent blue

*Can wait* · #127 · current default `#69ADFF`

**Which blue for titles, meters and highlights?**

- [ ] **Keep #69ADFF** (recommended): Bright, clear on dark navy cards and over sky.
- [ ] **#7AA2F7**: The old one; softer, a bit purple, lower contrast.
- [ ] **#3D8BFF**: Deeper and more saturated; stronger brand colour, a little less readable at 8 px.
- [ ] **Player setting, #69ADFF default**: Anyone can pick their own; one more setting.
- [ ] Other: ______

Why: Contrast on small 8 px text decides it.

**Decision:** ______

### 1.2 How see-through HUD cards are

*Can wait* · #127 · current default 85 %

**Card opacity?**

- [ ] **Player setting, 85 % default** (recommended): Same readability everywhere out of the box; players who want more world can lower it.
- [ ] **85 %, fixed**: One look for everyone.
- [ ] **70 %, fixed**: More world, weaker text on bright backgrounds.
- [ ] Other: ______

Why: Numbers you glance at must read the same in a cave and in daylight; taste differs.

**Decision:** ______

### 1.3 Motion on by default

*Can wait* · #127 · current default on

**Widgets fade in, fade out and glide?**

- [ ] **On, with a "Reduce motion" switch** (recommended): Smooth, which was your brief.
- [ ] **On, faster** (about half the current duration): Still smooth, never feels slow.
- [ ] **Off by default**: Static like the other mods.
- [ ] Other: ______

Why: Motion is the most visible thing the other mods lack.

**Decision:** ______
