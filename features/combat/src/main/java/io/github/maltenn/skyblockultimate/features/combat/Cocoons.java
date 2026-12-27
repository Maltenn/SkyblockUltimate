package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** Your cocoons, what is inside and when they hatch. Read-only. */
@RegisterFeature(id = "combat.cocoon")
public final class Cocoons implements Feature {
    private static final String PREFIX = "combat.cocoon.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<Boolean> OWN_TITLE = Setting.toggle(PREFIX + "own_title", false);
    public static final Setting<Boolean> OWN_SOUND = Setting.toggle(PREFIX + "own_sound", false);
    public static final Setting<Boolean> SLAYER_TITLE = Setting.toggle(PREFIX + "slayer_title", false);
    public static final Setting<Boolean> SLAYER_SOUND = Setting.toggle(PREFIX + "slayer_sound", false);
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", true);
    public static final Setting<Boolean> SLAYER_ONLY = Setting.toggle(PREFIX + "slayer_only", false);
    /** Our own warp keys ask for a second press while a rare mob of yours is in a cocoon. */
    public static final Setting<Boolean> WARP_GUARD = Setting.toggle(PREFIX + "warp_guard", true);
    public static final Setting<Boolean> GUESS = Setting.toggle(PREFIX + "guess", true).more();
    public static final Setting<String> WARN_NAMES = Setting.text(PREFIX + "warn_names", "");
    public static final Setting<String> COCOON_TEXTURES = Setting.text(PREFIX + "cocoon_textures", "");
    public static final Setting<Long> DEFAULT_HATCH = Setting.wholeNumber(PREFIX + "default_hatch", 64, 20, 150);

