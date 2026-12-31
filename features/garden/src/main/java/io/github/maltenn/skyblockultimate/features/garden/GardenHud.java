package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * One Garden panel over the other Garden features' values: pests, visitors, composter and the next
 * contest. A line is left out while its feature is off or its widget is not in the tab list.
 */
@RegisterFeature(id = "garden.hud", islands = {"garden"})
public final class GardenHud implements Feature {
    /** The pests' symbol (round 5: symbols over words); SkyBlock's pests are small vermin. */
    static final String PEST_ICON = "SKYBLOCK_PEST";
    /** The coin symbol before a profit. */
    static final String COIN_ICON = Ui.COIN;
    /** The price sources' short names on the card, in {@link FarmingRate#SOURCES} order. */
    static final List<String> SOURCE_NAMES = List.of("Insta", "Order", "NPC");

    /** False while the feature with these rows is off. Its values stay, as other features read them. */
    static final ValueKey<Boolean> PESTS_VISIBLE = ValueKey.of("garden.hud_pests_visible", Boolean.class);
    static final ValueKey<Boolean> VISITORS_VISIBLE = ValueKey.of("garden.hud_visitors_visible", Boolean.class);
    static final ValueKey<Boolean> CONTEST_VISIBLE = ValueKey.of("garden.hud_contest_visible", Boolean.class);
    static final ValueKey<Boolean> FARMING_VISIBLE = ValueKey.of("garden.hud_farming_visible", Boolean.class);

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        follow(context, PESTS_VISIBLE, "garden.pests.enabled");
        follow(context, VISITORS_VISIBLE, "garden.visitors.enabled");
        follow(context, CONTEST_VISIBLE, "garden.contest.enabled");
        follow(context, FARMING_VISIBLE, "garden.farming.enabled");
        Hud hud = context.service(Hud.class);
        context.own(hud.add(HudWidget.builder("garden.hud")
                .name("hud.garden.panel")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f))
                .content(values -> content(values, hud.switchedOn(Id.of("garden.contest_medals"))))
                // On screen for things to do. Farming alone shows nothing: its rates wait for the details key.
                .happening(values -> happening(values, hud.switchedOn(Id.of("garden.contest_medals"))))
                .activity(Pests.ALIVE, PestFinder.GUESS_PLOT, Visitors.COUNT, FarmingTool.STATE)
                .preview(FarmingTool.STATE, "ok")
                .preview(FarmingTool.NEEDED, "Melon Dicer")
                .preview(FarmingTool.CROP_ICON, "melon_slice")
                .preview(FarmingRate.CROP, "Wheat")
                .preview(FarmingRate.CROP_ICON, "wheat")
                .preview(FarmingRate.PER_HOUR, 77_000L)
                .preview(FarmingRate.PER_SECOND_TENTHS, 214L)
                .preview(FarmingRate.COINS_PER_HOUR, 462_000L)
                .preview(FarmingRate.TIER, 10L)
                .preview(FarmingRate.PERCENT, 50.0)
                .preview(FarmingRate.LEFT, 3250L)
                .preview(FarmingRate.ETA, 152L)
                .preview(FarmingRate.BEST, "Carrot in 1m 30s")
                .preview(Pests.ALIVE, 4L)
                .preview(Fortune.PENALTY, 5L)
                .preview(Pests.PLOTS, "3, 5, 13")
                .preview(Pests.COOLDOWN, "1m 30s")
                .preview(Visitors.COUNT, 3L)
                .preview(Visitors.FULL, false)
                .preview(Visitors.NEXT, "4m 12s")
                .preview(Composter.TIME_LEFT, "2h 5m")
                .preview(Composter.ORGANIC_MATTER, 12_000L)
                .preview(Composter.FUEL, 220_000L)
                .preview(ComposterCost.PROFIT_PER_HOUR, 212_000.0)
                .preview(ComposterCost.EMPTY_IN, 11_400L)
                .preview(ComposterCost.LOW, false)
                .preview(ComposterCost.LEVELS_KNOWN, true)
                .preview(Greenhouse.NEXT_STAGE, 6020L)
                .preview(Greenhouse.READY, false)
                .preview(ContestWatch.CROPS, "Mushroom, Carrot, Pumpkin")
                .preview(ContestWatch.STARTS_IN, 540L)
                .preview(ContestWatch.RUNNING, false)
                // Round 5: a click in the open chat cycles the price the profit counts at.
                .onClick(() -> settings.set(FarmingRate.PRICE_SOURCE,
                        FarmingRate.clicked(settings, context.service(Prices.class))))
                .build()));
    }

    private static void follow(FeatureContext context, ValueKey<Boolean> key, String feature) {
        Settings settings = context.service(Settings.class);
        var visible = context.own(context.service(Values.class).publish(key));
        var enabled = Setting.toggle(feature, true);
        visible.set(settings.get(enabled));
        context.own(settings.onChange(enabled, visible::set));
    }

    private static <T> Optional<T> shown(ValueReader values, ValueKey<Boolean> visible, ValueKey<T> key) {
        return values.get(visible).orElse(true) ? values.get(key) : Optional.empty();
    }

    static boolean happening(ValueReader values) {
        return happening(values, false);
    }

    /**
     * Whether something on the Garden needs the player now: pests, a wrong tool, a full queue, a medal still to reach.
     *
     * @param medals whether the contest card of its own is on, which says what the contest needs
     */
    static boolean happening(ValueReader values, boolean medals) {
        return shown(values, VISITORS_VISIBLE, Visitors.FULL).orElse(false) || !medals && contestNeed(values).isPresent()
                || shown(values, PESTS_VISIBLE, Pests.ALIVE).orElse(0L) > 0
                || values.get(PestWarp.HINT_PLOT).isPresent() || values.get(PestWarp.HINT_BACK).isPresent()
                || values.get(ComposterCost.LOW).orElse(false) || toolWarning(values)
                || values.get(Sprays.ENDED).isPresent() || values.get(ContestPrep.MISSING).isPresent();
    }

    private static boolean toolWarning(ValueReader values) {
        String state = values.get(FarmingTool.STATE).orElse("");
        return state.equals("wrong") || state.equals("no_tool");
    }

    /** A Jacob's contest is running and the player is farming in it. */
    static boolean inContest(ValueReader values) {
        return values.get(ContestWatch.RUNNING).orElse(false) && values.get(FarmingRate.CROP).isPresent();
    }

    /** What the medal the player goes for still takes, while a contest runs and they farm in it. */
    private static Optional<Element> contestNeed(ValueReader values) {
        if (!inContest(values)) return Optional.empty();
        return values.get(ContestMedals.CARD).filter(c -> c.target() != null && c.gap() > 0)
                .map(c -> Ui.row("To " + c.target().title(), "~" + compact(c.gap()) + " crops"));
    }

    /** Where the next pests are: "plot 5, 48 m". */
    private static Optional<String> next(ValueReader values) {
        return values.get(PestFinder.NEXT_PLOT).map(name -> {
            long distance = values.get(PestFinder.NEXT_DISTANCE).orElse(0L);
            return "plot " + name + ", " + (distance == 0 ? "here" : distance + " m");
        });
    }

    static Element content(ValueReader values) {
        return content(values, false);
    }

    static Element content(ValueReader values, boolean medals) {
        // No title (the sidebar names the island). Closed, the card holds only what there is to do;
        // rates, progress and countdowns wait for the details key or the pointer.
        List<Element> lines = new ArrayList<>();
        Optional<Long> pests = shown(values, PESTS_VISIBLE, Pests.ALIVE);
        // "Pests 0" is not news (round 4): the row shows only while pests are alive. Round 8: an icon
        // never stands alone for a number, the row says what it counts.
        pests.filter(n -> n > 0).ifPresent(n -> {
            String loss = Pests.loss(values);
            lines.add(Ui.itemRow(PEST_ICON, "Pests", n + next(values).map(at -> " · " + at).orElse("") + loss, loss.isEmpty() ? Tone.WARNING : Tone.DANGER));
        });
        values.get(Sprays.ENDED).ifPresent(p -> lines.add(Ui.row("Spray ended", p, Tone.WARNING)));
        if (values.get(Greenhouse.READY).orElse(false)) {
            lines.add(Ui.row("Greenhouse", "Ready", Tone.SUCCESS));
        }
        boolean hovered = values.get(HudWidget.HOVERED).orElse(false);
        boolean expanded = values.get(HudWidget.EXPANDED).orElse(false) || hovered;
        // A standalone content reader has no HUD key state and shows the whole card.
        boolean whole = expanded || values.get(HudWidget.EXPANDED).isEmpty();
        if (expanded) sprayDetails(values, lines, hovered);
        if (toolWarning(values)) {
            lines.add(values.get(FarmingTool.CROP_ICON)
                    .map(icon -> Ui.itemRow(icon, "Tool", values.get(FarmingTool.NEEDED).orElse("Wrong crop"), Tone.WARNING))
                    .orElseGet(() -> Ui.row("Tool", "Wrong crop", Tone.WARNING)));
        } else if (values.get(FarmingTool.STATE).orElse("").equals("generic")
                && values.get(FarmingTool.GENERIC_HINT).orElse(false)) {
            values.get(FarmingTool.NEEDED).ifPresent(tool -> lines.add(Ui.row("Tool", tool)));
        }
        if (!medals) contestNeed(values).ifPresent(lines::add);
        Optional<String> crop = whole ? shown(values, FARMING_VISIBLE, FarmingRate.CROP) : Optional.empty();
        crop.ifPresent(name -> {
            Span rate = new Span(compact(values.get(FarmingRate.PER_HOUR).orElse(0L)), ThemeTokens.TEXT, true);
            lines.add(values.get(FarmingRate.CROP_ICON).map(icon -> Ui.itemRow(icon, name + "/h", rate))
                    .orElseGet(() -> Ui.row(name + "/h", rate)));
        });
        // The profit says what it is per hour (round 5); hovered in the open chat it shows which
        // price it counts at, and a click switches it.
        crop.flatMap(c -> values.get(FarmingRate.INCOME).or(() -> values.get(FarmingRate.COINS_PER_HOUR)))
                .filter(c -> c > 0).ifPresent(c -> {
            Element profit = Ui.itemRow(COIN_ICON, "Profit/h", new Span(compact(c), ThemeTokens.TEXT, true));
            if (hovered) {
                // One line with its strip under it, so the open card never folds the strip away.
                int chosen = Math.max(0, FarmingRate.SOURCES.indexOf(values.get(FarmingRate.SOURCE).orElse("")));
                profit = new Element.Flow(false, List.of(profit, new Element.Flow(true, List.of(
                        new Element.Flex(new Element.Spacer(0, 0), 1), Ui.choices(SOURCE_NAMES, chosen)), 0,
                        Align.CENTER)), Ui.ROW_GAP, Align.STRETCH);
            }
            lines.add(profit);
        });
        if (expanded && crop.isPresent()) values.get(FarmingRate.SPLIT).ifPresent(split -> {
            List<Element> rows = new ArrayList<>();
            // Show gross alongside the negative row so the visible lines add up to the net total.
            boolean wheat = crop.get().equals("Wheat");
            income(rows, crop.get(), wheat ? split.crop() : beforePlanting(split.crop(), split.replanting()));
            income(rows, "Bountiful", split.bountiful());
            income(rows, "Mooshroom Cow", split.mooshroom());
            income(rows, "Seeds", wheat ? beforePlanting(split.seeds(), split.replanting()) : split.seeds());
            if (split.replanting() > 0) rows.add(Ui.row("Replanting", "−" + compact(split.replanting()) + "/h"));
            income(rows, "Rare crops", split.rare());
            for (String item : split.missing()) rows.add(Ui.row(item, "No price", Tone.WARNING));
            if (!rows.isEmpty()) lines.add(new Element.Flow(false, rows, Ui.ROW_GAP, Align.STRETCH));
        });
        if (whole && inContest(values) && values.get(ContestMedals.CARD).isEmpty()) {
            lines.add(Ui.row("Contest", "Now", Tone.SUCCESS));
        }
        if (whole) farmingProgress(values, lines);
        boolean full = shown(values, VISITORS_VISIBLE, Visitors.FULL).orElse(false);
        if (whole || full) visitors(values, lines, full, whole);
        next(values).ifPresentOrElse(at -> {
            // Said in the row at the top, unless that one is switched off.
            if (pests.filter(n -> n > 0).isEmpty()) lines.add(Ui.row("Next pests", at, Tone.WARNING));
        }, () -> pests.ifPresent(n -> values.get(Pests.PLOTS).filter(p -> n > 0 && !p.isBlank())
                .ifPresentOrElse(p -> lines.add(Ui.row("Pests in plots", p)), () -> {
                    if (whole) pestCooldown(values, lines);
                })));
        values.get(PestWarp.HINT_PLOT).ifPresent(name ->
                lines.add(Ui.row("Warp key", "Plot " + name)));
        values.get(PestWarp.HINT_BACK).ifPresent(ignored -> lines.add(Ui.row("Warp key", "Garden spawn")));
        values.get(PestFinder.GUESS_PLOT).ifPresent(name -> lines.add(Ui.row("Pest trail",
                "Plot " + name + " · " + values.get(PestFinder.GUESS_DISTANCE).orElse(0L) + " m")));
        if (whole && !expanded) sprayDetails(values, lines, true);
        values.get(Composter.TIME_LEFT).filter(t -> whole || Composter.inactive(t)).ifPresent(t -> {
            boolean inactive = Composter.inactive(t);
            // The tab's Time Left is the compost being made now, not how long the fuel lasts.
            lines.add(inactive ? Ui.row("Composter", t, Tone.WARNING) : Ui.row("Next compost", "in " + t));
            if (!whole) return;
            values.get(Composter.ORGANIC_MATTER).ifPresent(m -> lines.add(Ui.row("Organic matter", compact(m))));
            values.get(Composter.FUEL).ifPresent(f -> lines.add(Ui.row("Compost fuel", compact(f))));
        });
        String base = values.get(ComposterCost.LEVELS_KNOWN).orElse(true) || !whole ? "" : " without upgrades";
        values.get(ComposterCost.PROFIT_PER_HOUR).filter(p -> whole).ifPresent(p -> lines.add(Ui.itemRow(COIN_ICON, "Compost profit/h",
                Span.of(ComposterQuote.signed(p) + base, (p < 0 ? Tone.DANGER : Tone.SUCCESS).text()))));
        // Nothing left to work with: the row above says that it stands still.
        boolean low = values.get(ComposterCost.LOW).orElse(false);
        values.get(ComposterCost.EMPTY_IN).filter(s -> s > 0 && (whole || low)).ifPresent(s -> lines.add(Ui.row("Composter empty in",
                SkyblockCalendar.countdown(Duration.ofSeconds(s)) + base,
                low ? Tone.WARNING : Tone.NEUTRAL)));
        if (whole && values.get(Greenhouse.READY).filter(r -> !r).isPresent()) {
            values.get(Greenhouse.NEXT_STAGE).ifPresent(s -> lines.add(Ui.row("Greenhouse growth in",
                    SkyblockCalendar.countdown(Duration.ofSeconds(s)))));
        }
        shown(values, CONTEST_VISIBLE, ContestWatch.CROPS).filter(c -> !c.isBlank()).ifPresent(c -> {
            String when = values.get(ContestWatch.STARTS_IN)
                    .map(s -> "in " + (s < 60 ? "<1m" : SkyblockCalendar.countdown(Duration.ofSeconds(s / 60 * 60)))).orElse(null);
            // While one runs the widget lists its own crops and has no start time.
            boolean now = values.get(ContestWatch.RUNNING).orElse(false) && values.get(ContestWatch.STARTS_IN).isEmpty();
            if (whole) lines.add(CropIcons.row(now ? "Contest crops" : "Next contest", List.of(c.split(", ")), when));
            values.get(ContestPrep.MISSING).ifPresent(text -> lines.add(Ui.row("Before it starts", text, Tone.WARNING)));
        });
        values.get(SeasonPerk.PERK).filter(p -> whole).ifPresent(perk -> lines.add(Ui.row(values.get(SeasonPerk.SEASON).orElse("Season")
                + values.get(SeasonPerk.LEFT).map(s -> " · " + SkyblockCalendar.countdown(Duration.ofSeconds(s))
                + " left").orElse(""), perk)));
        if (lines.isEmpty()) {
            return Element.EMPTY;
        }
        return Ui.card(Element.EMPTY, lines);
    }

    private static void farmingProgress(ValueReader values, List<Element> lines) {
        shown(values, FARMING_VISIBLE, FarmingRate.TIER).ifPresent(tier -> {
            long left = values.get(FarmingRate.LEFT).orElse(0L);
            String eta = values.get(FarmingRate.ETA)
                    .map(s -> " · " + SkyblockCalendar.countdown(Duration.ofSeconds(s)) + " left").orElse("");
            lines.add(left == 0 ? Ui.row("Crop tier", tier + " · max")
                    : Ui.row("To tier " + (tier + 1), String.format(Locale.ROOT, "%,d crops", left) + eta));
            values.get(FarmingRate.PERCENT).ifPresent(p -> lines.add(Ui.meter(p.floatValue() / 100)));
        });
        values.get(FarmingRate.MUSHROOM_TIER).ifPresent(tier -> lines.add(Ui.row("Mushroom to tier " + tier,
                values.get(FarmingRate.MUSHROOM_ETA).map(s -> SkyblockCalendar.countdown(Duration.ofSeconds(s)) + " left")
                        .orElse(""))));
        values.get(MilestoneAlert.GOAL_TIER).ifPresent(goal -> lines.add(Ui.row("To goal " + goal,
                String.format(Locale.ROOT, "%,d crops", values.get(MilestoneAlert.GOAL_LEFT).orElse(0L))
                        + values.get(MilestoneAlert.GOAL_ETA)
                        .map(s -> " · " + SkyblockCalendar.countdown(Duration.ofSeconds(s)) + " left").orElse(""))));
        shown(values, FARMING_VISIBLE, FarmingRate.BEST).ifPresent(hint -> lines.add(Ui.row("Fastest tier", hint)));
    }

    private static void visitors(ValueReader values, List<Element> lines, boolean full, boolean whole) {
        shown(values, VISITORS_VISIBLE, Visitors.COUNT).ifPresent(n -> {
            lines.add(Ui.row("Visitors", full ? n + " · full" : Long.toString(n), full ? Tone.WARNING : Tone.NEUTRAL));
            if (!whole) return;
            if (!full) {
                // The line can also say that visitors are not unlocked: only a time belongs here.
                values.get(Visitors.NEXT).filter(t -> GardenTab.seconds(t).isPresent())
                        .ifPresent(t -> lines.add(Ui.row("Next visitor in", t)));
                values.get(Visitors.FULL_IN).ifPresent(s -> lines.add(Ui.row("Queue full in",
                        "~" + SkyblockCalendar.countdown(Duration.ofSeconds(s)))));
            } else {
                values.get(Visitors.BEHIND_IN).ifPresent(s -> lines.add(s == 0
                        ? Ui.row("Next visitor", "Waiting for room", Tone.WARNING)
                        : Ui.row("Next one due in", "~" + SkyblockCalendar.countdown(Duration.ofSeconds(s)))));
            }
        });
    }

    private static void pestCooldown(ValueReader values, List<Element> lines) {
        Optional<Long> left = values.get(PestCooldown.READY_IN);
        String text = values.get(Pests.COOLDOWN).orElse("");
        if (left.filter(s -> s == 0).isPresent() || PestClock.ready(text)) {
            lines.add(Ui.itemRow(PEST_ICON, "Pests", "Can spawn"));
        } else if (left.isPresent()) {
            lines.add(Ui.row("Next pest in", SkyblockCalendar.countdown(Duration.ofSeconds(left.get()))));
        } else if (!text.isEmpty()) {
            lines.add(Ui.row("Next pest in", text));
        }
        if (!values.get(PestCooldown.PACE_SHOWN).orElse(false)) return;
        values.get(PestCooldown.AVERAGE).ifPresent(seconds -> lines.add(Ui.row("Pests every",
                "~" + SkyblockCalendar.countdown(Duration.ofSeconds(seconds)))));
        values.get(PestCooldown.MEASURED).ifPresent(seconds -> lines.add(Ui.row("Your cooldown",
                SkyblockCalendar.countdown(Duration.ofSeconds(seconds)))));
    }

    private static FarmIncome.Part beforePlanting(FarmIncome.Part part, long cost) {
        return cost > 0 ? new FarmIncome.Part(part.coins() + cost, true) : part;
    }

    private static void income(List<Element> rows, String name, FarmIncome.Part part) {
        if (part.coins() > 0) rows.add(Ui.row(name, (part.estimated() ? "~" : "") + compact(part.coins())));
    }

    private static void sprayDetails(ValueReader values, List<Element> lines, boolean allPlots) {
        values.get(GardenLevel.ROW).ifPresent(text -> lines.add(Ui.value(text)));
        Sowdust.rows(values, lines);
        GardenStereo.row(values, lines);
        values.get(Mantid.STACKS).filter(n -> n > 0).ifPresent(n -> {
            long seconds = values.get(Mantid.NEXT).orElse(0L);
            long group = values.get(Mantid.COUNT).orElse(0L);
            if (seconds > 0 && group > 0) {
                String time = SkyblockCalendar.countdown(seconds);
                lines.add(Ui.row("Mantid", n + "/20 · " + group + (group == 1 ? " ends in " : " end in ") + time));
            }
        });
        values.get(Sprays.DETAILS).ifPresent(d -> {
            List<Element> rows = new ArrayList<>();
            values.get(Sprays.SPRAY_MATERIAL).ifPresentOrElse(material -> {
                long left = values.get(Sprays.SPRAY_LEFT).orElse(0L);
                rows.add(Ui.row("Spray", material + " · " + Sprays.time(left) + " left",
                        left <= d.lead() ? Tone.WARNING : Tone.NEUTRAL));
                if (!values.get(Sprays.SPRAY_ADVICE_STATE).orElse("").equals("ok")) {
                    values.get(Sprays.SPRAY_PESTS).ifPresent(p -> rows.add(Ui.row("Attracts", p)));
                }
            }, () -> {
                if (d.unsprayed()) rows.add(Ui.row("Spray", "None"));
            });
            values.get(Sprays.REPELLENT_LEFT).ifPresent(left -> {
                String tier = values.get(Sprays.REPELLENT_TIER).orElse("").equals("max") ? "MAX" : "Regular";
                rows.add(Ui.row("Repellent", tier + " · " + Sprays.time(left) + " left",
                        left <= d.lead() ? Tone.WARNING : Tone.NEUTRAL));
            });
            d.advice().ifPresent(a -> {
                Tone tone = switch (values.get(Sprays.SPRAY_ADVICE_STATE).orElse("")) {
                    case "ok" -> Tone.SUCCESS;
                    case "wrong" -> Tone.WARNING;
                    default -> Tone.NEUTRAL;
                };
                String cost = a.price().isPresent() ? " · " + compact(Math.round(a.price().getAsDouble())) + " coins" : "";
                rows.add(Ui.row("Spray for " + a.goal(), a.material() + cost, tone));
                rows.add(Ui.row(a.material(), a.pests()));
            });
            if (!d.plots().isEmpty()) {
                rows.add(Ui.row(d.plots().size() == 1 ? "Sprayed plot" : d.plots().size() + " sprayed plots", d.plots().getFirst()));
            }
            if (allPlots) {
                for (int i = 1; i < d.plots().size(); i++) rows.add(Ui.row("Sprayed", d.plots().get(i)));
            }
            if (!rows.isEmpty()) lines.add(new Element.Flow(false, rows, Ui.ROW_GAP, Align.STRETCH));
        });
    }

    static String compact(long n) {
        return ShortNumber.of(n);
    }
}
