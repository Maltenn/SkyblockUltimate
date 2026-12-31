package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.RngMeter;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * Owned by combat.slayer. No drop is selected when a menu says so in words, or when the meter's own page offers drops
 * and none of them is selected, as SkyHanni's SlayerRngMeterDisplay.kt reads it. How the RNG Meter button looks then
 * needs a recording.
 */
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
    /** Under every other drop. Source: recording 2026-12-17 (not committed); VERIFIED */
    static final TextPattern SELECTABLE = TextPattern.of("menu.combat.slayer_rng_selectable", "Click to select!",
            "Click to select!");
    /** Drops that are not selected. Source: recording 2026-12-17 (not committed), SkyHanni TestCopyRngMeterValues.kt; VERIFIED */
    static final TextPattern PROGRESS = TextPattern.of("menu.combat.slayer_rng_progress",
            "(?:Stored )?(?:Slayer )?XP: (?<xp>" + NUMBER + ")\\s*/\\s*(?<goal>" + NUMBER + ")(?: XP)?",
            "Slayer XP: 1,000/7,977", "Slayer XP: 20,625/7,917", "Slayer XP: 1.5k/2M");
    /** The selected drop: its amounts stand on the next line. Source: recording 2026-12-17 (not committed); VERIFIED */
    static final TextPattern FILLED = TextPattern.anchored("menu.combat.slayer_rng_percent", "Progress: ",
            "Progress: [\\d.,]+%", "Progress: 10.5%", "Progress: 100%");
    /** Above the drop's name on that button. Source: our 2026-12-17 recording; OBSERVED */
    static final TextPattern CHOSEN = TextPattern.of("menu.combat.slayer_rng_chosen", "Selected Drop", "Selected Drop");
    /** In place of the drop's name. no reference; UNVERIFIED */
    static final TextPattern NOTHING = TextPattern.of("menu.combat.slayer_rng_nothing", "(?i)None!?", "None");
    /** Source: SkyHanni SlayerRngMeterDisplay.kt; OBSERVED */
    static final TextPattern CHANGED = TextPattern.anchored("chat.combat.slayer_rng_changed", "RNG Meter to drop",
            "You set your (?<boss>[A-Za-z ]+) RNG Meter to drop .+!",
            "You set your Revenant Horror RNG Meter to drop Matcha Dye!");
    /**
     * SkyHanni reads this lore line by its start only (in the Catacombs RNG Meter), so the ending
     * is left open. Source: SkyHanni RngMeterInventory.kt; OBSERVED
     */
    static final TextPattern NONE = TextPattern.of("menu.combat.slayer_rng_none",
            ".*You don't have an RNG drop\\b.*", "You don't have an RNG drop selected.",
            "You don't have an RNG drop selected!");

    /** The line says it once, then waits a day. */
    static final long REPEAT_MILLIS = 24 * 60 * 60 * 1000L;
    private static final String NONE_LABEL = "none";
    private static final String TOLD_LABEL = "none_told";

    private final Values values;
    private final Settings settings;
    private final Trackers trackers;
    private final InstantSource clock;
    private final Prices prices;
    private final Alerts alerts;
    private final Tracker kills;
    private final Triggers triggers;
    private final ValuePublisher<Double> percent;
    private final ValuePublisher<Long> left;
    private final ValuePublisher<String> drop;
    private final ValuePublisher<String> xp;
    /** Carry only menu confirmation across a transfer. XP and the goal come from the new profile tracker. */
    private static final WarpMemory<Set<String>> CONFIRMED = new WarpMemory<>(HashSet::new, WarpMemory.TRANSFER_MILLIS);
    private Set<String> confirmed;
    private final Map<String, ValuePublisher<RngMeter>> live = new HashMap<>();
    private final Map<String, RngMeter> meters = new HashMap<>();
    private final Set<String> observed = new HashSet<>();
    /** What a menu proved since we started: true for no drop selected. Without an entry the profile's label counts. */
    private final Map<String, Boolean> none = new HashMap<>();
    private final Map<String, Long> told = new HashMap<>();
    private boolean identified;
    private String quest;
    private Tier fighting;
    /** The meter page the card beside it was made for. */
    private Menu choiceMenu;
    private Element choice = Element.EMPTY;
    private String displayed;
    private Instant expires;

    SlayerRng(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        trackers = context.service(Trackers.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        kills = trackers.tracker(SlayerKills.TRACKER);
        triggers = context.service(Triggers.class);
        for (String type : TYPES.values()) live.put(type, context.own(values.publish(RngMeter.current(type))));
        confirmed = CONFIRMED.open(context, fresh -> {
            confirmed = fresh;
            live.values().forEach(ValuePublisher::clear);
        });
        percent = context.own(values.publish(PERCENT));
        left = context.own(values.publish(LEFT));
        drop = context.own(values.publish(DROP));
        xp = context.own(values.publish(XP));
        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty()) choiceMenu = null;
            event.menu().ifPresent(this::menu);
        });
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> reset()));
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        if (identified) restoreConfirmed();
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
                RngMeter next = previous.afterBoss(number(match.group("xp")), observed.contains(quest));
                observed.add(quest);
                store(quest, next);
                if (confirmed.contains(quest)) live.get(quest).set(next);
                show(quest);
                crossed(quest, previous, next);
                remind(quest);
            }
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CHANGED, match -> {
            String type = type(match.group("boss") + " RNG Meter");
            if (type != null) {
                forget(type);
                selection(type, false);
            }
        }));
        context.own(context.service(ChatFilter.class).add(context.featureId(), line ->
                settings.get(SlayerTracker.RNG_HIDE_CHAT) && quest != null && quest.equals(displayed)
                        && line.contains("RNG Meter") && meter(quest).goal() > 0
                        && UPDATE.compiled().matcher(line).matches()
                        ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP));
        context.own(context.service(MenuPanels.class).add(context.featureId(),
                contents -> contents.menu().isEmpty() ? Element.EMPTY : panel(contents.menu().get())));
        context.on(PricesUpdated.class, ignored -> {
            choiceMenu = null;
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
        none.clear();
        told.clear();
        quest = null;
        fighting = null;
        choiceMenu = null;
        displayed = null;
        publish(RngMeter.EMPTY);
    }

    /** The profile UUID can arrive after the sidebar, menu or even a reward. */
    private void attachProfile() {
        Map<String, RngMeter> pending = Map.copyOf(meters);
        meters.clear();
        Set<String> read = new HashSet<>(observed);
        read.addAll(none.keySet());
        for (String type : read) {
            RngMeter recent = pending.getOrDefault(type, RngMeter.EMPTY);
            RngMeter saved = meter(type);
            boolean unselected = none.getOrDefault(type, false);
            RngMeter target = unselected || recent.goal() > 0 ? recent : saved;
            long xp = observed.contains(type) ? recent.xp() : saved.xp();
            RngMeter measured = recent.samples() > 0 ? recent : saved;
            RngMeter merged = new RngMeter(target.drop(), target.itemId(), xp, target.goal(),
                    measured.gained(), measured.samples());
            meters.put(type, merged);
            merged.save(tracker(type));
        }
        restoreConfirmed();
        Map.copyOf(none).forEach(this::selection);
        told.forEach((type, at) -> tracker(type).setLabel(TOLD_LABEL, Long.toString(at)));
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
        fighting = Tier.parse(boss);
        if (quest == null || !quest.equals(displayed)) {
            displayed = quest;
            publish(quest == null ? RngMeter.EMPTY : meter(quest));
        }
    }

    private static long number(String value) {
        return SlayerTracker.amount(value);
    }

    private void menu(Menu menu) {
        String type = type(menu.title());
        boolean read = false;
        if (type == null || !page(menu, type)) {
            boolean known = false;
            for (MenuItem item : menu.items()) {
                String button = type(item.name());
                if (button != null && (type == null || type.equals(button))) {
                    known |= button(button, item);
                    read = true;
                }
            }
            // A search can leave the selected drop out, but the meter on the same page still names it.
            if (type != null && read && !known && offers(menu)) {
                unselected(type);
            }
        }
        // Maddox's menu shows other bosses' meters too: only the meter's own menu brings its rows up.
        if (type != null && (meter(type).goal() > 0 || none.getOrDefault(type, false))) {
            show(type);
        } else if (read && displayed != null) {
            publish(meter(displayed));
        }
    }

    /** The slayer type of a "Revenant Horror RNG Meter" title or button; null for anything else. */
    private static String type(String text) {
        if (!text.contains("RNG Meter")) {
            return null;
        }
        var title = TITLE.compiled().matcher(text.strip());
        if (!title.matches()) {
            return null;
        }
        String name = SlayerLevels.canonical(title.group("boss"));
        String type = TYPES.getOrDefault(name, name.toLowerCase(Locale.ROOT).replace(" slayer", ""));
        return TYPES.containsValue(type) ? type : null;
    }

    private static boolean offers(Menu menu) {
        return menu.items().stream().flatMap(item -> item.lore().stream()).map(String::strip)
                .anyMatch(SELECTABLE.compiled().asMatchPredicate());
    }

    /** The button to the meter: its lore names the selected drop, or says that there is none. False when it does neither. */
    private boolean button(String type, MenuItem item) {
        List<String> lore = item.lore().stream().map(String::strip).toList();
        int chosen = 0;
        while (chosen < lore.size() && !CHOSEN.compiled().matcher(lore.get(chosen)).matches()) {
            chosen++;
        }
        if (chosen == lore.size()) {
            // Without a "Selected Drop" part the selection is unknown, not empty: only words prove that.
            if (lore.stream().anyMatch(NONE.compiled().asMatchPredicate())) {
                unselected(type);
                return true;
            }
            return false;
        }
        String name = chosen + 1 < lore.size() ? lore.get(chosen + 1) : "";
        if (NOTHING.compiled().matcher(name).matches()) {
            unselected(type);
            return true;
        }
        Matcher progress = progress(lore.subList(chosen, lore.size()));
        if (progress != null && !name.isEmpty()) {
            select(type, name, "", progress);
        }
        // A name we cannot read the progress of is still a drop.
        return !name.isEmpty();
    }

    /** The stored XP and the goal: in one line, or under the "Progress" line of the selected drop. */
    private static Matcher progress(List<String> lore) {
        boolean filled = false;
        for (String line : lore) {
            String text = line.strip();
            Matcher progress = (filled ? SlayerLevelMenus.BAR : PROGRESS).compiled().matcher(text);
            if (progress.matches()) {
                return progress;
            }
            filled = FILLED.compiled().matcher(text).matches();
        }
        return null;
    }

    private void restoreConfirmed() {
        for (String type : confirmed) live.get(type).set(meter(type));
    }

    private boolean select(String type, String name, String id, Matcher progress) {
        long goal = number(progress.group("goal"));
        if (goal <= 0) {
            return false;
        }
        RngMeter old = meter(type);
        String known = id.isEmpty() && old.drop().equals(name) ? old.itemId() : id;
        observed.add(type);
        RngMeter next = old.select(name, known, number(progress.group("xp")), goal);
        store(type, next);
        confirmed.add(type);
        live.get(type).set(next);
        selection(type, false);
        return true;
    }

    private void forget(String type) {
        confirmed.remove(type);
        live.get(type).clear();
    }

    private void unselected(String type) {
        forget(type);
        store(type, meter(type).unselected());
        selection(type, true);
    }

    /** Remembers whether a drop is selected. A new selection also lets the next empty one be said at once. */
    private void selection(String type, boolean empty) {
        none.put(type, empty);
        if (!empty) {
            told.remove(type);
        }
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) {
            Tracker tracker = tracker(type);
            if (empty) {
                tracker.setLabel(NONE_LABEL, "1");
            } else {
                tracker.removeLabel(NONE_LABEL);
                tracker.removeLabel(TOLD_LABEL);
            }
        }
    }

    /** After a boss filled a meter without a target. Silent while we only do not know the selection. */
    private void remind(String type) {
        boolean saved = values.get(SkyblockValues.PROFILE_ID).isPresent();
        boolean empty = none.containsKey(type) ? none.get(type)
                : saved && tracker(type).label(NONE_LABEL).isPresent();
        if (!empty || !settings.get(SlayerTracker.RNG_EMPTY)) {
            return;
        }
        long now = clock.millis();
        Long last = told.get(type);
        if (last == null && saved) {
            last = tracker(type).label(TOLD_LABEL).filter(text -> text.matches("\\d{1,18}")).map(Long::valueOf).orElse(null);
        }
        if (last != null && Math.abs(now - last) < REPEAT_MILLIS) {
            return;
        }
        told.put(type, now);
        if (saved) {
            tracker(type).setLabel(TOLD_LABEL, Long.toString(now));
        }
        triggers.fire(Id.of("slayer.rng.empty"), Map.of("type", type));
        alerts.line(type.substring(0, 1).toUpperCase(Locale.ROOT) + type.substring(1)
                + " RNG meter · no drop chosen, see Maddox", 4);
    }

    /** Reads the meter's own menu; false when it shows neither a selected drop nor that there is none. */
    private boolean page(Menu menu, String type) {
        for (MenuItem item : menu.items()) {
            if (item.lore().stream().map(String::strip).noneMatch(SELECTED.compiled().asMatchPredicate())) {
                continue;
            }
            Matcher progress = progress(item.lore());
            return progress != null && !item.name().isBlank()
                    && select(type, item.name(), item.skyblockId().orElse(""), progress);
        }
        // An empty or partially loaded menu alone never invalidates the saved selection.
        if (menu.items().stream().flatMap(i -> i.lore().stream()).map(String::strip)
                .anyMatch(NONE.compiled().asMatchPredicate())) {
            unselected(type);
            return true;
        }
        return false;
    }

    /** Beside a meter's own page: which of its drops is worth choosing. */
    private Element panel(Menu menu) {
        if (!settings.get(SlayerTracker.RNG_PANEL)) return Element.EMPTY;
        // Asked again with every changed icon and once a second: one page is read once.
        if (menu != choiceMenu) {
            choiceMenu = menu;
            String type = type(menu.title());
            choice = type == null ? Element.EMPTY : choice(menu, SlayerLevels.valueOf(type.toUpperCase(Locale.ROOT)));
        }
        return choice;
    }

    private Element choice(Menu menu, SlayerLevels line) {
        Tier tier = tier(line);
        long gained = tier == null ? 0 : meter(line.type).gained();
        // What the last boss gave holds Aatrox and the bonus of a full Bestiary, unless it was one of another tier.
        long xpPerBoss = tier == null ? 0 : fits(tier, gained) ? gained : tier.base();
        return MeterChoice.card(offered(menu), line, tier, xpPerBoss, prices, SaleFees.of(values));
    }

    private static List<MeterChoice.Offer> offered(Menu menu) {
        var offers = new ArrayList<MeterChoice.Offer>();
        for (MenuItem item : menu.items()) {
            boolean selected = item.lore().stream().map(String::strip).anyMatch(SELECTED.compiled().asMatchPredicate());
            if (!selected && item.lore().stream().map(String::strip).noneMatch(SELECTABLE.compiled().asMatchPredicate())) continue;
            Matcher progress = progress(item.lore());
            if (progress == null || item.name().isBlank() || type(item.name()) != null) continue;
            long goal = number(progress.group("goal"));
            if (goal > 0) offers.add(new MeterChoice.Offer(item.name(), item.skyblockId().orElse(""),
                    number(progress.group("xp")), goal, selected));
        }
        return offers;
    }

    /** The tier of the running quest, else the one the last measured XP fits, else the highest one slain; null for none. */
    private Tier tier(SlayerLevels line) {
        if (fighting != null && fighting.line() == line && fighting.number() >= 3) return fighting;
        long gained = meter(line.type).gained();
        Tier highest = null;
        for (int n = line.maxTier(); n >= 3; n--) {
            Tier tier = new Tier(line, n);
            if (fits(tier, gained)) return tier;
            if (highest == null && SlayerKills.count(kills, tier) > 0) highest = tier;
        }
        return highest;
    }

    /** Whether one boss of this tier can give so much: up to 25% more under Aatrox and 10% with its Bestiary done. */
    private static boolean fits(Tier tier, long gained) {
        return gained >= tier.base() && gained <= tier.base() * 1.4;
    }

    private Tracker tracker(String type) {
        return trackers.tracker(Id.of("rng.slayer." + type));
    }

    private RngMeter meter(String type) {
        return meters.computeIfAbsent(type, key -> values.get(SkyblockValues.PROFILE_ID).isPresent()
                ? RngMeter.load(tracker(key)) : RngMeter.EMPTY);
    }

    private void store(String type, RngMeter next) {
        RngMeter old = meter(type);
        meters.put(type, next);
        if (values.get(SkyblockValues.PROFILE_ID).isPresent() && !old.equals(next)) {
            next.save(tracker(type));
        }
    }

    private void show(String type) {
        displayed = type;
        publish(meter(type));
    }

    /** Only a boss crosses a line: progress read in a menu is already in front of the player. */
    private void crossed(String type, RngMeter old, RngMeter next) {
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
        return count + " · ~" + SkyblockCalendar.countdown(minutes * 60);
    }

    static void rows(List<Element> rows, ValueReader values, long rate) {
        values.get(PERCENT).ifPresent(p -> {
            rows.add(Ui.row("RNG meter", String.format(Locale.ROOT, "%.1f%%", Math.floor(p * 10) / 10)));
            rows.add(Ui.meter((float) (p / 100)));
            values.get(DROP).ifPresent(drop -> rows.add(Ui.row("Meter drop", drop)));
            values.get(LEFT).ifPresent(n -> rows.add(Ui.row("Full in", estimate(n, rate))));
        });
    }
}
