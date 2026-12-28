package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Saver.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.invincibility")
public final class Invincibility implements Feature {
    private static final String ID = "dungeons.invincibility";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final Setting<Boolean> READY_ALERT = Setting.toggle(ID + ".ready_alert", true);
    public static final Setting<Boolean> SWAP_HINT = Setting.toggle(ID + ".swap_hint", true);
    public static final Setting<Boolean> ITEM_BAR = Setting.toggle(ID + ".item_bar", true);
    public static final Setting<Boolean> ITEM_TEXT = Setting.toggle(ID + ".item_text", true).more();
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Boolean> TRACK_PHOENIX = Setting.toggle(ID + ".phoenix", true).more();
    public static final Setting<Long> MAGE_REDUCTION = Setting.wholeNumber(ID + ".mage_reduction", 0, 0, 50);
    public static final Setting<Long> BONZO_COOLDOWN =
            Setting.wholeNumber(ID + ".bonzo_cooldown", BONZO.cooldown, 10, 900);
    public static final Setting<Double> BONZO_INVINCIBLE =
            Setting.number(ID + ".bonzo_invincible", BONZO.window, .5, 10);
    public static final Setting<Long> SPIRIT_COOLDOWN =
            Setting.wholeNumber(ID + ".spirit_cooldown", SPIRIT.cooldown, 5, 300);
    public static final Setting<Double> SPIRIT_INVINCIBLE =
            Setting.number(ID + ".spirit_invincible", SPIRIT.window, .5, 10);
    public static final Setting<Long> PHOENIX_COOLDOWN =
            Setting.wholeNumber(ID + ".phoenix_cooldown", PHOENIX.cooldown, 10, 600);
    public static final Setting<Double> PHOENIX_INVINCIBLE =
            Setting.number(ID + ".phoenix_invincible", PHOENIX.window, .5, 10);

    public static final ValueKey<Long> INVINCIBLE_TENTHS = ValueKey.of("dungeon.saver_invincible_tenths", Long.class);
    public static final ValueKey<Long> BONZO_SECONDS = ValueKey.of("dungeon.saver_bonzo_seconds", Long.class);
    public static final ValueKey<Long> SPIRIT_SECONDS = ValueKey.of("dungeon.saver_spirit_seconds", Long.class);
    public static final ValueKey<Long> PHOENIX_SECONDS = ValueKey.of("dungeon.saver_phoenix_seconds", Long.class);
    public static final ValueKey<Long> READY_COUNT = ValueKey.of("dungeon.saver_ready_count", Long.class);
    public static final ValueKey<Long> PROCS = ValueKey.of("dungeon.saver_procs", Long.class);
    public static final ValueKey<String> WORN = ValueKey.of("dungeon.saver_worn", String.class);
    private static final ValueKey<Card> CARD = ValueKey.of("dungeon.saver_card", Card.class);

    /** Cooldowns run on while the player changes islands. */
    private static final class Kept {
        final SaverClock clock = new SaverClock();
        Saver helmet;
        String profile = "";
        long leftAt;

        void forget() {
            clock.clear();
            helmet = null;
        }
    }

