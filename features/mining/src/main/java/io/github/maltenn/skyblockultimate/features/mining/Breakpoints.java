package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.render.BlockOutlines;
import io.github.maltenn.skyblockultimate.api.render.BreakCracks;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "mining.breakpoints", islands = {"mining_1", "mining_2", "mining_3", "crystal_hollows",
        "mineshaft", "combat_3", "crimson_isle"})
public final class Breakpoints implements Feature {
    private static final String ID = "mining.breakpoints";
    private static final Id REACHED = Id.of("mining.breakpoint_reached");
    private static final Set<String> TOOLS = Set.of("PICKAXE", "DRILL", "GAUNTLET");
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> TOOL_ONLY = Setting.toggle(ID + ".tool_only", true);
    public static final Setting<Long> SPEED_OVERRIDE = Setting.wholeNumber(ID + ".speed_override", 0, 0, 100000);
    public static final Setting<Boolean> PROFESSIONAL = Setting.toggle(ID + ".professional", true).more();
    public static final Setting<Boolean> LAPIDARY = Setting.toggle(ID + ".lapidary", true).more();
    public static final Setting<Boolean> STRONG_ARM = Setting.toggle(ID + ".strong_arm", true).more();
    public static final Setting<Long> PING_TICKS = Setting.wholeNumber(ID + ".ping_ticks", 0, 0, 4);
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert_breakpoint", false);
    /** The cracks of the block you mine grow evenly over the ticks worked out here. A picture only. */
    public static final Setting<Boolean> CRACKS = Setting.toggle(ID + ".smooth_cracks", false);

    /** The outline of the block you mine changes once the server has most likely broken it. A picture only. */
    public static final Setting<Boolean> PING_CUE = Setting.toggle(ID + ".ping_cue", false);

    /** True while the outline says so; there only while {@link #PING_CUE} is on. */
    public static final ValueKey<Boolean> BROKEN = ValueKey.of("mining.break_done", Boolean.class);
    private static final ValueKey<Long> CONNECTION_PING = ValueKey.of("connection.ping", Long.class);
    private static final ValueKey<Double> CONNECTION_TPS = ValueKey.of("connection.tps", Double.class);
    private static final ValueKey<Double> CONNECTION_TPS_NOW = ValueKey.of("connection.tps_now", Double.class);
    private static final ValueKey<String> CONNECTION_STATE = ValueKey.of("connection.state", String.class);
    /** Not while the server is silent, nor in the seconds after a freeze. */
    private static final Set<String> STEADY = Set.of("good", "high_ping", "slow_server");
    /** The tab list shows a new Mining Speed only seconds after an ability began or ended. */
    private static final long SPEED_LATE = 5000;
    /** From the use until the blocks are gone. */
    private static final long BLAST = 3000;
    private static final double FULL_TPS = 20;
    public static final ValueKey<String> BLOCK = ValueKey.of("mining.break_block", String.class);
    public static final ValueKey<Long> TICKS = ValueKey.of("mining.break_ticks", Long.class);
    public static final ValueKey<Long> MILLIS = ValueKey.of("mining.break_millis", Long.class);
    public static final ValueKey<Long> SPEED = ValueKey.of("mining.break_speed", Long.class);
    public static final ValueKey<Long> NEXT_TICKS = ValueKey.of("mining.break_next_ticks", Long.class);
    public static final ValueKey<Long> NEXT_MISSING = ValueKey.of("mining.break_next_missing", Long.class);
    public static final ValueKey<Boolean> SOFTCAP = ValueKey.of("mining.break_softcap", Boolean.class);
    public static final ValueKey<Long> POWER_MISSING = ValueKey.of("mining.break_power_missing", Long.class);
    public static final ValueKey<Boolean> PARTIAL = ValueKey.of("mining.break_partial", Boolean.class);
    public static final ValueKey<Long> PRECISE = ValueKey.of("mining.break_precision_ticks", Long.class);
    /** Source: SkyHanni HotmData.kt and docs/game/guides/heart-of-the-mountain.md; the tab list is not known to add it. */
    private static final double PRECISION = 1.3;
    private static final Set<BlockTable.Category> PRECISE_ON = Set.of(BlockTable.Category.ORE,
            BlockTable.Category.MITHRIL, BlockTable.Category.TITANIUM, BlockTable.Category.GLACITE_METAL);
    static final ValueKey<Card> CARD = ValueKey.of("mining.break_card", Card.class);

