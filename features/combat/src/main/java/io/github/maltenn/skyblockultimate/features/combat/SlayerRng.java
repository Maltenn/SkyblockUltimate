package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/** Owned by combat.slayer. The empty selection message needs a recording. */
final class SlayerRng {
    static final ValueKey<Double> PERCENT = ValueKey.of("slayer.rng.percent", Double.class);
    static final ValueKey<Long> LEFT = ValueKey.of("slayer.rng.bosses_left", Long.class);
    static final ValueKey<String> DROP = ValueKey.of("slayer.rng.drop", String.class);
    static final ValueKey<String> XP = ValueKey.of("slayer.rng.xp", String.class);

    private static final Map<String, String> TYPES = Map.of(
            "Revenant Horror", "zombie", "Tarantula Broodfather", "spider", "Sven Packmaster", "wolf",
            "Voidgloom Seraph", "enderman", "Inferno Demonlord", "blaze", "Riftstalker Bloodfiend", "vampire");
    private static final String NUMBER = SlayerTracker.NUMBER;
    /** Source: SkyHanni SlayerRngMeterDisplay.kt, live recording 2026-12-17; VERIFIED */
    static final TextPattern UPDATE = TextPattern.anchored("chat.combat.slayer_rng", "RNG Meter",
            "\\s*RNG Meter - (?<xp>" + NUMBER + ") Stored XP\\s*", "   RNG Meter - 12,500 Stored XP",
            "   RNG Meter - 728,269 Stored XP");
    /** Source: recording 2026-12-17 (not committed), SkyHanni SlayerRngMeterDisplay.kt; VERIFIED */
    static final TextPattern TITLE = TextPattern.of("menu.combat.slayer_rng",
            "(?<boss>[A-Za-z ]+) RNG Meter", "Revenant Horror RNG Meter");
    /** Source: recording 2026-12-17 (not committed), SkyHanni SlayerRngMeterDisplay.kt; VERIFIED */
    static final TextPattern SELECTED = TextPattern.of("menu.combat.slayer_rng_selected",
            "(?!.*NOT SELECTED).*\\bSELECTED\\b.*", "SELECTED", "▶ SELECTED!");
    /** Drops that are not selected. Source: recording 2026-12-17 (not committed), SkyHanni TestCopyRngMeterValues.kt; VERIFIED */
    static final TextPattern PROGRESS = TextPattern.of("menu.combat.slayer_rng_progress",
            "(?:Stored )?(?:Slayer )?XP: (?<xp>" + NUMBER + ")\\s*/\\s*(?<goal>" + NUMBER + ")(?: XP)?",
            "Slayer XP: 1,000/7,977", "Slayer XP: 20,625/7,917", "Slayer XP: 1.5k/2M");
    /** The selected drop: its amounts stand on the next line. Source: recording 2026-12-17 (not committed); VERIFIED */
    static final TextPattern FILLED = TextPattern.anchored("menu.combat.slayer_rng_percent", "Progress: ",
            "Progress: [\\d.,]+%", "Progress: 10.5%", "Progress: 100%");
    /**
     * SkyHanni reads this lore line by its start only (in the Catacombs RNG Meter), so the ending
     * is left open. Source: SkyHanni RngMeterInventory.kt; OBSERVED
     */
    static final TextPattern NONE = TextPattern.of("menu.combat.slayer_rng_none",
            ".*You don't have an RNG drop\\b.*", "You don't have an RNG drop selected.",
            "You don't have an RNG drop selected!");

    private final Values values;
    private final Trackers trackers;
    private final InstantSource clock;
    private final Prices prices;
    private final Alerts alerts;
    private final Triggers triggers;
    private final ValuePublisher<Double> percent;
    private final ValuePublisher<Long> left;
    private final ValuePublisher<String> drop;
    private final ValuePublisher<String> xp;
    private final Map<String, RngMeter> meters = new HashMap<>();
    private final Set<String> observed = new HashSet<>();
    private boolean identified;
    private String quest;
    private String displayed;
    private Instant expires;

