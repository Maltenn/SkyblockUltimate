package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RegisterFeature(id = "combat.kuudra_poison")
public final class KuudraPoison implements Feature {
    private static final String PREFIX = "combat.kuudra_poison.";
    public static final Setting<Long> POISON_MIN = Setting.wholeNumber(PREFIX + "poison_min", 32, 0, 2048);
    public static final Setting<Long> ARROW_MIN = Setting.wholeNumber(PREFIX + "arrow_min", 256, 0, 2880);
    public static final Setting<String> SCOPE = Setting.choice(PREFIX + "scope", "kuudra", "kuudra", "bow_held");
    public static final Setting<Boolean> PRERUN_CHECK = Setting.toggle(PREFIX + "prerun_check", true);
    public static final Setting<Boolean> PRERUN_SUMMARY = Setting.toggle(PREFIX + "prerun_summary", false);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);

    public static final ValueKey<Long> TOTAL = ValueKey.of("combat.arrow_poison", Long.class);
    public static final ValueKey<Long> TOXIC = ValueKey.of("combat.arrow_poison_toxic", Long.class);
    public static final ValueKey<Long> TWILIGHT = ValueKey.of("combat.arrow_poison_twilight", Long.class);
    public static final ValueKey<String> STATE = ValueKey.of("combat.arrow_poison_state", String.class);
    /** The sidebar follows the arrival within a few ticks. Without a tier by then, the check is the one for every tier. */
    private static final int TIER_TICKS = 60;
    private static final ValueKey<Long> ARROWS = ValueKey.of("quiver.arrows", Long.class);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of("combat.kuudra_poison_visible", Boolean.class);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> total, toxic, twilight;
    private ValuePublisher<String> state;
    private ValuePublisher<Boolean> visible;
    private Map<String, Long> counts;
    private boolean hollow;
    /** Until the check on arrival is made. It needs the bags, and the tier, which the sidebar says a moment later. */
    private boolean awaitingSnapshot;
    private boolean arrived;
    private Subscription tierWait;
    private Scheduler scheduler;
    private Warned warned;

    /** What was already said, so that a warp does not say it again. */
    private static final class Warned {
        private boolean low, missing, arrows;
    }
    private static final WarpMemory<Warned> WARNED = new WarpMemory<>(Warned::new, WarpMemory.TRANSFER_MILLIS);

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        scheduler = context.scheduler();
        warned = WARNED.open(context, fresh -> warned = fresh);
        total = context.own(values.publish(TOTAL));
        toxic = context.own(values.publish(TOXIC));
        twilight = context.own(values.publish(TWILIGHT));
        state = context.own(values.publish(STATE));
        visible = context.own(values.publish(VISIBLE));
        context.on(InventorySnapshot.class, this::inventory);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> location()));
        for (var key : List.of(KuudraHealth.TIER, SkyblockValues.AREA)) {
            context.own(values.observe(key, ignored -> {
                if (awaitingSnapshot) arrive();
                else if (hollow) refresh(false);
            }));
        }
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> refresh(false)));
        context.own(values.observe(ARROWS, ignored -> refresh(false)));
        context.own(settings.onChange(SCOPE, ignored -> refresh(false)));
        context.own(settings.onChange(HUD, ignored -> refresh(false)));
        context.own(settings.onChange(POISON_MIN, ignored -> refresh(false)));
        context.own(settings.onChange(ARROW_MIN, ignored -> refresh(false)));
        location();
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.kuudra_poison").hiddenByDefault()
                .name("Arrows and arrow poison").placement(Placement.below(Id.of("combat.slayer"), 4))
                .show(Show.ALWAYS).content(KuudraPoison::content)
                .preview(VISIBLE, true).preview(TOTAL, 48L).preview(STATE, "ok")
                .preview(TOXIC, 32L).preview(TWILIGHT, 16L).preview(ARROWS, 640L).build()));
    }

    private void location() {
        hollow = values.get(SkyblockValues.ISLAND).map(Islands::id).filter("kuudras_hollow"::equals).isPresent();
        awaitingSnapshot = hollow;
        arrived = false;
        stopWaiting();
        refresh(false);
    }

    private void stopWaiting() {
        if (tierWait != null) tierWait.close();
        tierWait = null;
    }

    private void arrive() {
        if (!arrived) return;
        if (KuudraPatterns.tier(values) == 0) {
            if (tierWait == null) tierWait = scheduler.after(TIER_TICKS, this::check);
            return;
        }
        check();
    }

    private void check() {
        stopWaiting();
        awaitingSnapshot = false;
        refresh(true);
    }

    private void inventory(InventorySnapshot snapshot) {
        Map<String, Long> next = Map.of();
        for (int slot = 0; slot < 36; slot++) {
            SkyblockItem item = snapshot.slots().get(slot);
            if (item == null || !PoisonCheck.IDS.contains(item.id())) continue;
            if (next.isEmpty()) next = new HashMap<>();
            next.merge(item.id(), (long) item.count(), Long::sum);
        }
        // Everything else a check reads asks for its own refresh.
        if (!awaitingSnapshot && next.equals(counts)) return;
        counts = next;
        if (awaitingSnapshot) {
            arrived = true;
            arrive();
        } else refresh(false);
    }

    private static boolean bow(SkyblockItem item) {
        String type = item.type();
        return !item.id().equals("BOSS_SPIRIT_BOW") && !item.id().equals("CRYPT_BOW")
                && (type.equals("BOW") || type.endsWith(" BOW") || type.endsWith("SHORTBOW"));
    }

    private void refresh(boolean arrival) {
        boolean active = hollow || settings.get(SCOPE).equals("bow_held")
                && values.get(SkyblockValues.HELD_ITEM).filter(KuudraPoison::bow).isPresent();
        if (counts == null || awaitingSnapshot) {
            visible.set(active && settings.get(HUD) && !awaitingSnapshot);
            return;
        }
        PoisonCheck check = PoisonCheck.check(counts, values.get(ARROWS),
                settings.get(POISON_MIN), settings.get(ARROW_MIN));
        // Basic and Hot end with the Ballista, so arrows are for the mobs and poison is for nothing.
        boolean poison = !(hollow && KuudraPatterns.fuelTier(values));
        visible.set(active && settings.get(HUD) && (poison || check.arrowsLow()));
        total.set(check.total());
        toxic.set(check.toxic());
        twilight.set(check.twilight());
        state.set(check.state());

        // Each run hears about its arrows, also when the quiver is read after the arrival check.
        if (arrival) warned.arrows = false;
        // Refill even off-bow re-arms the next drop. A partial refill from zero isn't a new low.
        if (check.state().equals("ok")) warned.low = false;
        if (check.total() > 0) warned.missing = false;
        if (check.arrows().isPresent() && !check.arrowsLow()) warned.arrows = false;
        if (!active) return;
        boolean missing = check.total() == 0;
        boolean shortage = poison && !check.state().equals("ok");
        boolean alreadyWarned = missing ? warned.missing : warned.low;
        boolean poisonAlert = shortage && (arrival || !alreadyWarned);
        boolean arrowAlert = hollow && check.arrowsLow() && (arrival || !warned.arrows);
        if (shortage) warned.low = true;
        if (shortage && missing) warned.missing = true;
        if (hollow && check.arrowsLow()) warned.arrows = true;
        // With the arrival check off the first snapshot only establishes the baseline.
        if (arrival && !settings.get(PRERUN_CHECK)) return;
        if (arrival || poisonAlert || arrowAlert) report(check, poison, arrival, poisonAlert, arrowAlert);
    }

    private void report(PoisonCheck check, boolean poison, boolean arrival, boolean poisonAlert, boolean arrowAlert) {
        Map<String, Object> fields = Map.of("poison", check.total(), "toxic", check.toxic(),
                "twilight", check.twilight(), "arrows", check.arrows().orElse(-1L), "state", check.state());
        if (arrival) {
            var summary = new HashMap<>(fields);
            summary.put("level", poison ? check.level() : check.arrowsLow() ? "warning" : "ok");
            triggers.fire(Id.of("combat.kuudra_check"), Map.copyOf(summary));
            if (poisonAlert || arrowAlert || settings.get(PRERUN_SUMMARY)) {
                alerts.chat("Kuudra check: " + Stream.concat(
                        poison ? Stream.of(check.toxic() + " Toxic and " + check.twilight() + " Twilight Arrow Poison") : Stream.empty(),
                        check.arrows().map(n -> n + " arrows").stream()).collect(Collectors.joining(", ")));
            }
        }
        if (!poisonAlert && !arrowAlert) return;
        triggers.fire(Id.of("combat.arrow_poison_low"), fields);
        if (settings.get(TITLE) || !arrival) {
            String message = check.total() == 0 ? "No arrow poison!" : "Arrow poison low (" + check.total() + ")";
            if (!poisonAlert) message = "Arrows low (" + check.arrows().orElseThrow() + ")";
            if (settings.get(TITLE)) alerts.title(message, 2);
            else alerts.line(message, 4);
        }
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
    }

    static Element content(ValueReader reader) {
        if (!reader.get(VISIBLE).orElse(false) || reader.get(TOTAL).isEmpty()) return Element.EMPTY;
        if (KuudraPatterns.fuelTier(reader)) {
            return Ui.card(Ui.header("Arrows left", Ui.value(reader.get(ARROWS).map(Object::toString).orElse("Unknown"),
                    Tone.WARNING)), List.of());
        }
        Tone tone = switch (reader.get(STATE).orElseThrow()) {
            case "missing" -> Tone.DANGER;
            case "low" -> Tone.WARNING;
            default -> Tone.NEUTRAL;
        };
        return Ui.card(Ui.header("Arrow poison", Ui.value(reader.get(TOTAL).orElseThrow().toString(), tone)), List.of(
                Ui.row("Arrows left", reader.get(ARROWS).map(Object::toString).orElse("Unknown")),
                Ui.row("Toxic Poison", reader.get(TOXIC).orElseThrow().toString()),
                Ui.row("Twilight Poison", reader.get(TWILIGHT).orElseThrow().toString())));
    }
}
