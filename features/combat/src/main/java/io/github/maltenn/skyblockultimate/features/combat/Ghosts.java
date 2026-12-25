package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;

/**
 * Reads Ghost bestiary, drops, Kill Combo end, bag of cash, Combat XP and purse gains in The Mist.
 * Kills come from bestiary differences or an estimate from Combat XP gains. Display only.
 */
@RegisterFeature(id = "combat.ghosts", islands = {"mining_3"})
public final class Ghosts implements Feature {
    static final Id TRACKER = Id.of("ghosts");
    public static final Setting<String> KILL_SOURCE = Setting.choice("combat.ghosts.kill_source",
            "auto", "auto", "bestiary", "xp");
    public static final Setting<Boolean> MOB_COINS = Setting.toggle("combat.ghosts.coins", true);
    public static final Setting<Long> COINS_CAP = Setting.wholeNumber("combat.ghosts.coins_cap", 15_000, 100, 999_999).onlyIf(MOB_COINS);
    public static final Setting<Boolean> SACK_LOOT = Setting.toggle("combat.ghosts.sack_loot", true);
    public static final Setting<Long> ALERT_VALUE = Setting.wholeNumber("combat.ghosts.alert_value",
            1_000_000, 0, 10_000_000_000L);
    public static final Setting<Boolean> BAG_ALERT = Setting.toggle("combat.ghosts.bag_alert", true);