    public static final ValueKey<Long> COUNT = ValueKey.of("cocoon.count", Long.class);
    public static final ValueKey<String> LAST_NAME = ValueKey.of("cocoon.last_name", String.class);
    public static final ValueKey<Boolean> SLAYER = ValueKey.of("cocoon.slayer", Boolean.class);
    public static final ValueKey<Double> HATCH_SECONDS = ValueKey.of("cocoon.hatch_seconds", Double.class);
    public static final ValueKey<String> TEXTURE = ValueKey.of("cocoon.texture", String.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("cocoon.session", Long.class);
    /** Your rare mob or slayer boss while its cocoon holds. Whoever sends a warp for a key asks first. */
    public static final ValueKey<String> RARE = ValueKey.of("cocoon.rare", String.class);
    private static final ValueKey<Element> CARD = ValueKey.of("cocoon.card", Element.class);
    private static final int EARLY = 0xff55ff88;
    private static final int SOON = 0xffffcc55;
    private static final int BURST = 0xffff5555;
    /** A cocoon may open a little later than the others did. */
    private static final long LATE_MILLIS = 1000;

    private final CocoonTimes times = new CocoonTimes();
    private final CocoonWatch watch = new CocoonWatch();
    private List<CocoonWatch.Cocoon> live = List.of();
    private Set<String> textures;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Mobs mobs;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Element> card;
    private ValuePublisher<Long> count;
    private ValuePublisher<Double> hatch;
    private ValuePublisher<String> texture;
    private ValuePublisher<Boolean> slayer;
    private ValuePublisher<String> rare;
    private String rareMob = "";
    private long rareUntil;
    private boolean rift;
    private long armedUntil;
    private long slayerUntil;
    private long lastUntil;
    private static final WarpMemory<AtomicLong> CATCHES = new WarpMemory<>(AtomicLong::new, WarpMemory.SESSION);
    private AtomicLong catches;
    private String last = "";
    private long painted = -1;
    private double estimate;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0xFF5555, Tone.DANGER);
        values = context.service(Values.class);
        count = context.own(values.publish(COUNT));
        hatch = context.own(values.publish(HATCH_SECONDS));
        texture = context.own(values.publish(TEXTURE));
        slayer = context.own(values.publish(SLAYER));
        rare = context.own(values.publish(RARE));
        card = context.own(values.publish(CARD));
        var session = context.own(values.publish(SESSION));
        var name = context.own(values.publish(LAST_NAME));
        catches = CATCHES.open(context, fresh -> {
            catches = fresh;
            session.set(0L);
        });
        session.set(catches.get());
        reset(values.get(SkyblockValues.ISLAND).orElse(""));
        textures = entries(settings.get(COCOON_TEXTURES));
        context.own(settings.onChange(COCOON_TEXTURES, csv -> textures = entries(csv)));
        context.own(settings.onChange(WARP_GUARD, on -> {
            if (!on) release();
        }));
        context.own(settings.onChange(DEFAULT_HATCH, ignored -> estimate()));
        context.own(settings.onChange(HUD, ignored -> redraw()));
        context.own(settings.onChange(LABELS, ignored -> redraw()));
        context.own(settings.onChange(SLAYER_ONLY, ignored -> redraw()));
        context.on(GameContextChanged.class, e -> reset(e.current().island().orElse("")));
        context.on(MobsUpdated.class, this::read);
        context.scheduler().every(20, this::refresh);

        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), CocoonPatterns.CAUGHT, match -> {
            if (rift) return;
            last = match.group("name").strip();
            lastUntil = clock.millis() + 20_000;
            arm(last);
            if (CocoonRares.contains(last)) hold(last);
            name.set(last);
            session.set(catches.incrementAndGet());
            Set<String> targets = entries(settings.get(WARN_NAMES).toLowerCase(Locale.ROOT));
            if (targets.isEmpty() || targets.stream().anyMatch(last.toLowerCase(Locale.ROOT)::contains)) {
                if (settings.get(OWN_TITLE)) alerts.title("Cocooned " + last, 1.5);
                if (settings.get(OWN_SOUND)) alerts.sound(Alerts.Sound.MOB);
            }
            triggers.fire(Id.of("cocoon.caught"), Map.of("name", last));
            redraw();
        }));
        context.own(chat.on(context.featureId(), CocoonPatterns.SLAYER, ignored -> {
            if (rift) return;
            arm("");
            hold("Slayer boss");
            slayerUntil = clock.millis() + 6000;
            slayer.set(true);
            context.scheduler().after(120, this::refresh);
            if (settings.get(SLAYER_TITLE)) alerts.title("Slayer boss cocooned", 1.5);
            else alerts.urgent("Slayer boss cocooned", 2);
            if (settings.get(SLAYER_SOUND)) alerts.sound(Alerts.Sound.MOB);
            triggers.fire(Id.of("cocoon.slayer"), Map.of());
        }));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.cocoon").hiddenByDefault()
                .name("hud.combat.cocoon").placement(Placement.screen(Anchor.TOP_LEFT, 8, 180))
                .content(Cocoons::content).activity(CARD)
                .preview(CARD, Ui.card(Ui.header("Cocoons", Ui.chip("1 near", Tone.NEUTRAL)),
                        List.of(Ui.row("Crypt Ghoul", "3.4s left"), Ui.meter(.53f))))
                .build()));
    }

    private static Set<String> entries(String csv) {
        Set<String> result = new HashSet<>();
        for (String part : csv.split(",")) if (!part.isBlank()) result.add(part.strip());
        return result;
    }

    private void arm(String name) {
        armedUntil = clock.millis() + 4000;
        watch.arm(name);
    }

    private void hold(String mob) {
        if (!settings.get(WARP_GUARD)) return;
        rareMob = mob;
        rare.set(mob);
        rareUntil = clock.millis() + Math.round(estimate * 1000) + LATE_MILLIS;
    }

    private void release() {
        rareUntil = 0;
        rare.clear();
    }

    private void reset(String island) {
        rift = island.equals("rift");
        release();
        watch.clear();
        times.clear();
        live = List.of();
        slayerUntil = armedUntil = lastUntil = 0;
        slayer.set(false);
        count.set(0L);
        texture.clear();
        estimate();
    }

    private void estimate() {
        estimate = times.estimate(settings.get(DEFAULT_HATCH) / 10.0);
        hatch.set(estimate);
        redraw();
    }

    private void read(MobsUpdated event) {
        if (rift) return;
        watch.others(settings.get(OTHERS));
        String before = watch.texture();
        var update = watch.update(mobs.heads(), event.mobs(), mobs.player(), textures,
                settings.get(GUESS), armedUntil, clock.millis());
        if (!before.equals(watch.texture())) {
            if (watch.texture().isEmpty()) texture.clear();
            else texture.set(watch.texture());
        }
        if (live != update.live()) {
            live = update.live();
            count.set((long) live.size());
            painted = -1;
        }
        if (!update.ended().isEmpty()) {
            for (var end : update.ended()) if (end.whole()) times.record(end.lifetimeMillis() / 1000.0);
            estimate();
            for (var end : update.ended()) {
                if (!end.hatched()) continue;
                if (rareUntil != 0 && end.cocoon().name().equals(rareMob)) release();
                triggers.fire(Id.of("cocoon.hatched"),
                        Map.of("name", end.cocoon().name(), "seconds", end.lifetimeMillis() / 1000.0));
            }
        }
        refresh();
    }

    /** In a quest: the boss, its minibosses and whatever has no name yet. */
    static boolean wanted(String name, String quest) {
        if (quest == null || name.equals("Mob")) return true;
        var target = MinibossRoster.quest(quest).orElse(null);
        return SlayerLevels.fromBoss(name) != null || target == null || MinibossRoster.isMiniboss(name, target);
    }

    private void redraw() {
        painted = -1;
        refresh();
    }

    private void refresh() {
        long now = clock.millis();
        if (slayerUntil != 0 && now >= slayerUntil) {
            slayerUntil = 0;
            slayer.set(false);
        }
        if (rareUntil != 0 && now >= rareUntil) release();
        boolean recent = now < lastUntil;
        if (!recent && live.isEmpty()) {
            if (painted != 0) {
                card.clear();
                shapes.set(List.of());
                painted = 0;
            }
            return;
        }
        // A chat-only last catch stays unchanged until its expiry.
        long stamp = live.isEmpty() ? -2 : now / 100 + 1;
        if (painted == stamp) return;
        painted = stamp;
        List<Shape> labels = new ArrayList<>();
        List<Element> rows = new ArrayList<>();
        var quest = settings.get(SLAYER_ONLY) ? values.get(SlayerTracker.BOSS).orElse(null) : null;
        int near = 0;
        for (var c : live) {
            if (!wanted(c.name(), quest)) continue;
            int i = near++;
            double left = estimate - (now - c.startedMillis()) / 1000.0;
            String time = left <= 0 ? "Hatching" : String.format(Locale.ROOT, "%.1fs", Math.max(.1, left));
            Tone tone = left < 1 ? Tone.DANGER : left <= estimate / 2 ? Tone.WARNING : Tone.NEUTRAL;
            if (settings.get(LABELS)) {
                int color = tone == Tone.DANGER ? BURST : tone == Tone.WARNING ? SOON : EARLY;
                labels.add(new Shape.Label(c.position().add(0, 1.5, 0), c.name() + " · " + (left <= 0 ? "hatching" : time), color, false, false));
            }
            if (i < 4 && settings.get(HUD)) {
                rows.add(Ui.row(c.name(), left <= 0 ? time : time + " left", tone));
                rows.add(HealthLabel.meter(Math.clamp(left / estimate, 0, 1), tone));
            }
        }
        shapes.set(labels);
        if (recent) rows.add(Ui.row("Last", last));
        if (settings.get(HUD) && !rows.isEmpty()) {
            card.set(Ui.card(Ui.header("Cocoons", Ui.chip(near + " near", Tone.NEUTRAL)), rows));
        } else card.clear();
    }

    static Element content(ValueReader values) {
        return values.get(CARD).orElse(Element.EMPTY);
    }
}
