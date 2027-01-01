package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One mining panel over the other mining features' values: the event in the header, then each
 * commission with a meter and the time left at your pace, commissions per hour, powder with its
 * rate and the pickaxe ability. The scoreboard has most of it, so the player adds this panel; what to do right now has
 * a small card of its own. A part is left out while its feature is off or has nothing to say.
 */
@RegisterFeature(id = "mining.hud", islands = {MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS,
        MiningTab.MINESHAFT, "dwarven_mines", "glacite_mineshafts", Cold.SAFARI})
public final class MiningHud implements Feature {
    /** A published commission line: {@code Goblin Slayer: 40% ~3m 10s} or {@code Mithril Miner: DONE}. */
    // Internal rows written by Commissions, including our ETA. Tab parsing lives in MiningPatterns.
    private static final Pattern COMMISSION = Pattern.compile("(?<name>.+?): (?:(?<done>DONE)|(?<pct>\\d+)%(?: ~(?<eta>.+))?)");

    @Override
    public void activate(FeatureContext context) {
        HudWidget.Builder widget = HudWidget.builder("mining.hud").hiddenByDefault()
                .name("hud.mining.panel")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f))
                .content(MiningHud::content)
                .activity(Powder.Type.MITHRIL.goal(), Powder.Type.GEMSTONE.goal(), Powder.Type.GLACITE.goal(),
                        Commissions.LIST, Commissions.SESSION, MiningEvents.SOON, MiningEvents.EVENT, Cold.LEVEL,
                        Mineshafts.PITY,
                        ScrapTracker.IN_SHAFT, ScrapTracker.THIS_SHAFT, ScrapTracker.FIRST_SECONDS,
                        ScrapTracker.MAYHEM, ScrapTracker.SCRAPS_SESSION, ScrapTracker.SCRAPS_TOTAL,
                        ScrapTracker.PER_HOUR, ScrapTracker.PER_HOUR_TOTAL, ScrapTracker.BEST_FIRST,
                        ScrapTracker.AVG_FIRST, ScrapTracker.BUFFED_AVG_FIRST, ScrapTracker.PLAIN_AVG_FIRST,
                        ScrapTracker.SHAFT_SHARE, ScrapTracker.LAST_SHAFT, ScrapTracker.SCRAP_SHOW,
                        ScrapTracker.SPLIT_MAYHEM,
                        CommissionTarget.TARGET, CrystalNucleus.FOUND,
                        TreasureChests.OPEN, Fetchur.SHOW, Fetchur.ITEM, Fetchur.HAVE,
                        Muncher.SHOW, Muncher.FOSSIL, Muncher.HAVE, Muncher.SOURCE,
                        MiningDailies.KING_TODAY, MiningDailies.KING_MET_TODAY,
                        MiningDailies.KING_LEFT, MiningDailies.KING_NEXT_MISSING,
                        MiningDailies.KING_NEXT_MISSING_SECONDS, MiningDailies.KINGS_MET,
                        MiningDailies.KING_SHOW, MiningDailies.CULT_ACTIVE,
                        MiningDailies.CULT_SECONDS, MiningDailies.CULT_SHOW,
                        MiningDailies.GOURMAND_LEFT, MiningDailies.GOURMAND_YOURS,
                        MiningDailies.GOURMAND_CARRIED, MiningDailies.GOURMAND_SHOW,
                        MiningDailies.RAFFLE_TICKETS, MiningDailies.RAFFLE_SHOW,
                        Goblins.RAID_SHOW, Goblins.RAID_ZONE, Goblins.RAID_IN_ZONE, Goblins.RAID_LEFT_SECONDS,
                        Goblins.RAID_KILLS, Goblins.RAID_KILLS_PER_MINUTE, Goblins.RAID_GOAL_LEFT,
                        Goblins.RAID_REMAINING, Goblins.RAID_PROGRESS, Goblins.GOBLIN_OWN_SHOW,
                        Goblins.GOBLIN_OWN, Goblins.GOBLIN_OWN_SECONDS, Goblins.GOBLIN_OWN_DISTANCE,
                        Scatha.WORM_COOLDOWN, Scatha.WORM_LAST, Scatha.WORMS_SINCE_SCATHA,
                        Scatha.SCATHAS_SINCE_PET, Scatha.SCATHAS_SESSION, Scatha.WORMS_SESSION, HollowsPass.LOW, HollowsLobby.DAY)
                .preview(ScrapTracker.SCRAP_SHOW, true)
                .preview(ScrapTracker.IN_SHAFT, 95L)
                .preview(ScrapTracker.THIS_SHAFT, 1L)
                .preview(ScrapTracker.FIRST_SECONDS, 43L)
                .preview(ScrapTracker.PER_HOUR, 3.4)
                .preview(ScrapTracker.BEST_FIRST, 31L)
                .preview(ScrapTracker.AVG_FIRST, 58L)
                .preview(ScrapTracker.MAYHEM, false)
                .preview(Scatha.WORM_COOLDOWN, 12L)
                .preview(Scatha.WORM_LAST, "scatha")
                .preview(Scatha.WORMS_SINCE_SCATHA, 3L)
                .preview(Scatha.SCATHAS_SINCE_PET, 41L)
                .preview(Scatha.SCATHAS_SESSION, 2L)
                .preview(Scatha.WORMS_SESSION, 9L)
                .preview(Fetchur.SHOW, true)
                .preview(Fetchur.ITEM, "Yellow Stained Glass")
                .preview(Fetchur.AMOUNT, 20L)
                .preview(Fetchur.HAVE, 3L)
                .preview(Fetchur.SOURCE, "asked")
                .preview(Muncher.SHOW, true)
                .preview(Muncher.FOSSIL, "Claw Fossil")
                .preview(Muncher.HAVE, 0L)
                .preview(Muncher.SOURCE, "predicted")
                .preview(Muncher.COST, 412_000.0)
                .preview(MiningDailies.KING_SHOW, true)
                .preview(MiningDailies.KING_TODAY, "Emkam")
                .preview(MiningDailies.KING_MET_TODAY, false)
                .preview(MiningDailies.KING_LEFT, 860L)
                .preview(MiningDailies.KINGS_MET, 2L)
                .preview(MiningDailies.CULT_SHOW, true)
                .preview(MiningDailies.CULT_ACTIVE, false)
                .preview(MiningDailies.CULT_SECONDS, 500L)
                .preview(MiningDailies.GOURMAND_SHOW, false)
                .preview(MiningDailies.RAFFLE_SHOW, false)
                .preview(Goblins.RAID_SHOW, false)
                .preview(Goblins.RAID_ZONE, "Goblin Burrows")
                .preview(Goblins.RAID_IN_ZONE, true)
                .preview(Goblins.RAID_LEFT_SECONDS, 190L)
                .preview(Goblins.RAID_KILLS, 85L)
                .preview(Goblins.RAID_KILLS_PER_MINUTE, 12.0)
                .preview(Goblins.RAID_GOAL_LEFT, 0L)
                .preview(Goblins.RAID_REMAINING, 1240L)
                .preview(Goblins.RAID_PROGRESS, 0.5)
                .preview(Goblins.GOBLIN_OWN_SHOW, false)
                .preview(Goblins.GOBLIN_OWN, "Golden Goblin")
                .preview(Goblins.GOBLIN_OWN_SECONDS, 24L)
                .preview(Goblins.GOBLIN_OWN_DISTANCE, 18L)
                .preview(HollowsPass.MINUTES, 24L)
                .preview(HollowsPass.LOW, true)
                .preview(TreasureChests.OPEN, 2L)
                .preview(TreasureChests.NEXT, 41L)
                .preview(TreasureChests.SHOW, true)
                .preview(CommissionTarget.TARGET, "Goblin")
                .preview(CommissionTarget.KIND, "mob")
                .preview(CommissionTarget.NEAR, 3L)
                .preview(Cold.LEVEL, 80L)
                .preview(Cold.LEFT, 100L)
                .preview(MiningEvents.EVENT, "2x Powder")
                .preview(MiningEvents.ELAPSED, 260L)
                .preview(MiningEvents.LEFT, 640L)
                .preview(Commissions.LIST, "Goblin Slayer: 64% ~2m 40s\nRoyal Mines Titanium: DONE")
                .preview(Commissions.SESSION, 7L)
                .preview(Commissions.PER_HOUR, 18L)
                .preview(DailyCommissions.COUNT, 3L)
                .preview(DailyCommissions.LEFT, 1L)
                .preview(DailyCommissions.RESET, 18_720L)
                .preview(Powder.Type.MITHRIL.amount(), 1_284_000L)
                .preview(Powder.Type.MITHRIL.perHour(), 46_000L)
                .preview(Powder.Type.GEMSTONE.amount(), 3_410_000L)
                .preview(SkyMall.LABEL, "+100 ⸕ Mining Speed")
                .preview(SkyMall.LEFT, 742L)
                .preview(SkyMall.STATE, "active")
                .preview(SkyMall.SHOW, true)
                .preview(SkyMall.WANTED, false)
                .preview(PickaxeAbility.ABILITY, "Mining Speed Boost")
                .preview(PickaxeAbility.LEFT, 0L);
        context.own(context.service(Hud.class).add(widget.build()));
        context.own(context.service(Hud.class).add(HudWidget.builder("mining.now").name("hud.mining.now")
                .placement(Placement.screen(Anchor.TOP_RIGHT, -8, 8)).takesTurns("mining.ability", 20)
                .content(MiningHud::now)
                .activity(WishingCompass.STATE, MetalDetector.STATE, MetalDetector.HINT,
                        MetalDetector.DISTANCE, Mineshafts.PORTAL, Mineshafts.CAVE_IN)
                .preview(MetalDetector.STATE, "narrowing")
                .preview(MetalDetector.SPOTS, 4L)
                .preview(MetalDetector.READINGS, 2L)
                .preview(MetalDetector.HINT, "Move 8 m east")
                .preview(WishingCompass.STATE, "solved")
                .preview(WishingCompass.TARGET, "Mines of Divan")
                .preview(WishingCompass.DISTANCE, 142L)
                .preview(WishingCompass.ERROR, 4.0)
                .preview(Mineshafts.PORTAL, 24L).build()));
    }

    private static void scrapRows(ValueReader values, List<Element> rows) {
        var elapsed = values.get(ScrapTracker.IN_SHAFT);
        if (elapsed.isPresent()) {
            long count = values.get(ScrapTracker.THIS_SHAFT).orElse(0L);
            long seconds = elapsed.get();
            var avg = values.get(ScrapTracker.AVG_FIRST);
            Tone tone = count > 0 ? Tone.SUCCESS : seconds > avg.orElse(Long.MAX_VALUE) ? Tone.WARNING : Tone.NEUTRAL;
            String text = (count > 0 ? count + " found · first after " : "None yet · ")
                    + MiningTab.duration(values.get(ScrapTracker.FIRST_SECONDS).orElse(seconds));
            rows.add(Ui.row("Scrap", text + (values.get(ScrapTracker.MAYHEM).orElse(false) ? " · Mayhem" : ""), tone));
            values.get(ScrapTracker.BEST_FIRST).ifPresent(best -> rows.add(Ui.row("Best first scrap",
                    MiningTab.duration(best) + avg.map(s -> " · avg " + MiningTab.duration(s)).orElse(""))));
        } else {
            values.get(ScrapTracker.LAST_SHAFT).ifPresent(last -> rows.add(Ui.row("Last shaft", last)));
        }
        if (!values.get(HudWidget.EXPANDED).orElse(false)) return;
        var rate = values.get(ScrapTracker.PER_HOUR);
        var total = values.get(ScrapTracker.PER_HOUR_TOTAL);
        if (rate.isPresent() || total.isPresent()) {
            rows.add(Ui.row("Scrap per hour", rate.map(r -> String.format(java.util.Locale.US, "%.1f", r)).orElse("")
                    + total.map(r -> String.format(java.util.Locale.US, (rate.isPresent() ? " · " : "") + "%.1f all time", r)).orElse("")));
        }
        values.get(ScrapTracker.SHAFT_SHARE).ifPresent(p -> rows.add(Ui.row("Shafts with scrap", Math.round(p) + "%")));
        if (values.get(ScrapTracker.SPLIT_MAYHEM).orElse(true)) {
            values.get(ScrapTracker.BUFFED_AVG_FIRST).ifPresent(buffed -> rows.add(Ui.row("First scrap, Mayhem",
                    "avg " + buffed + "s" + values.get(ScrapTracker.PLAIN_AVG_FIRST)
                            .map(s -> " · " + s + "s without").orElse(""))));
        }
    }

    /** Whether the Raffle has its own row, with the time that the event's row would show. */
    private static boolean raffleRow(ValueReader values, List<Element> rows) {
        if (!values.get(MiningDailies.RAFFLE_SHOW).orElse(false)) return false;
        var tickets = values.get(MiningDailies.RAFFLE_TICKETS);
        if (tickets.isEmpty()) return false;
        boolean enough = tickets.get() >= MiningDailies.RAFFLE_MINIMUM;
        var left = values.get(MiningEvents.LEFT);
        boolean late = tickets.get() > 0 && left.filter(s -> s <= MiningDailies.RAFFLE_ENDING).isPresent();
        rows.add(Ui.row("Raffle", tickets.get() + (enough ? " tickets" : "/" + MiningDailies.RAFFLE_MINIMUM + " tickets")
                + left.map(s -> " · " + MiningTab.duration(s) + " left").orElse(""),
                enough ? Tone.SUCCESS : late ? Tone.WARNING : Tone.NEUTRAL));
        return true;
    }

    private static void goblinRows(ValueReader values, List<Element> rows) {
        if (values.get(Goblins.RAID_SHOW).orElse(false)) {
            String zone = values.get(Goblins.RAID_ZONE).orElse("Goblin Raid");
            boolean away = !values.get(Goblins.RAID_IN_ZONE).orElse(true);
            String time = values.get(Goblins.RAID_LEFT_SECONDS).map(s -> " · " + Goblins.duration(s) + " left")
                    .orElseGet(() -> values.get(MiningEvents.ELAPSED).map(s -> " · " + s / 60 + "m in").orElse(""));
            rows.add(Ui.row("Goblin Raid", zone + (away ? " · go there" : time), away ? Tone.WARNING : Tone.NEUTRAL));
            values.get(Goblins.RAID_KILLS).ifPresent(kills -> {
                long need = values.get(Goblins.RAID_GOAL_LEFT).orElse(-1L);
                String rate = values.get(Goblins.RAID_KILLS_PER_MINUTE).map(n -> " · " + Math.round(n) + "/min").orElse("");
                String bonus = need < 0 ? "" : need == 0 ? " · bonus ✓" : " · " + need + " to bonus";
                rows.add(Ui.row("Raid kills", kills + rate + bonus,
                        need == 0 ? Tone.SUCCESS : Tone.NEUTRAL));
            });
            values.get(Goblins.RAID_REMAINING).ifPresent(n -> rows.add(Ui.row("Goblins left",
                    MiningTab.grouped(n))));
            values.get(Goblins.RAID_PROGRESS).ifPresent(p -> rows.add(Ui.meter(p.floatValue())));
        }
        if (values.get(Goblins.GOBLIN_OWN_SHOW).orElse(false)) {
            values.get(Goblins.GOBLIN_OWN).ifPresent(name -> rows.add(Ui.row(name,
                    values.get(Goblins.GOBLIN_OWN_SECONDS).orElse(0L) + "s left"
                            + values.get(Goblins.GOBLIN_OWN_DISTANCE).map(d -> " · " + d + " m").orElse(""))));
        }
    }

    private static void coldRows(ValueReader values, List<Element> rows) {
        values.get(Cold.LEVEL).filter(level -> level > 0).ifPresent(level -> {
            String eta = values.get(Cold.LEFT).map(s -> " · freezes in ~" + MiningTab.duration(s)).orElse("");
            Tone tone = level >= 90 ? Tone.DANGER : level >= 50 ? Tone.WARNING : Tone.NEUTRAL;
            rows.add(Ui.row("Cold", level + "/100" + eta, tone));
            rows.add(Ui.meter(level / 100f, tone == Tone.NEUTRAL ? Tone.ACCENT : tone));
        });
    }

    /** What to do right now and what is about to close: all that the screen shows of this unless the player wants more. */
    static Element now(ValueReader values) {
        List<Element> rows = new ArrayList<>();
        values.get(MetalDetector.STATE).filter(s -> !"idle".equals(s)).ifPresent(state -> {
            var hint = values.get(MetalDetector.HINT);
            if ("solved".equals(state)) {
                double radius = values.get(MetalDetector.ERROR).orElse(0.0);
                rows.add(Ui.row("Treasure", Math.round(values.get(MetalDetector.DISTANCE).orElse(0.0))
                        + " m" + (radius > 0 ? " ±" + Math.round(radius) : ""), Tone.SUCCESS));
                hint.ifPresent(text -> rows.add(Ui.hint(text)));
            } else if ("narrowing".equals(state)) {
                hint.ifPresent(text -> rows.add(Ui.row("Treasure", text)));
                rows.add(Ui.row("Possible spots", Long.toString(values.get(MetalDetector.SPOTS).orElse(0L))));
            } else {
                rows.add(Ui.row("Treasure", hint.orElse("Stand still"),
                        "unavailable".equals(state) ? Tone.WARNING : Tone.NEUTRAL));
            }
        });
        values.get(WishingCompass.STATE).filter(s -> !"idle".equals(s)).ifPresent(state -> {
            if ("solved".equals(state)) {
                rows.add(Ui.row("Compass", values.get(WishingCompass.TARGET).orElse("") + " · "
                        + values.get(WishingCompass.DISTANCE).orElse(0L) + " m · ±"
                        + Math.round(values.get(WishingCompass.ERROR).orElse(0.0)) + " m", Tone.SUCCESS));
            } else {
                // A hint is something to do, such as another use after a lost trail.
                rows.add(values.get(WishingCompass.HINT).filter(text -> !text.equals("Following the trail")).map(text -> Ui.row("Compass", text, Tone.WARNING))
                        .orElseGet(() -> Ui.row("Compass", "Following the trail")));
            }
        });
        values.get(Mineshafts.PORTAL).ifPresent(s -> rows.add(Ui.row("Mineshaft closes in", SkyblockCalendar.countdown(s),
                s <= values.get(Mineshafts.WARN).orElse(15L) ? Tone.WARNING : Tone.NEUTRAL)));
        values.get(Mineshafts.CAVE_IN).filter(seconds -> seconds > 0 && seconds <= values.get(Mineshafts.WARN).orElse(15L))
                .ifPresent(seconds -> rows.add(Ui.row("Entrance closes in", seconds + "s", Tone.DANGER)));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
    }

    static Element content(ValueReader values) {
        // No title and one meter-free row per commission (density first): an event about to start
        // (a warning) leads, then the commissions; the ability, powder and the event already on
        // the sidebar wait for the details key.
        List<Element> rows = new ArrayList<>();
        // On the Critter Safari only its Icy Biome is of interest here.
        if (values.get(SkyblockValues.ISLAND).filter(Cold.SAFARI::equals).isPresent()) {
            coldRows(values, rows);
            return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
        }
        PerkGoals.rows(values, rows, false);
        long open = values.get(TreasureChests.SHOW).orElse(false) ? values.get(TreasureChests.OPEN).orElse(0L) : 0;
        if (open > 0) {
            long next = values.get(TreasureChests.NEXT).orElse(0L);
            Tone tone = values.get(TreasureChests.ENDING).orElse(false) ? Tone.WARNING : Tone.NEUTRAL;
            rows.add(Ui.row("Treasure chests", open + " open · " + next + "s left", tone));
        }
        values.get(HollowsLobby.DAY).ifPresent(day -> values.get(HollowsLobby.CLOSES).ifPresent(minutes ->
                rows.add(Ui.row("Lobby day " + day, HollowsLobby.status(day, minutes)))));
        values.get(HollowsPass.MINUTES).ifPresent(minutes -> {
            boolean low = values.get(HollowsPass.LOW).orElse(false);
            if (low || values.get(HudWidget.EXPANDED).orElse(false)) rows.add(Ui.row("Hollows pass",
                    HollowsPass.time(minutes) + " left", minutes <= HollowsPass.URGENT_MINUTES ? Tone.WARNING : Tone.NEUTRAL));
        });
        values.get(Scatha.WORM_COOLDOWN).ifPresent(seconds -> {
            rows.add(seconds == 0 ? Ui.row("Next worm", "Ready", Tone.SUCCESS)
                    : Ui.row("Next worm in", MiningTab.duration(seconds)));
            long worms = values.get(Scatha.WORMS_SESSION).orElse(0L);
            rows.add(Ui.row("Scathas", values.get(Scatha.SCATHAS_SESSION).orElse(0L) + " · " + worms + (worms == 1 ? " worm" : " worms")));
            values.get(Scatha.SCATHAS_SINCE_PET).filter(n -> n > 0).ifPresent(n ->
                    rows.add(Ui.row("Since last pet", n + (n == 1 ? " Scatha" : " Scathas"))));
        });
        if (values.get(CrystalNucleus.SHOW_HUD).orElse(true)) {
            values.get(CrystalNucleus.FOUND).ifPresent(found -> {
                rows.add(Ui.row("Nucleus crystals", found + "/5", found == 5 ? Tone.SUCCESS : Tone.NEUTRAL));
                rows.add(Ui.meter(found / 5f));
                // At none yet they are all missing: naming the five says nothing and makes the widest row.
                values.get(CrystalNucleus.MISSING).filter(s -> found > 0 && !s.isBlank()).ifPresent(names ->
                        rows.add(Ui.row("Missing crystals", names.replaceAll(", *", " · "))));
                values.get(CrystalNucleus.BRING).filter(s -> !s.isBlank()).ifPresent(items ->
                        rows.add(Ui.row("Still to bring", items)));
                values.get(CrystalNucleus.NEXT).filter(s -> !s.isBlank()).ifPresent(target ->
                        rows.add(Ui.row("Next stop", target + values.get(CrystalNucleus.NEXT_DISTANCE)
                                .map(m -> " · " + m + " m").orElse(""),
                                target.equals("Nucleus") ? Tone.SUCCESS : Tone.NEUTRAL)));
                if (values.get(HudWidget.EXPANDED).orElse(false)) {
                    String[] lines = values.get(CrystalNucleus.DETAILS).orElse("").split("\n");
                    for (Crystal c : Crystal.values()) {
                        if (c.ordinal() >= lines.length || lines[c.ordinal()].isEmpty()) continue;
                        String line = lines[c.ordinal()];
                        rows.add(Ui.row(c.display, line, switch (line) {
                            case "Placed" -> Tone.SUCCESS;
                            default -> Tone.NEUTRAL;
                        }));
                    }
                }
            });
        }
        coldRows(values, rows);
        values.get(Mineshafts.KIND).ifPresent(kind -> {
            // News on arrival. Later the player knows it.
            if (values.get(Mineshafts.CAVE_IN).orElse(0L) > 0 || values.get(HudWidget.EXPANDED).orElse(false)) {
                rows.add(Ui.row("Shaft", kind + values.get(Mineshafts.KIND_SINCE)
                        .map(n -> " · last " + ShaftLog.ago(n + 1)).orElse(" · first")));
            }
        });
        values.get(Mineshafts.CAVE_IN).flatMap(ignored -> values.get(Mineshafts.ELAPSED)).ifPresent(s ->
                rows.add(Ui.row("Time in shaft", MiningTab.duration(s))));
        if (values.get(ScrapTracker.SCRAP_SHOW).orElse(false)) scrapRows(values, rows);
        if (values.get(Mineshafts.SHOW).orElse(true)) {
            String state = values.get(Mineshafts.STATE).orElse("live");
            if (state.equals("no_widget")) {
                rows.add(Ui.hint("Turn on the Pity widget in /tab"));
            } else values.get(Mineshafts.PITY).ifPresent(progress -> {
                double percent = values.get(Mineshafts.PITY_PERCENT).orElse(0.0);
                Tone tone = percent >= 90 ? Tone.SUCCESS : Tone.NEUTRAL;
                rows.add(Ui.row("Shaft pity", MiningTab.grouped(progress) + "/"
                        + MiningTab.grouped(values.get(Mineshafts.PITY_MAX).orElse(0L)) + " · " + Math.round(percent) + "%", tone));
                rows.add(Ui.meter((float) percent / 100, percent >= 90 ? tone : Tone.ACCENT));
                if (state.equals("stale")) {
                    long age = values.get(Mineshafts.AGE).orElse(0L);
                    String seen = SkyblockCalendar.rough(age);
                    rows.add(Ui.hint("Pity seen " + seen + " ago"));
                } else values.get(Mineshafts.CHANCE).ifPresent(chance -> {
                    String odds = "1/" + Double.toString(chance).replaceFirst("\\.0$", "")
                            + " per block" + (values.get(Mineshafts.PARTIAL).orElse(false) ? " or better" : "");
                    String eta = values.get(Mineshafts.ETA).map(s -> {
                        String duration = MiningTab.duration(s);
                        return " · in about " + (duration.endsWith(" 0s") ? duration.substring(0, duration.length() - 3) : duration);
                    }).orElse("");
                    rows.add(Ui.row("Shaft chance", odds + eta
                            + (values.get(Mineshafts.VISION).orElse(false) ? " · Tunnel Vision" : "")));
                });
            });
            if (!state.equals("no_widget") && values.get(HudWidget.EXPANDED).orElse(false)) {
                values.get(Mineshafts.BLOCKS).ifPresent(lines -> lines.lines().forEach(line -> rows.add(Ui.hint(line + " blocks left"))));
                values.get(Mineshafts.TOTAL).ifPresent(total -> rows.add(Ui.row("Shafts found",
                        values.get(Mineshafts.SESSION).orElse(0L) + " this session · " + total + " total")));
                values.get(Mineshafts.AVERAGE).ifPresent(avg -> rows.add(Ui.row("Avg pity at spawn",
                        MiningTab.grouped(avg))));
            }
        }
        values.get(MiningEvents.SOON).ifPresent(e -> rows.add(Ui.row(e, "Soon", Tone.WARNING)));
        values.get(Commissions.LIST).filter(t -> !t.isBlank()).ifPresent(list -> {
            Matcher m = COMMISSION.matcher("");
            for (String line : list.split("\n")) {
                if (!m.reset(line).matches()) {
                    continue;
                }
                if (m.group("done") != null) {
                    rows.add(Ui.row(m.group("name"), "Done", Tone.SUCCESS));
                } else {
                    rows.add(Ui.row(m.group("name"), m.group("pct") + "%"));
                }
            }
        });
        values.get(CommissionTarget.TARGET).ifPresent(target -> {
            long near = values.get(CommissionTarget.NEAR).orElse(0L);
            boolean nearby = near > 0 && values.get(CommissionTarget.KIND).filter("mob"::equals).isPresent();
            rows.add(nearby ? Ui.row("Target", target + " · " + near + " near", Tone.SUCCESS)
                    : Ui.row("Target", target));
        });
        if (values.get(SkyMall.SHOW).orElse(false)) {
            String state = values.get(SkyMall.STATE).orElse("unknown");
            if (state.equals("stale")) {
                rows.add(Ui.row("Sky Mall", "New buff · open /hotm", Tone.WARNING));
            } else if (state.equals("active")) {
                values.get(SkyMall.LABEL).ifPresent(label -> rows.add(Ui.row("Sky Mall",
                        label + " · " + SkyblockCalendar.countdown(Duration.ofSeconds(values.get(SkyMall.LEFT).orElse(0L))) + " left",
                        values.get(SkyMall.WANTED).orElse(false) ? Tone.SUCCESS : Tone.NEUTRAL)));
            }
        }
        values.get(PickaxeAbility.ABILITY).ifPresent(ability -> {
            rows.add(values.get(PickaxeAbility.LEFT).map(left -> left > 0
                    ? Ui.row(ability, "in " + SkyblockCalendar.countdown(left)) : Ui.row(ability, "Ready", Tone.SUCCESS))
                    .orElseGet(() -> Ui.row(ability, "Selected")));
        });
        if (values.get(Fetchur.SHOW).orElse(false)) values.get(Fetchur.HAVE).ifPresent(have -> {
            long amount = values.get(Fetchur.AMOUNT).orElse(0L);
            String guess = values.get(Fetchur.SOURCE).filter("asked"::equals).isPresent() ? "" : "probably ";
            String text = guess + have + "/" + amount + " " + values.get(Fetchur.ITEM).orElse("");
            rows.add(Ui.row("Fetchur", text, have >= amount ? Tone.SUCCESS : Tone.NEUTRAL));
        });
        if (values.get(Muncher.SHOW).orElse(false)) values.get(Muncher.FOSSIL).ifPresent(name -> {
            long have = values.get(Muncher.HAVE).orElse(0L);
            String guess = values.get(Muncher.SOURCE).filter("predicted"::equals).isPresent() ? "probably " : "";
            String detail = have > 0 ? " · have " + have : values.get(Muncher.COST)
                    .map(coins -> " · " + MiningTab.compact(Math.round(coins)) + " coins").orElse("");
            rows.add(Ui.row("Muncher", guess + name + detail, have > 0 ? Tone.SUCCESS : Tone.NEUTRAL));
        });
        if (values.get(MiningDailies.KING_SHOW).orElse(false)) {
            boolean met = values.get(MiningDailies.KING_MET_TODAY).orElse(false);
            String text = met ? values.get(MiningDailies.KING_NEXT_MISSING)
                    .map(name -> "Next " + name + " in " + MiningDailies.countdown(
                            values.get(MiningDailies.KING_NEXT_MISSING_SECONDS).orElse(0L))).orElse("All met")
                    : values.get(MiningDailies.KING_TODAY).orElse("") + " · "
                            + MiningDailies.countdown(values.get(MiningDailies.KING_LEFT).orElse(0L)) + " left";
            rows.add(Ui.row("King", text));
            if (values.get(HudWidget.EXPANDED).orElse(false)) {
                rows.add(Ui.row("Kings met", values.get(MiningDailies.KINGS_MET).orElse(0L) + "/7"));
            }
        }
        if (values.get(MiningDailies.CULT_SHOW).orElse(false)) {
            boolean active = values.get(MiningDailies.CULT_ACTIVE).orElse(false);
            String time = MiningDailies.countdown(values.get(MiningDailies.CULT_SECONDS).orElse(0L));
            rows.add(Ui.row("Star Cult", active ? "now · " + time + " left" : "in " + time,
                    active ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        if (values.get(MiningDailies.GOURMAND_SHOW).orElse(false)) {
            String pool = values.get(MiningDailies.GOURMAND_LEFT).map(n -> n == 0 ? "full · " : "needs " + n + " · ").orElse("");
            long yours = values.get(MiningDailies.GOURMAND_YOURS).orElse(0L);
            long need = MiningDailies.PERSONAL_MINIMUM - yours;
            long carried = values.get(MiningDailies.GOURMAND_CARRIED).orElse(0L);
            String text = pool + "you gave " + yours + (need > 0 ? "/" + MiningDailies.PERSONAL_MINIMUM : "")
                    + (carried > 0 ? " · carrying " + carried : "");
            rows.add(Ui.row("Don Expresso", text, need > 0 ? Tone.NEUTRAL : Tone.SUCCESS));
        }
        boolean raffle = raffleRow(values, rows);
        goblinRows(values, rows);
        // Beside the commissions only: it never opens the card, and it goes once the bonus is used up.
        // On a day joined halfway, nothing is said before the first one: 0 would be a guess.
        if (values.get(Commissions.LIST).filter(t -> !t.isBlank()).isPresent()
                && (values.get(DailyCommissions.COUNT).orElse(0L) > 0 || !values.get(DailyCommissions.PARTIAL).orElse(false))) {
            values.get(DailyCommissions.LEFT).filter(n -> n > 0).ifPresent(ignored -> rows.add(Ui.row("Daily bonus",
                    (values.get(DailyCommissions.PARTIAL).orElse(false) ? "at least " : "")
                            + values.get(DailyCommissions.COUNT).orElse(0L) + "/" + BonusDay.BONUS
                            + values.get(DailyCommissions.RESET).map(s -> " · resets in "
                                    + (s < 60 ? "0m" : SkyblockCalendar.countdown(s / 60 * 60))).orElse(""))));
        }
        values.get(Commissions.SESSION).filter(n -> n > 0).ifPresent(n -> {
            long rate = values.get(Commissions.PER_HOUR).orElse(0L);
            rows.add(Ui.row("Commissions done", Span.of(Long.toString(n), ThemeTokens.TEXT),
                    Span.of(Ui.perHour(rate, Long.toString(rate)), ThemeTokens.HUD_LABEL)));
        });
        for (Powder.Type type : Powder.Type.values()) {
            values.get(type.amount()).ifPresent(amount -> {
                long rate = values.get(type.perHour()).orElse(0L);
                rows.add(rate > 0
                        ? Ui.itemRow(type.icon(), type.label() + " Powder", Span.of(MiningTab.compact(amount), ThemeTokens.TEXT),
                                Span.of(" · +" + MiningTab.compact(rate) + "/h", ThemeTokens.HUD_LABEL))
                        : Ui.itemRow(type.icon(), type.label() + " Powder", MiningTab.compact(amount)));
            });
        }
        values.get(MiningEvents.EVENT).filter(e -> !e.equals("Goblin Raid") || !values.get(Goblins.RAID_SHOW).orElse(false))
                .filter(e -> !raffle || !e.equals("Raffle"))
                .ifPresent(e -> rows.add(Ui.row(e,
                values.get(MiningEvents.LEFT).map(s -> SkyblockCalendar.rough(s) + " left").orElse("Now"))));
        if (rows.isEmpty()) {
            return Element.EMPTY;
        }
        return Ui.card(Element.EMPTY, rows);
    }
}