    private Values values;
    private Settings settings;
    private PlayerPosition position;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private BreakCracks.Handle cracks;
    private ValuePublisher<String> block;
    private ValuePublisher<Long> ticks, millis, speed, nextTicks, nextMissing, powerMissing, precise;
    private ValuePublisher<Boolean> softcap, partial;
    private ValuePublisher<Card> card;
    private Optional<SkyblockItem> tool = Optional.empty();
    private String target;
    private long lastSeen;
    private long tabSpeed;
    private Card previous;
    private final BreakCue cue = new BreakCue();
    private BlockOutlines outlines;
    private BlockOutlines.Handle outline;
    private ValuePublisher<Boolean> broken;
    private boolean cueWanted;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        cracks = context.own(context.service(BreakCracks.class).show());
        block = context.own(values.publish(BLOCK));
        ticks = context.own(values.publish(TICKS));
        millis = context.own(values.publish(MILLIS));
        speed = context.own(values.publish(SPEED));
        nextTicks = context.own(values.publish(NEXT_TICKS));
        nextMissing = context.own(values.publish(NEXT_MISSING));
        powerMissing = context.own(values.publish(POWER_MISSING));
        softcap = context.own(values.publish(SOFTCAP));
        partial = context.own(values.publish(PARTIAL));
        precise = context.own(values.publish(PRECISE));
        card = context.own(values.publish(CARD));