    public static final ValueKey<Boolean> IN_MIST = ValueKey.of("ghosts.in_mist", Boolean.class);
    public static final ValueKey<Long> KILLS = ValueKey.of("ghosts.kills", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("ghosts.kills_total", Long.class);
    public static final ValueKey<Double> KPH = ValueKey.of("ghosts.kills_per_hour", Double.class);
    public static final ValueKey<Long> SINCE = ValueKey.of("ghosts.since_sorrow", Long.class);
    public static final ValueKey<Long> SORROWS = ValueKey.of("ghosts.sorrows", Long.class);
    public static final ValueKey<String> DROPS = ValueKey.of("ghosts.drops", String.class);
    public static final ValueKey<Long> COINS = ValueKey.of("ghosts.coins", Long.class);
    public static final ValueKey<Long> CPH = ValueKey.of("ghosts.coins_per_hour", Long.class);
    private static final ValueKey<Boolean> NPC = ValueKey.of("ghosts.npc", Boolean.class);
    public static final ValueKey<Long> PROFIT_SESSION = ValueKey.of("ghosts.profit", Long.class);
    public static final ValueKey<Long> PPH = ValueKey.of("ghosts.profit_per_hour", Long.class);
    public static final ValueKey<Boolean> UNPRICED = ValueKey.of("ghosts.profit_unpriced", Boolean.class);
    public static final ValueKey<Double> XPH = ValueKey.of("ghosts.combat_xp_per_hour", Double.class);
    public static final ValueKey<Double> MF = ValueKey.of("ghosts.average_magic_find", Double.class);
    public static final ValueKey<Long> BEST = ValueKey.of("ghosts.best_kill_combo", Long.class);
    public static final ValueKey<Long> COUNT = ValueKey.of("ghosts.bestiary_kills", Long.class);
    public static final ValueKey<String> LEVEL = ValueKey.of("ghosts.bestiary_level", String.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("ghosts.kill_source", String.class);

    private HelmetDrops helmet;
    private Trackers trackers;
    private Tracker tracker;
    private Settings settings;
    private SkyblockState state;
    private Values values;
    private Prices prices;
    private Triggers triggers;
    private Alerts alerts;
    private OneVoice voice;
    private Scheduler scheduler;
    private InstantSource clock;
    private Runnable refresh;
    private boolean inMist;
    private GhostBook.Bestiary line;
    private long lastSeen;
    private long estimatedSinceRead;

    @Override
    public void activate(FeatureContext context) {
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(TRACKER);
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        scheduler = context.scheduler();
        clock = context.service(InstantSource.class);
        refresh = publishers(context);
        context.scheduler().every(20, refresh);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            line = null;
            estimatedSinceRead = 0;
            refresh.run();
            // The widget came before the id and does not repeat itself.
            if (id.isPresent()) widget();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, island -> location()));
        context.own(values.observe(SkyblockValues.AREA, area -> location()));
        for (Setting<?> setting : List.of(KILL_SOURCE, MOB_COINS, COINS_CAP, SACK_LOOT, ALERT_VALUE, BAG_ALERT)) {
            context.own(settings.onChange(setting, ignored -> refresh.run()));
        }
        location();
        widget();
        context.on(TabWidgetChanged.class, change -> {
            if (change.name().equals("Bestiary")) {
                bestiary(change.widget().map(widget -> widget.lines()).orElse(List.of()));
            }
        });
        context.on(SkillXpGained.class, this::xp);
        context.on(PurseChanged.class, this::purse);
        context.on(ChatReceived.class, this::sacks);
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), GhostPatterns.DROP,
                match -> helmet.offer(match.group("item"), settled -> drop(match, settled.outcome().count(1)))));
        context.own(chat.on(context.featureId(), GhostPatterns.BAG, ignored -> bag()));
        context.own(chat.on(context.featureId(), GhostPatterns.COMBO, match ->
                combo(Long.parseLong(match.group("combo").replace(",", "").replace(".", "")))));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.ghosts").hiddenByDefault()
                .name("hud.combat.ghosts")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.TOP_RIGHT, Anchor.BOTTOM_RIGHT, -8, -8, 1f))
                .content(Ghosts::content).activity(KILLS, PROFIT_SESSION)
                .preview(IN_MIST, true).preview(KILLS, 1234L).preview(KPH, 820.0).preview(SINCE, 312L)
                .preview(DROPS, "Sorrow 2 · Plasma 5").preview(COINS, 1200000L).preview(CPH, 800000L)
                .preview(PROFIT_SESSION, 4100000L).preview(PPH, 2900000L).preview(UNPRICED, false)
                .preview(XPH, 310000.0).preview(MF, 183.4).preview(BEST, 1187L).preview(LEVEL, "21")
                .preview(COUNT, 29614L).preview(SOURCE, "bestiary").build()));
        helmet = HelmetDrops.open(context);
    }

    private Runnable publishers(FeatureContext context) {
        var inMist = context.own(values.publish(IN_MIST));
        var kills = context.own(values.publish(KILLS));
        var killsTotal = context.own(values.publish(TOTAL));
        var killsPerHour = context.own(values.publish(KPH));
        var sinceSorrow = context.own(values.publish(SINCE));
        var sorrows = context.own(values.publish(SORROWS));
        var drops = context.own(values.publish(DROPS));
        var coins = context.own(values.publish(COINS));
        var coinsPerHour = context.own(values.publish(CPH));
        var npc = context.own(values.publish(NPC));
        var profit = context.own(values.publish(PROFIT_SESSION));
        var profitPerHour = context.own(values.publish(PPH));
        var profitUnpriced = context.own(values.publish(UNPRICED));
        var combatXpPerHour = context.own(values.publish(XPH));
        var averageMagicFind = context.own(values.publish(MF));
        var bestKillCombo = context.own(values.publish(BEST));
        var bestiaryKills = context.own(values.publish(COUNT));
        var bestiaryLevel = context.own(values.publish(LEVEL));
        var killSource = context.own(values.publish(SOURCE));
        return () -> {
            inMist.set(this.inMist);
            kills.set(session("kills"));
            killsTotal.set(Math.round(tracker.total("kills")));
            killsPerHour.set(tracker.perHour("kills"));
            sinceSorrow.set(Math.round(tracker.total("since_sorrow")));
            sorrows.set(session("drop_sorrow"));
            Map<String, Long> counts = new HashMap<>();
            for (String item : GhostBook.ITEMS) counts.put(item, session(counter(item)));
            String summary = GhostBook.drops(counts);
            if (summary.isEmpty()) drops.clear();
            else drops.set(summary);
            coins.set(session("coins"));
            coinsPerHour.set(Math.round(tracker.perHour("coins")));
            npc.set(prices.valuation() == Valuation.NPC);
            profit.set(session("profit"));
            profitPerHour.set(Math.round(tracker.perHour("profit")));
            profitUnpriced.set(session("unpriced") > 0);
            combatXpPerHour.set(tracker.perHour("combat_xp"));
            long samples = session("mf_drops");
            if (samples > 0) averageMagicFind.set(tracker.session("mf_sum") / samples);
            else averageMagicFind.clear();
            long best = Math.round(tracker.total("best_combo"));
            if (best > 0) bestKillCombo.set(best);
            else bestKillCombo.clear();
            if (recent()) bestiaryLevel.set(line.max() ? "MAX" : line.level());
            else bestiaryLevel.clear();
            if (recent() && !line.max()) bestiaryKills.set(line.kills().orElseThrow());
            else bestiaryKills.clear();
            killSource.set(source().name().toLowerCase(Locale.ROOT));
        };
    }

    private long session(String key) {
        return Math.round(tracker.session(key));
    }

    private void location() {
        inMist = values.get(SkyblockValues.ISLAND).orElse("").equals("mining_3")
                && GhostPatterns.AREA.compiled().matcher(values.get(SkyblockValues.AREA).orElse("").strip()).matches();
        refresh.run();
    }

    private boolean recent() {
        return line != null && GhostBook.recent(clock.millis(), lastSeen);
    }

    private GhostBook.Source source() {
        return GhostBook.source(settings.get(KILL_SOURCE), recent(), line != null && line.max());
    }

    private void widget() {
        state.tabList().widget("Bestiary").ifPresent(widget -> bestiary(widget.lines()));
    }

    private void bestiary(List<String> lines) {
        line = GhostBook.read(lines).orElse(null);
        if (line != null) {
            lastSeen = clock.millis();
            if (!line.max()) {
                long saved = Math.round(tracker.total("bestiary_kills"));
                long delta = GhostBook.bestiaryKills(line, saved > 0 ? OptionalLong.of(saved) : OptionalLong.empty());
                tracker.replace("bestiary_kills", line.kills().orElseThrow());
                // A returning widget can report kills already counted during XP fallback.
                if (inMist && source() == GhostBook.Source.BESTIARY && delta > estimatedSinceRead) {
                    kills(delta - estimatedSinceRead);
                }
                estimatedSinceRead = 0;
            }
        }
        refresh.run();
    }

    private void kills(long n) {
        tracker.count("kills", n);
        tracker.add("since_sorrow", n);
    }

    private void xp(SkillXpGained event) {
        if (!inMist || !GhostBook.combatXp(event.skill(), event.gained())) return;
        tracker.count("combat_xp", event.gained());
        if (source() == GhostBook.Source.XP) {
            kills(1);
            estimatedSinceRead++;
        }
        refresh.run();
    }

    private static String counter(String item) {
        return "drop_" + item.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    private OptionalDouble loot(String key, String item, long count) {
        tracker.count(key, count);
        var each = prices.idForName(item).map(prices::worthOf).orElse(OptionalDouble.empty());
        if (each.isPresent()) tracker.count("profit", each.getAsDouble() * count);
        else tracker.count("unpriced", 1);
        return each;
    }

    /** A compactor made the enchanted form of these out of loot that was counted when it came in. */
    private void compacted(String item, long count) {
        if (trackers.paused()) return;
        double taken = Math.min(count, tracker.session("sack_" + item));
        if (taken <= 0) return;
        tracker.add("sack_" + item, -taken);
        prices.idForName(item).map(prices::worthOf).orElse(OptionalDouble.empty())
                .ifPresent(each -> tracker.add("profit", -each * taken));
    }

    private void drop(TextMatch match, long count) {
        if (!inMist || count == 0) return;
        String item = match.group("item");
        long streak = Math.round(tracker.total("since_sorrow"));
        var each = loot(counter(item), item, count);
        Map<String, Object> fields = new HashMap<>();
        fields.put("item", item);
        fields.put("kills_since_sorrow", streak);
        fields.put("count", count);
        each.ifPresent(price -> fields.put("value", Math.round(price * count)));
        if (match.group("mf") != null) {
            long mf = match.number("mf");
            tracker.count("mf_sum", mf);
            tracker.count("mf_drops", 1);
            fields.put("mf", mf);
        }
        boolean sorrow = item.equals("Sorrow");
        if (sorrow) {
            triggers.fire(Id.of("ghosts.sorrow"), Map.of("kills_since_previous", streak));
            tracker.replace("since_sorrow", 0);
        }
        refresh.run();
        triggers.fire(Id.of("ghosts.drop"), Map.copyOf(fields));
        if (each.orElse(0) * count >= settings.get(ALERT_VALUE)) {
            String price = each.isPresent() ? SlayerProfit.compact(Math.round(each.getAsDouble() * count))
                    + (prices.valuation() == Valuation.NPC ? " NPC" : "") : "no price";
            String text = (count > 1 ? count + "x " : "") + item + " " + price + (sorrow ? " · after " + streak + " kills" : "");
            voice.unlessTold(scheduler, OneVoice.drop(item), () -> alerts.line(text, 4));
        }
    }

    private void sacks(ChatReceived event) {
        if (!inMist || !settings.get(SACK_LOOT) || event.hover().isEmpty()
                || !state.compiled(SackPatterns.SUMMARY).matcher(event.text()).matches()) return;
        var pattern = state.compiled(SackPatterns.ROW);
        var used = new HashMap<String, Long>();
        var gained = new HashSet<String>();
        for (String part : event.hover()) {
            for (String text : part.split("\\n")) {
                var row = pattern.matcher(text);
                if (!row.matches()) continue;
                String item = row.group("item").strip();
                long count = Long.parseLong(row.group("delta").replace(",", ""));
                if (GhostBook.ITEMS.contains(item)) continue;
                if (count < 0) {
                    used.merge(item, -count, Long::sum);
                } else if (count > 0) {
                    gained.add(item);
                    loot("sack_" + item, item, count);
                }
            }
        }
        used.forEach((item, count) -> {
            if (gained.contains("Enchanted " + item)) compacted(item, count);
        });
        refresh.run();
    }

    private void purse(PurseChanged event) {
        if (!inMist || !settings.get(MOB_COINS)) return;
        boolean menu = !values.get(SkyblockValues.MENU).orElse("").isEmpty();
        if (GhostBook.mobCoins(event.difference(), menu, settings.get(COINS_CAP))) {
            coins(event.difference());
        }
    }

    private void coins(long amount) {
        tracker.count("coins", amount);
        tracker.count("profit", amount);
        refresh.run();
    }

    private void bag() {
        if (!inMist) return;
        tracker.count("bags", 1);
        coins(1_000_000);
        triggers.fire(Id.of("ghosts.bag_of_cash"), Map.of());
        if (settings.get(BAG_ALERT)) {
            alerts.line("Bag of cash · 1M coins", 4);
        }
    }

    private void combo(long count) {
        if (!inMist) return;
        long best = Math.round(tracker.total("best_combo"));
        if (count > best) tracker.replace("best_combo", count);
        refresh.run();
        triggers.fire(Id.of("ghosts.kill_combo_ended"), Map.of("combo", count, "best", Math.max(best, count)));
    }

    private static String number(long n) {
        return SlayerTracker.grouped(n);
    }

    private static String hourly(double rate, boolean coins) {
        long rounded = Math.round(rate);
        return Ui.perHour(rounded, coins ? SlayerProfit.compact(rounded) : number(rounded));
    }

    static Element content(ValueReader values) {
        if (!values.get(IN_MIST).orElse(false)) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        boolean xp = values.get(SOURCE).orElse("").equals("xp");
        rows.add(Ui.row("Kills", (xp ? "~" : "") + number(values.get(KILLS).orElse(0L))
                + hourly(values.get(KPH).orElse(0.0), false)));
        rows.add(Ui.row("Since last Sorrow", number(values.get(SINCE).orElse(0L)) + " kills"));
        values.get(DROPS).ifPresent(d -> rows.add(Ui.row("Drops", d)));
        rows.add(Ui.row("Kill coins", SlayerProfit.compact(values.get(COINS).orElse(0L))
                + hourly(values.get(CPH).orElse(0L), true)));
        String prefix = values.get(UNPRICED).orElse(false) ? "~" : "";
        rows.add(Ui.row("Profit", prefix + SlayerProfit.signed(values.get(PROFIT_SESSION).orElse(0L))
                + hourly(values.get(PPH).orElse(0L), true), Tone.SUCCESS));
        values.get(XPH).filter(rate -> rate > 0).ifPresent(rate ->
                rows.add(Ui.row("Combat XP/h", SlayerProfit.compact(Math.round(rate)))));
        values.get(MF).ifPresent(mf -> rows.add(Ui.row("Avg Magic Find", String.format(Locale.ROOT, "%.1f", mf))));
        values.get(BEST).ifPresent(best -> rows.add(Ui.row("Best combo", number(best))));
        var level = values.get(LEVEL);
        if (level.isPresent()) {
            rows.add(Ui.row("Bestiary tier", level.get() + values.get(COUNT).map(n -> " · " + number(n) + " kills").orElse("")));
        } else if (xp) {
            rows.add(Ui.value("Kills are estimated · add Bestiary to /widget", Tone.INFO));
        }
        return Ui.card(values.get(NPC).orElse(false) ? "Ghosts · NPC prices" : "Ghosts", rows.toArray(Element[]::new));
    }
}