    SlayerRng(FeatureContext context) {
        values = context.service(Values.class);
        trackers = context.service(Trackers.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        percent = context.own(values.publish(PERCENT));
        left = context.own(values.publish(LEFT));
        drop = context.own(values.publish(DROP));
        xp = context.own(values.publish(XP));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> reset()));
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isPresent() && !identified) {
                attachProfile();
            } else {
                reset();
            }
            identified = id.isPresent();
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), UPDATE, match -> {
            if (counting()) {
                RngMeter previous = meter(quest);
                update(quest, previous.afterBoss(number(match.group("xp")), observed.contains(quest)));
            }
        }));
        Settings settings = context.service(Settings.class);
        context.own(context.service(ChatFilter.class).add(context.featureId(), line ->
                line.contains("RNG Meter - ") && settings.get(SlayerTracker.RNG_QUIET) && counting()
                        && meter(quest).goal() > 0 && UPDATE.compiled().matcher(line).matches()
                        ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP));
        context.on(PricesUpdated.class, ignored -> {
            if (displayed != null) publish(meter(displayed));
        });
        context.scheduler().every(100, () -> {
            if (displayed != null) {
                publish(meter(displayed));
            }
        });
    }

    private void reset() {
        meters.clear();
        observed.clear();
        quest = null;
        displayed = null;
        publish(RngMeter.EMPTY);
    }

    /** The profile UUID can arrive after the sidebar, menu or even a reward. */
    private void attachProfile() {
        Map<String, RngMeter> pending = Map.copyOf(meters);
        meters.clear();
        for (String type : observed) {
            RngMeter recent = pending.get(type);
            RngMeter saved = meter(type);
            RngMeter target = recent.goal() > 0 ? recent : saved;
            RngMeter merged = new RngMeter(target.drop(), target.itemId(), recent.xp(), target.goal(),
                    saved.gained() + recent.gained(), saved.samples() + recent.samples());
            meters.put(type, merged);
            merged.save(trackers.tracker(Id.of("rng.slayer." + type)));
        }
        if (displayed != null) {
            publish(meter(displayed));
        }
    }

    /** Whether a new total in chat belongs to the quest the card shows. */
    private boolean counting() {
        return quest != null && (expires == null || !clock.instant().isAfter(expires));
    }

    void sidebar(Optional<SlayerTracker.Quest> current) {
        if (current.isEmpty()) {
            // The sidebar can clear before the reward chat arrives.
            if (expires == null) {
                expires = clock.instant().plus(SlayerProfit.AFTER_KILL);
            }
            return;
        }
        expires = null;
        String boss = current.get().boss();
        quest = TYPES.get(boss.substring(0, boss.lastIndexOf(' ')));
        if (quest == null || !quest.equals(displayed)) {
            displayed = quest;
            publish(quest == null ? RngMeter.EMPTY : meter(quest));
        }
    }

    private static long number(String value) {
        return SlayerTracker.amount(value);
    }

    private void menu(Menu menu) {
        var title = TITLE.compiled().matcher(menu.title());
        if (!title.matches()) {
            return;
        }
        String name = SlayerLevels.canonical(title.group("boss"));
        String type = TYPES.getOrDefault(name, name.toLowerCase(Locale.ROOT).replace(" slayer", ""));
        if (!TYPES.containsValue(type)) {
            return;
        }
        for (MenuItem item : menu.items()) {
            if (item.lore().stream().map(String::strip).noneMatch(SELECTED.compiled().asMatchPredicate())) {
                continue;
            }
            boolean filled = false;
            for (String line : item.lore()) {
                String text = line.strip();
                var progress = (filled ? SlayerLevelMenus.BAR : PROGRESS).compiled().matcher(text);
                filled = FILLED.compiled().matcher(text).matches();
                if (progress.matches() && number(progress.group("goal")) > 0 && !item.name().isBlank()) {
                    update(type, meter(type).select(item.name(), item.skyblockId().orElse(""),
                            number(progress.group("xp")), number(progress.group("goal"))));
                    return;
                }
            }
            return;
        }
        // An empty or partially loaded menu alone never invalidates the saved selection.
        if (menu.items().stream().flatMap(i -> i.lore().stream()).map(String::strip)
                .anyMatch(NONE.compiled().asMatchPredicate())) {
            update(type, RngMeter.EMPTY);
        }
    }

    private RngMeter meter(String type) {
        return meters.computeIfAbsent(type, key -> values.get(SkyblockValues.PROFILE_ID).isPresent()
                ? RngMeter.load(trackers.tracker(Id.of("rng.slayer." + key))) : RngMeter.EMPTY);
    }

    private void update(String type, RngMeter next) {
        RngMeter old = meter(type);
        if (next == RngMeter.EMPTY) {
            observed.remove(type);
        } else {
            observed.add(type);
        }
        meters.put(type, next);
        if (values.get(SkyblockValues.PROFILE_ID).isPresent() && !old.equals(next)) {
            next.save(trackers.tracker(Id.of("rng.slayer." + type)));
        }
        displayed = type;
        publish(next);
        double before = next.drop().equals(old.drop()) && next.goal() == old.goal() ? old.percent() : 0;
        boolean full = next.percent() >= 100;
        if (full ? before < 100 : next.percent() >= 90 && before < 90) {
            triggers.fire(Id.of(full ? "slayer.rng.full" : "slayer.rng.near"),
                    Map.of("type", type, "drop", next.drop(), "percent", next.percent()));
            alerts.line(next.drop() + (full ? " meter full!" : " meter at 90%"), 4);
            if (full) alerts.sound(Alerts.Sound.BELL);
        }
    }

    private void publish(RngMeter meter) {
        if (meter.goal() <= 0) {
            percent.clear();
            left.clear();
            drop.clear();
            xp.clear();
            return;
        }
        percent.set(meter.percent());
        if (meter.bossesLeft() < 0) {
            left.clear();
        } else {
            left.set(meter.bossesLeft());
        }
        xp.set(String.format(Locale.ROOT, "%,d/%,d XP", meter.xp(), meter.goal()));
        OptionalDouble price = meter.itemId().isEmpty() ? OptionalDouble.empty() : prices.worthOf(meter.itemId());
        if (price.isEmpty()) {
            price = prices.idForName(meter.drop()).map(prices::worthOf).orElse(OptionalDouble.empty());
        }
        drop.set(new SlayerProfit.Drop(meter.drop(), 1, price).label()
                + (price.isPresent() && prices.valuation() == Valuation.NPC ? " NPC" : ""));
    }

    static String estimate(long bosses, long rate) {
        if (bosses == 0) {
            return "Full";
        }
        String count = "~" + bosses + (bosses == 1 ? " boss" : " bosses");
        if (rate <= 0) {
            return count;
        }
        long minutes = (long) Math.ceil(bosses * 60.0 / rate);
        return count + " · ~" + (minutes >= 60 ? minutes / 60 + "h " : "") + minutes % 60 + "m";
    }

    static void rows(List<Element> rows, ValueReader values, long rate) {
        values.get(PERCENT).ifPresent(p -> {
            rows.add(Ui.row("RNG meter", values.get(DROP).orElse("")));
            rows.add(Ui.row("Meter " + values.get(XP).orElse("XP"), String.format(Locale.ROOT, "%.1f%%", Math.floor(p * 10) / 10)));
            rows.add(Ui.meter((float) (p / 100)));
            values.get(LEFT).ifPresent(n -> rows.add(Ui.row("Full in", estimate(n, rate))));
        });
    }
}