        context.own(values.observe(SkyblockValues.ISLAND, ignored -> forget()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> update()));
        context.own(values.observe(Hotm.TREE, ignored -> update()));
        context.own(values.observe(PrecisionTarget.LIVE, ignored -> update()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> held()));
        held();
        MiningTab.watch(context, "Stats", widget -> {
            long reading = widget.map(w -> SpeedReading.parse(w.lines())).orElse(0L);
            if (reading == tabSpeed) return;
            tabSpeed = reading;
            cue.speedRead(clock.millis());
            update();
        });
        for (var setting : List.of(HUD, TOOL_ONLY, SPEED_OVERRIDE, PROFESSIONAL, LAPIDARY, STRONG_ARM,
                PING_TICKS, ALERT, CRACKS)) {
            context.own(settings.onChange(setting, ignored -> update()));
        }
        outline = null;
        outlines = context.service(BlockOutlines.class);
        broken = context.own(values.publish(BROKEN));
        context.own(this::closeOutline);
        context.own(settings.onChange(PING_CUE, ignored -> cueSetting()));
        cueSetting();
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), PickaxeAbility.USED, match -> {
            boolean blast = match.group("ability").equals("Pickobulus");
            cue.hold(clock.millis() + (blast ? BLAST : SPEED_LATE), blast);
        }));
        context.own(chat.on(context.featureId(), PickaxeAbility.EXPIRED,
                match -> cue.hold(clock.millis() + SPEED_LATE, false)));
        context.scheduler().every(1, this::cue);
        context.scheduler().every(2, this::poll);
        context.own(context.service(ModCommands.class).add(context.featureId(), "ticks", this::table));
        context.own(context.service(Hud.class).add(widget()));
    }

    private void held() {
        var before = tool;
        tool = values.get(SkyblockValues.HELD_ITEM).filter(item -> TOOLS.contains(item.type()));
        // The server starts over with another tool. For the same drill with less fuel the dig itself starts again.
        if (!before.map(SkyblockItem::id).equals(tool.map(SkyblockItem::id))
                || !before.flatMap(SkyblockItem::uuid).equals(tool.flatMap(SkyblockItem::uuid))) cue.spoil();
        update();
    }

    private boolean active() {
        return (tool.isPresent() || !settings.get(TOOL_ONLY)) && position.targetAvailable()
                && values.get(SkyblockValues.ISLAND).isPresent();
    }

    private void cueSetting() {
        cueWanted = settings.get(PING_CUE);
        cue.reset();
        closeOutline();
        if (cueWanted) broken.set(false);
        else broken.clear();
    }

    private void cue() {
        if (!cueWanted) return;
        var digging = active() ? position.digging().orElse(null) : null;
        // The crosshair is read every other tick, and a dig may begin in between.
        if (digging != null && !digging.target().block().equals(target)) poll();
        boolean sure = digging != null && digging.target().block().equals(target) && sure(previous);
        boolean done = cue.tick(clock.millis(), digging, sure ? previous.count() : 0, tps(), ping());
        if (done == (outline != null)) return;
        if (done) outline = outlines.show(look());
        else closeOutline();
        broken.set(done);
    }

    /** Only a time worked out from facts: a block we know, a tool that breaks it, the speed the game shows. */
    private boolean sure(Card card) {
        return card != null && !card.unverified() && !card.missingPerk() && card.shortfall() == 0 && tabSpeed > 0;
    }

    /** Without the Connection feature nobody measures it. Whoever typed in an extra time gets the cue at full speed. */
    private double tps() {
        if (values.get(CONNECTION_STATE).isEmpty() && settings.get(PING_TICKS) > 0) return FULL_TPS;
        if (!STEADY.contains(values.get(CONNECTION_STATE).orElse(""))) return 0;
        return values.get(CONNECTION_TPS_NOW).or(() -> values.get(CONNECTION_TPS)).orElse(0.0);
    }

    /** What was measured, else what the player set as extra time, else unknown. */
    private long ping() {
        return values.get(CONNECTION_PING).orElseGet(() -> {
            long typed = settings.get(PING_TICKS);
            return typed > 0 ? typed * 50 : -1;
        });
    }

    /** Thicker as well as another color, and filled unless flashes are off: it comes with every block. */
    private BlockOutlines.Look look() {
        int rgb = Comfort.safeColors(values) ? 0x86dcff : SpreadMap.rgb(Tone.SUCCESS);
        return new BlockOutlines.Look(rgb, rgb, 100, Comfort.noFlashes(values) ? 0 : 25, 5, false);
    }

    private void closeOutline() {
        if (outline == null) return;
        outline.close();
        outline = null;
    }

    private void poll() {
        if (!active()) {
            forget();
            return;
        }
        String id = position.target().map(TargetBlock::block).orElse(null);
        if (id == null) {
            if (target != null && (!position.targetAvailable() || clock.millis() - lastSeen >= 3000)) forget();
            return;
        }
        lastSeen = clock.millis();
        if (!id.equals(target)) {
            target = id;
            previous = null;
            update();
        }
    }

    private void forget() {
        if (target == null) return;
        target = null;
        previous = null;
        block.clear();
        card.clear();
        partial.clear();
        clearNumbers();
    }

    private void clearNumbers() {
        speed.clear();
        powerMissing.clear();
        clearTime();
    }

    private void clearTime() {
        cracks.set(BreakCracks.Pace.NONE);
        ticks.clear();
        millis.clear();
        precise.clear();
        softcap.clear();
        nextTicks.clear();
        nextMissing.clear();
    }

    private void update() {
        if (target == null) return;
        if (!active()) {
            forget();
            return;
        }
        var row = BlockTable.lookup(target, values.get(SkyblockValues.ISLAND).orElseThrow(),
                values.get(SkyblockValues.AREA).orElse(""));
        if (row.isEmpty()) {
            previous = null;
            block.set(target);
            clearNumbers();
            partial.clear();
            if (settings.get(HUD)) card.set(Card.unknown(target));
            else card.clear();
            return;
        }
        var current = calculate(row.get());
        publish(current);
        var old = previous;
        previous = current;
        if (old != null && old.name().equals(current.name()) && current.count() > 0
                && current.count() < old.count() && current.speed().total() > old.speed().total()) {
            triggers.fire(REACHED, Map.of("block", current.name(), "ticks", current.count(),
                    "previous", old.count(), "speed", current.speed().total()));
            if (settings.get(ALERT)) alerts.asked(current.name() + " now " + tickLabel(current.count()), 2);
        }
    }

    /** Every block of this island at the player's own speed, or at the speed that was typed. */
    private String table(String input) {
        long typed = 0;
        if (!input.isBlank()) {
            typed = MiningTab.number(input.strip()).orElse(0);
            if (typed <= 0 || typed > 100_000) throw new IllegalArgumentException("Use /sbu ticks [mining speed]");
        }
        long base = typed > 0 ? typed : tabSpeed > 0 ? tabSpeed : settings.get(SPEED_OVERRIDE);
        if (base <= 0) return "Add Mining Speed to Stats in /tab, or type a speed: /sbu ticks 5000";
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        var rows = new LinkedHashMap<String, BlockTable.Row>();
        for (var row : BlockTable.ROWS) {
            if (row.islands().contains(island) && row.confidence() == BlockTable.Confidence.DOCS) {
                rows.putIfAbsent(row.name(), row);
            }
        }
        var lines = new ArrayList<String>();
        lines.add(String.format(Locale.US, "At %,d Mining Speed", base));
        rows.values().stream().sorted(Comparator.comparingLong(BlockTable.Row::strength)).forEach(row -> {
            var card = calculate(row, base);
            String text = row.name() + ": ";
            if (card.shortfall() > 0) text += "needs BP " + row.breakingPower();
            else {
                text += card.count() == 1 ? "instant" : tickLabel(card.count());
                text += card.goal().map(goal -> String.format(Locale.US, " \u00b7 +%,d for %s", goal.missing(),
                        goal.ticks() == 1 ? "instant" : Integer.toString(goal.ticks()))).orElse("");
            }
            lines.add(text);
        });
        return String.join("\n", lines);
    }

    /** Strong Arm is in this tier: below it there is nothing to read. */
    private static final long STRONG_ARM_TIER = 8;

    /** While no tier was read, only the Glacite metals say that the player is far enough: Mithril is mined from tier 1 on. */
    private boolean strongArmPossible(BlockTable.Row row) {
        return values.get(Hotm.TIER).map(tier -> tier >= STRONG_ARM_TIER)
                .orElse(row.category() == BlockTable.Category.GLACITE_METAL);
    }

    private Card calculate(BlockTable.Row row) {
        return calculate(row, tabSpeed > 0 ? tabSpeed : settings.get(SPEED_OVERRIDE));
    }

    private Card calculate(BlockTable.Row row, long base) {
        var tree = values.get(Hotm.TREE);
        int pro = SpeedReading.perk(tree, "Professional", settings.get(PROFESSIONAL));
        int arm = SpeedReading.perk(tree, "Strong Arm", settings.get(STRONG_ARM));
        boolean missing = (row.gem().isPresent() && pro < 0)
                || (SpeedReading.dwarvenMetal(row) && arm < 0 && strongArmPossible(row));
        var reading = SpeedReading.effective(base, row, pro, SpeedReading.lapidary(tool, settings.get(LAPIDARY)), arm);
        int power = tool.map(SpeedReading::power).orElse(-1);
        int shortfall = power < 0 ? -1 : Math.max(0, row.breakingPower() - power);
        long usable = base > 0 && shortfall <= 0 ? reading.total() : 0;
        // The game shows the spot only with the perk. Shown apart: without the aim the time is the plain one.
        long aimed = PRECISE_ON.contains(row.category()) && values.get(PrecisionTarget.LIVE).orElse(false)
                ? TickMath.ticks(row.strength(), Math.round(usable * PRECISION), row.instantMultiplier()) : 0;
        return new Card(row.name(), row.confidence() == BlockTable.Confidence.UNVERIFIED, row.breakingPower(),
                shortfall, missing, reading, TickMath.ticks(row.strength(), usable, row.instantMultiplier()),
                TickMath.next(row.strength(), usable, row.instantMultiplier()), settings.get(PING_TICKS), aimed);
    }

    private void publish(Card current) {
        block.set(current.name());
        partial.set(current.missingPerk());
        if (settings.get(HUD)) card.set(current);
        else card.clear();
        if (current.speed().base() <= 0) {
            clearNumbers();
            return;
        }
        speed.set(current.speed().total());
        if (current.shortfall() >= 0) powerMissing.set((long) current.shortfall());
        else powerMissing.clear();
        if (current.count() == 0) {
            clearTime();
            return;
        }
        ticks.set(current.count());
        millis.set(current.count() * 50);
        // An estimate for a block nobody has confirmed would draw a guess.
        cracks.set(settings.get(CRACKS) && !current.unverified()
                ? new BreakCracks.Pace(target, (int) Math.min(current.count(), 10_000)) : BreakCracks.Pace.NONE);
        if (current.aimed() > 0) precise.set(current.aimed());
        else precise.clear();
        softcap.set(current.count() == 4);
        current.goal().ifPresentOrElse(goal -> {
            nextTicks.set((long) goal.ticks());
            nextMissing.set(goal.missing());
        }, () -> {
            nextTicks.clear();
            nextMissing.clear();
        });
    }

    private static String tickLabel(long count) {
        return count + (count == 1 ? " tick" : " ticks");
    }

    /** A block we have no row for only has its id: say that in words. */
    private static String blockName(String id) {
        return MiningTab.titleCase(id.substring(id.indexOf(':') + 1).replace('_', ' '));
    }

    private static HudWidget widget() {
        var preview = new Card("Jade", true, 7, 0, false, new SpeedReading(14450, 450, 100, 0),
                6, TickMath.next(3000, 15000, 60), 0, 0);
        return HudWidget.builder(ID).hiddenByDefault().name("hud." + ID).show(Show.ALWAYS)
                .placement(Placement.below(Id.of("mining.gem_profit"), 4))
                .content(reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(CARD, preview).build();
    }

    record Card(String name, boolean unverified, int required, int shortfall, boolean missingPerk,
                SpeedReading speed, long count, Optional<TickMath.Goal> goal, long ping, long aimed) {
        static Card unknown(String id) {
            return new Card(id, true, 0, -1, false, new SpeedReading(0, 0, 0, 0), 0, Optional.empty(), 0, 0);
        }

        Element render() {
            if (required == 0) {
                return Ui.card(Ui.header("Mining speed", Ui.chip("No data for this block", Tone.WARNING)), Ui.line(blockName(name)));
            }
            // The normal HUD keeps two lines. Put both the time and the next goal there.
            Element badge = missingPerk ? Ui.chip("Open /hotm once", Tone.WARNING) : Element.EMPTY;
            if (count == 0) {
                Element warning = shortfall > 0 ? Ui.value("Needs Breaking Power " + required, Tone.WARNING) : Element.EMPTY;
                return Ui.card(Ui.header(name, warning),
                        speed.base() == 0 ? Ui.hint("Add Mining Speed to Stats in /tab") : Element.EMPTY, badge);
            }
            var time = Ui.value((unverified ? "~" : "") + tickLabel(count) + String.format(Locale.ROOT, " · %.2fs a block", count * 0.05),
                    Tone.NEUTRAL);
            var rows = new ArrayList<Element>();
            if (goal.isPresent()) {
                var g = goal.get();
                rows.add(Ui.header(String.format(Locale.US, "+%,d Mining Speed for %s",
                        g.missing(), g.ticks() == 1 ? "instant" : g.ticks() + " ticks"), badge));
            } else {
                rows.add(Ui.chip("Instant", Tone.SUCCESS));
                rows.add(badge);
            }
            if (aimed > 0 && aimed < count) {
                rows.add(Ui.row("On the precision spot", tickLabel(aimed), Tone.SUCCESS));
            }
            // Details mode has room for two more lines, including both gem modifiers.
            if (speed.professional() > 0) rows.add(Ui.row("Professional", "+" + speed.professional()));
            if (speed.lapidary() > 0) rows.add(Ui.row("Lapidary", "+" + speed.lapidary()));
            if (speed.strongArm() > 0) rows.add(Ui.row("Strong Arm", "+" + speed.strongArm()));
            if (ping > 0) rows.add(Ui.hint("~" + (count + ping) + " ticks with ping"));
            return Ui.card(Ui.header(name, time), rows);
        }
    }
}