    private static final Setting<Boolean> ENABLED = Setting.toggle(ID + ".enabled", true);
    private static final long TRANSFER_MILLIS = 60_000;
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept;
    private SaverClock clock;
    private final Set<Saver> carried = EnumSet.noneOf(Saver.class);
    private final Set<String> inspected = new HashSet<>();
    private final Map<Saver, ValuePublisher<Long>> seconds = new EnumMap<>(Saver.class);
    private FeatureContext context;
    private InstantSource time;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> window, readyCount, procs;
    private ValuePublisher<String> worn;
    private ValuePublisher<Card> card;
    private Card last;
    private Subscription timer;
    /** The mask on the player's head: read, or the last one that proved it was on. */
    private Saver helmet;
    private boolean phoenixActive;
    private int phoenixLevel;
    private String island;
    private int reduction;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        time = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        kept = KEPT.of(values);
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        clock = kept.clock;
        helmet = kept.helmet;
        // Ready since long before the player came back is no news.
        if (time.millis() - kept.leftAt > TRANSFER_MILLIS) clock.readyEdges(time.millis());
        context.own(() -> {
            kept.leftAt = time.millis();
            kept.helmet = helmet;
            if (!settings.get(ENABLED)) kept.forget();
        });
        window = context.own(values.publish(INVINCIBLE_TENTHS));
        readyCount = context.own(values.publish(READY_COUNT));
        procs = context.own(values.publish(PROCS));
        worn = context.own(values.publish(WORN));
        card = context.own(values.publish(CARD));
        seconds.put(BONZO, context.own(values.publish(BONZO_SECONDS)));
        seconds.put(SPIRIT, context.own(values.publish(SPIRIT_SECONDS)));
        seconds.put(PHOENIX, context.own(values.publish(PHOENIX_SECONDS)));

        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Masks and Phoenix")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 320)).show(Show.WHEN_ACTIVE)
                // Up while invincible and for a moment after a save, a swap or a mask getting ready.
                // Not on the card itself: its countdown would keep it up for the whole cooldown.
                .activity(PROCS, READY_COUNT, WORN).happening(Invincibility::invincible)
                .content(Invincibility::content)
                .preview(CARD, new Card(0, List.of(new Row(BONZO, 252, true),
                        new Row(SPIRIT, 0, false), new Row(PHOENIX, 41, false)), false, 0))
                .build()));
        var slots = context.service(SlotOverlays.class);
        context.own(slots.addBar(context.featureId(), item -> ofItem(item.id()).flatMap(this::bar)));
        context.own(slots.add(context.featureId(), (item, menu) -> ofItem(item.id()).flatMap(this::text)));
        context.own(context.service(Tooltips.class).add(context.featureId(),
                item -> ofItem(item.id()).map(this::tooltip).orElse(List.of())));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SaverPatterns.BONZO, match -> proc(BONZO)));
        context.own(chat.on(context.featureId(), SaverPatterns.SPIRIT, match -> proc(SPIRIT)));
        context.own(chat.on(context.featureId(), SaverPatterns.PHOENIX, match -> proc(PHOENIX)));
        context.on(InventorySnapshot.class, this::inventory);
        context.on(PetReading.class, this::pet);
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) return;
            if (identify(id.get())) reset();
            // The pet was out before the ID arrived: no new reading is coming.
            id.flatMap(context.service(PetHistory.class)::last).ifPresent(this::pet);
        }));
        context.own(values.observe(SkyblockValues.ISLAND, id -> configure()));
        context.own(values.observe(SkyblockValues.ARMOR_HELMET, item -> {
            wear(item);
            tick();
        }));
        wear(values.get(SkyblockValues.ARMOR_HELMET));
        for (var setting : List.of(HUD, TRACK_PHOENIX, LEARN, MAGE_REDUCTION, BONZO_COOLDOWN,
                SPIRIT_COOLDOWN, PHOENIX_COOLDOWN, BONZO_INVINCIBLE, SPIRIT_INVINCIBLE, PHOENIX_INVINCIBLE)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        configure();
        Profiles.key(values).flatMap(context.service(PetHistory.class)::last).ifPresent(this::pet);
    }

    private void configure() {
        island = context.service(Values.class).get(SkyblockValues.ISLAND).orElse("");
        reduction = "dungeon".equals(island) ? settings.get(MAGE_REDUCTION).intValue() : 0;
        clock.modifiers(island, reduction, settings.get(LEARN));
        clock.configure(BONZO, settings.get(BONZO_COOLDOWN), settings.get(BONZO_INVINCIBLE));
        clock.configure(SPIRIT, settings.get(SPIRIT_COOLDOWN), settings.get(SPIRIT_INVINCIBLE));
        clock.configure(PHOENIX, settings.get(PHOENIX_COOLDOWN), phoenixWindow());
        tick();
    }

    /** Returns true for another profile than the kept one. */
    private boolean identify(String id) {
        boolean other = !kept.profile.isEmpty() && !kept.profile.equals(id);
        kept.profile = id;
        if (other) kept.forget();
        return other;
    }

    /**
     * Rekindle lasts 2 seconds at level 1 and 4 at level 100 (NotEnoughUpdates-REPO petnums.json,
     * Odin InvincibilityTimer.kt uses 4). A length the player set himself wins.
     */
    private double phoenixWindow() {
        double set = settings.get(PHOENIX_INVINCIBLE);
        if (phoenixLevel <= 0 || set != PHOENIX_INVINCIBLE.defaultValue()) return set;
        return 2 + 2 * (Math.min(phoenixLevel, 100) - 1) / 99.0;
    }

    private void reset() {
        kept.forget();
        inspected.clear();
        carried.clear();
        wear(context.service(Values.class).get(SkyblockValues.ARMOR_HELMET));
        phoenixActive = false;
        phoenixLevel = 0;
        configure();
    }

    private void wear(Optional<SkyblockItem> item) {
        helmet = item.flatMap(worn -> ofItem(worn.id())).orElse(null);
        if (helmet != null) inspect(helmet, item.get());
    }

    /** False for a bare head, a vanilla helmet or a failed read: then only a save tells. */
    private boolean helmetRead() {
        return context.service(Values.class).get(SkyblockValues.ARMOR_HELMET).isPresent();
    }

    private void inspect(Saver saver, SkyblockItem item) {
        if (!inspected.add(item.uuid().orElse(item.id()))) return;
        for (String line : item.lore()) {
            var match = SaverPatterns.COOLDOWN.compiled().matcher(line);
            if (match.matches()) {
                clock.learnLore(saver, Long.parseLong(match.group("seconds")));
                return;
            }
        }
    }

    private void pet(PetReading pet) {
        phoenixActive = !pet.dismissed() && CluePatterns.PET.compiled().matcher(pet.name()).matches();
        if (phoenixActive && pet.level() > 0 && pet.level() != phoenixLevel) {
            phoenixLevel = pet.level();
            configure();
        } else tick();
    }

    private void inventory(InventorySnapshot snapshot) {
        boolean previouslyCarried = carried.contains(helmet);
        carried.clear();
        for (int slot = 0; slot < 36; slot++) {
            var item = snapshot.slots().get(slot);
            Saver saver = item == null ? null : ofItem(item.id()).orElse(null);
            if (saver == null) continue;
            carried.add(saver);
            inspect(saver, item);
        }
        if (!previouslyCarried && carried.contains(helmet) && !helmetRead()) helmet = null;
        tick();
    }

    private void proc(Saver saver) {
        if (saver == PHOENIX && !settings.get(TRACK_PHOENIX)) return;
        long now = time.millis();
        boolean shortened = clock.proc(saver, now);
        if (saver != PHOENIX && !helmetRead()) helmet = saver;
        long tenths = tenths(clock.invincibleLeft(saver, now));
        long cooldown = seconds(clock.cooldownMillis(saver));
        String message = saver.label + " saved you · safe for " + duration(tenths);
        String swap = saver == PHOENIX || !settings.get(SWAP_HINT) ? "" : carried.stream()
                .filter(other -> other != saver && other != helmet && clock.ready(other, now))
                .map(other -> other.display + " ready: swap helmets").findFirst().orElse("");
        // The swap has to happen while the player is safe: it never waits for another line.
        if (settings.get(TITLE)) {
            alerts.title(message, 1.5);
            if (!swap.isEmpty()) alerts.urgent(swap, 3);
        } else alerts.urgent(swap.isEmpty() ? message : message + " · " + swap, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        tick();
        if (shortened) triggers.fire(Id.of("dungeon.saver_learned"), Map.of("saver", saver.key, "seconds", cooldown));
        triggers.fire(Id.of("dungeon.saver_proc"), Map.of("saver", saver.key, "island", island,
                "invincible_tenths", tenths, "cooldown_seconds", cooldown, "learned", clock.learned(saver)));
    }

    private void tick() {
        long now = time.millis();
        boolean phoenix = settings.get(TRACK_PHOENIX);
        var edges = clock.readyEdges(now);
        var rows = new ArrayList<Row>();
        long remaining = 0, ready = 0, count = 0;
        boolean learned = false, busy = false;
        for (Saver saver : Saver.values()) {
            var publisher = seconds.get(saver);
            if (saver == PHOENIX && !phoenix) {
                publisher.clear();
                continue;
            }
            boolean available = saver == PHOENIX ? phoenixActive : saver == helmet || carried.contains(saver);
            long left = seconds(clock.cooldownLeft(saver, now));
            long uses = clock.procCount(saver);
            count += uses;
            remaining = Math.max(remaining, clock.invincibleLeft(saver, now));
            busy |= left > 0;
            if (available && left == 0) ready++;
            if (available || left > 0) publisher.set(left);
            else publisher.clear();
            if (available || left > 0 || saver == helmet || (saver == PHOENIX && uses > 0)) {
                rows.add(new Row(saver, left, saver == helmet));
                learned |= clock.learned(saver);
            }
        }
        if (remaining > 0) window.set(tenths(remaining));
        else window.clear();
        if (helmet == null) worn.clear();
        else worn.set(helmet.key);
        readyCount.set(ready);
        procs.set(count);
        Card next = settings.get(HUD) && !rows.isEmpty()
                ? new Card(tenths(remaining), rows, learned, reduction) : null;
        if (!Objects.equals(last, next)) {
            last = next;
            if (next == null) card.clear();
            else card.set(next);
        }
        if (busy || remaining > 0) {
            if (timer == null) timer = context.scheduler().every(5, this::tick);
        } else if (timer != null) {
            timer.close();
            timer = null;
        }
        for (Saver saver : edges) {
            if (saver == PHOENIX && !phoenix) continue;
            if (settings.get(READY_ALERT)) alerts.line(saver.display + " ready", 3);
            triggers.fire(Id.of("dungeon.saver_ready"), Map.of("saver", saver.key));
        }
    }

    private Optional<ItemBar> bar(Saver saver) {
        long now = time.millis();
        if (!settings.get(ITEM_BAR) || clock.ready(saver, now)) return Optional.empty();
        float fill = clock.fill(saver, now);
        return Optional.of(new ItemBar(fill, fill < .5f ? TooltipLine.RED : TooltipLine.GOLD));
    }

    private Optional<SlotDecoration> text(Saver saver) {
        long left = seconds(clock.cooldownLeft(saver, time.millis()));
        if (!settings.get(ITEM_TEXT) || left == 0) return Optional.empty();
        String label = left > 99 ? (left + 59) / 60 + "m" : Long.toString(left);
        return Optional.of(SlotDecoration.text(label, TooltipLine.GOLD));
    }

    private List<TooltipLine> tooltip(Saver saver) {
        if (!settings.get(TOOLTIP)) return List.of();
        long left = seconds(clock.cooldownLeft(saver, time.millis()));
        if (left == 0) return List.of(new TooltipLine("Ready", TooltipLine.GREEN));
        var line = new TooltipLine("Cooldown left: " + minutes(left), TooltipLine.GOLD);
        return clock.estimated(saver) ? List.of(line, new TooltipLine("Estimated", TooltipLine.GRAY)) : List.of(line);
    }

    private static long seconds(long millis) { return (millis + 999) / 1000; }
    private static long tenths(long millis) { return (millis + 99) / 100; }
    private static String duration(long tenths) { return tenths / 10 + "." + tenths % 10 + "s"; }
    private static String minutes(long seconds) {
        return SkyblockCalendar.countdown(seconds);
    }

    private record Row(Saver saver, long left, boolean worn) {}
    private record Card(long tenths, List<Row> rows, boolean learned, int reduction) {}

    private static boolean invincible(ValueReader values) {
        return values.get(INVINCIBLE_TENTHS).isPresent();
    }

    static Element content(ValueReader values) {
        // Read so that the HUD watches them from the start: the card alone is drawn.
        for (var key : List.of(PROCS, READY_COUNT, WORN)) values.get(key);
        return values.get(CARD)
                .map(card -> render(card, values.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY);
    }

    private static Element render(Card card, boolean expanded) {
        var header = card.tenths > 0 ? Ui.header("Invincible", Ui.value(duration(card.tenths) + " left", Tone.SUCCESS))
                : Element.EMPTY;
        // One block: every saver stays on the closed card, and its name says what the time is about.
        var savers = new ArrayList<Element>();
        for (var row : card.rows) {
            // Not a warning tone near the end: a card that warns stays up.
            Tone tone = row.left == 0 ? Tone.SUCCESS : Tone.NEUTRAL;
            savers.add(Ui.row(row.saver.label, (row.left == 0 ? "Ready" : "Ready in " + minutes(row.left))
                    + (row.worn ? " · Worn" : ""), tone));
        }
        var body = new ArrayList<Element>();
        if (!savers.isEmpty()) body.add(new Element.Flow(false, savers, Ui.ROW_GAP, Align.STRETCH));
        if (expanded && card.learned) body.add(Ui.hint("Cooldown learned from your saves"));
        if (expanded && card.reduction > 0) body.add(Ui.hint("Cooldown reduction " + card.reduction + "%"));
        return Ui.card(header, body);
    }
}
