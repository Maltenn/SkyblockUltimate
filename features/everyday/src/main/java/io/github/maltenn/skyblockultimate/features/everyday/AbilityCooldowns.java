package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.Entry;
import io.github.maltenn.skyblockultimate.api.item.AbilityLore;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AbilityUsed;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.regex.Pattern;

@RegisterFeature(id = "everyday.cooldowns")
public final class AbilityCooldowns implements Feature {
    private static final String PREFIX = "everyday.cooldowns.";
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Long> ALERT_MIN_SECONDS = Setting.wholeNumber(PREFIX + "alert_min_seconds", 10, 0, 600);
    public static final Setting<Long> MIN_SECONDS = Setting.wholeNumber(PREFIX + "min_seconds", 1, 0, 60);
    public static final Setting<Long> MAX_ROWS = Setting.wholeNumber(PREFIX + "max_rows", 5, 1, 10);
    public static final Setting<Boolean> INCLUDE_PICKAXE = Setting.toggle(PREFIX + "include_pickaxe", true);
    public static final Setting<Boolean> CLICK_DETECTION = Setting.toggle(PREFIX + "click_detection", true);
    public static final Setting<Boolean> HIDE_EGG_CHAT = Setting.toggle(PREFIX + "hide_egg_chat", false);
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");

    public static final ValueKey<Long> ACTIVE = ValueKey.of("cooldowns.active", Long.class);
    public static final ValueKey<String> NEXT_NAME = ValueKey.of("cooldowns.next_name", String.class);
    public static final ValueKey<Double> NEXT_SECONDS = ValueKey.of("cooldowns.next_seconds_left", Double.class);
    private static final ValueKey<String> PICK = ValueKey.of("mining.ability", String.class);
    private static final ValueKey<Long> PICK_LEFT = ValueKey.of("mining.ability_left", Long.class);
    private static final ValueKey<Card> CARD = ValueKey.of("cooldowns.card", Card.class);

    /** Percent, from the teammates of a dungeon run. */
    private static final ValueKey<Long> MAGE = ValueKey.of("dungeon.team_mage_reduction", Long.class);
    /** A Mage waits as long as anyone for these. Source: SkyHanni ItemAbility.kt */
    private static final java.util.Set<String> NOT_REDUCED = java.util.Set.of(
            "Wither Impact", "Wither Shield", "Speed Boost", "Soulcry");
    private static final String CHICKEN_HEAD = "CHICKEN_HEAD";
    private static final String EGG = "Egg";
    /** From the hat's lore, which names no ability that {@link AbilityLore} could read. */
    private static final double EGG_SECONDS = 5;

    private static final String GYRO = "GYROKINETIC_WAND";
    private static final String STORM = "Gravity Storm";
    /** The wand's item description, for a wand whose description names no time. */
    private static final double STORM_SECONDS = 30;
    /**
     * The pull tells of itself by this sound alone: since October 2026 the action bar has no mana line for it (Odin).
     * Sound, pitch and volume: SkyHanni ItemAbilityCooldown.kt; OBSERVED
     */
    private static final String STORM_SOUND = "minecraft:entity.enderman.teleport";
    private static final float STORM_PITCH = 0.61904764f;

    private final CooldownBook book = new CooldownBook();
    private final List<Entry> ready = new ArrayList<>();
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription ticking;
    private Subscription listening;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> active;
    private ValuePublisher<String> nextName;
    private ValuePublisher<Double> nextSeconds;
    private ValuePublisher<io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns> state;
    private ValuePublisher<Card> card;
    private Entry pickaxe;
    /** The abilities of the item last used: the same one is clicked again and again. */
    private SkyblockItem read;
    private List<Pattern> readWith = List.of();
    private List<AbilityLore.Ability> abilities = List.of();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        active = context.own(values.publish(ACTIVE));
        nextName = context.own(values.publish(NEXT_NAME));
        nextSeconds = context.own(values.publish(NEXT_SECONDS));
        state = context.own(values.publish(io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.COOLDOWNS));
        card = context.own(values.publish(CARD));
        ticking = null;
        listening = null;
        clear();
        book.load(settings.get(LEARNED));
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                clear();
                settings.reset(LEARNED);
                refresh(true);
            }
        });
        context.on(AbilityUsed.class, event -> values.get(SkyblockValues.HELD_ITEM).ifPresent(item ->
                abilities(item).stream().filter(a -> a.name().equals(event.ability())).findFirst()
                        .ifPresent(a -> use(item, a, CooldownBook.Source.MANA))));
        context.on(ItemUsed.class, event -> {
            if (!settings.get(CLICK_DETECTION)) return;
            abilities(event.item()).stream()
                    .filter(a -> a.activation().equals("RIGHT CLICK") && a.manaCost() == 0 && a.cooldownSeconds() > 0)
                    .findFirst().ifPresent(a -> use(event.item(), a, CooldownBook.Source.CLICK));
        });
        Sounds sounds = context.service(Sounds.class);
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> listen(sounds)));
        context.own((Subscription) this::unlisten);
        listen(sounds);
        context.on(SoundHeard.class, this::storm);
        ChatPatterns chat = context.service(ChatPatterns.class);
        for (var pattern : List.of(CooldownPatterns.ON_COOLDOWN, CooldownPatterns.CHARGE)) {
            context.own(chat.on(context.featureId(), pattern, m ->
                    values.get(SkyblockValues.HELD_ITEM).ifPresent(item ->
                            correct(item, Double.parseDouble(m.group("seconds"))))));
        }
        context.own(chat.on(context.featureId(), CooldownPatterns.EGG, ignored -> {
            if (wearsChickenHead()) begin(EGG, now -> book.confirm(EGG, CHICKEN_HEAD, EGG_SECONDS, now));
        }));
        // Hidden lines still reach the pattern above, so the timer runs either way.
        context.own(context.service(ChatFilter.class).add(context.featureId(), ChatFilter.Filter.named(
                ChatFilter.Kind.of("Chicken Head egg", settings, HIDE_EGG_CHAT), line ->
                settings.get(HIDE_EGG_CHAT) && CooldownPatterns.EGG.compiled().matcher(line).matches()
                        && wearsChickenHead() ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP)));
        context.own(values.observe(PICK, ignored -> updatePickaxe()));
        context.own(values.observe(PICK_LEFT, ignored -> updatePickaxe()));
        context.own(settings.onChange(INCLUDE_PICKAXE, ignored -> updatePickaxe()));
        context.own(settings.onChange(MIN_SECONDS, ignored -> refresh(false)));
        context.own(settings.onChange(MAX_ROWS, ignored -> refresh(false)));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.cooldowns")
                .name("hud.everyday.cooldowns").placement(Placement.below(Id.of("everyday.effects"), 4))
                .hiddenByDefault().content(AbilityCooldowns::content)
                .preview(CARD, new Card(List.of(new Row("Ice Spray", 2000, 5000),
                        new Row("Fire Veil", 6000, 10000)), 0)).build()));
        refresh(true);
        updatePickaxe();
    }

    private List<AbilityLore.Ability> abilities(SkyblockItem item) {
        var wording = List.of(AbilityLore.ABILITY.compiled(), AbilityLore.MANA.compiled(), AbilityLore.COOLDOWN.compiled());
        if (!item.equals(read) || !wording.equals(readWith)) {
            abilities = AbilityLore.read(item);
            read = item;
            readWith = wording;
        }
        return abilities;
    }

    private Optional<SkyblockItem> heldGyro() {
        return values.get(SkyblockValues.HELD_ITEM).filter(item -> item.id().equals(GYRO));
    }

    /** Sounds are watched only while the wand is in hand. */
    private void listen(Sounds sounds) {
        if (heldGyro().isEmpty()) unlisten();
        else if (listening == null) listening = sounds.watch(Set.of(STORM_SOUND));
    }

    private void unlisten() {
        if (listening != null) listening.close();
        listening = null;
    }

    /** A mana line for the same cast starts nothing more: the book refuses a second start that early. */
    private void storm(SoundHeard sound) {
        if (sound.relative() || !sound.id().equals(STORM_SOUND) || sound.volume() != 1
                || Math.abs(sound.pitch() - STORM_PITCH) > 0.001f) return;
        heldGyro().ifPresent(item -> {
            double seconds = abilities(item).stream().filter(a -> a.name().equals(STORM))
                    .mapToDouble(AbilityLore.Ability::cooldownSeconds).filter(s -> s > 0).findFirst().orElse(STORM_SECONDS);
            use(item, new AbilityLore.Ability(STORM, "LEFT CLICK", 0, seconds), CooldownBook.Source.MANA);
        });
    }

    private void clear() {
        book.forget();
        ready.clear();
        pickaxe = null;
    }

    /** False while the helmet has not been read yet: an unknown hat starts and hides nothing. */
    private boolean wearsChickenHead() {
        return values.get(SkyblockValues.ARMOR_HELMET).filter(item -> item.id().equals(CHICKEN_HEAD)).isPresent();
    }

    private void use(SkyblockItem item, AbilityLore.Ability ability, CooldownBook.Source source) {
        begin(ability.name(), now -> book.start(ability.name(), item.id(), ability.cooldownSeconds(), now, source,
                !NOT_REDUCED.contains(ability.name())));
    }

    private void begin(String ability, LongFunction<Entry> start) {
        long now = clock.millis();
        book.dungeon(values.get(SkyblockValues.ISLAND).orElse("").equals("dungeon"));
        book.mage(values.get(MAGE).orElse(0L));
        Entry previous = book.current(ability);
        if (previous != null && previous.readyMillis() <= now) {
            // Settle a cycle that ended between scheduler ticks before replacing it.
            refresh(false);
            previous = null;
        }
        Entry started = start.apply(now);
        if (started == null) return;
        if (previous != null) {
            // A confirmed early reuse closes the previous cycle without a stale Ready row.
            notifyReady(new Entry(previous.ability(), previous.itemId(), previous.startedMillis(), now));
        }
        changed(started, true);
    }

    private void correct(SkyblockItem item, double seconds) {
        long now = clock.millis();
        book.dungeon(values.get(SkyblockValues.ISLAND).orElse("").equals("dungeon"));
        book.mage(values.get(MAGE).orElse(0L));
        var cooling = book.active(now).stream().filter(e -> e.itemId().equals(item.id())).toList();
        String name;
        if (cooling.size() == 1) name = cooling.getFirst().ability();
        else {
            var lore = abilities(item);
            var timed = lore.stream().filter(a -> a.cooldownSeconds() > 0).toList();
            if (lore.size() == 1) name = lore.getFirst().name();
            else if (timed.size() == 1) name = timed.getFirst().name();
            else return;
        }
        boolean missed = !book.cooling(name, now);
        if (missed && book.current(name) != null) refresh(false);
        changed(book.correct(name, item.id(), seconds, now), missed);
    }

    private void changed(Entry entry, boolean started) {
        ready.removeIf(e -> e.ability().equals(entry.ability()));
        String learned = book.encode();
        if (!learned.equals(settings.get(LEARNED))) settings.set(LEARNED, learned);
        refresh(true);
        if (started) triggers.fire(Id.of("cooldowns.used"), Map.of("ability", entry.ability(),
                "item", entry.itemId(), "seconds", duration(entry) / 1000.0));
    }

    private static long duration(Entry entry) {
        return entry.readyMillis() - entry.startedMillis();
    }

    private void notifyReady(Entry entry) {
        triggers.fire(Id.of("cooldowns.ready"), Map.of("ability", entry.ability(), "item", entry.itemId()));
        if (duration(entry) < settings.get(ALERT_MIN_SECONDS) * 1000) return;
        if (settings.get(TITLE)) alerts.title(entry.ability() + " ready", 1.0);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    // Mining publishes whole seconds, so use the first observed reading as the meter's span.
    private void updatePickaxe() {
        String name = values.get(PICK).orElse("");
        long left = values.get(PICK_LEFT).orElse(-1L);
        long now = clock.millis();
        if (!settings.get(INCLUDE_PICKAXE) || name.isEmpty() || left < 0) pickaxe = null;
        else if (left > 0) {
            long end = now + left * 1000;
            long start = pickaxe == null || !name.equals(pickaxe.ability()) || pickaxe.readyMillis() <= now
                    ? now : pickaxe.startedMillis();
            pickaxe = new Entry(name, "", start, end);
        } else if (pickaxe != null && pickaxe.readyMillis() > now) {
            pickaxe = new Entry(name, "", pickaxe.startedMillis(), now);
        }
        refresh(false);
    }

    private void refresh(boolean changed) {
        long now = clock.millis();
        var expired = book.expire(now);
        var entries = book.active(now);
        if (changed || !expired.isEmpty()) state.set(new io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns(entries));
        active.set((long) entries.size());
        nextName.set(entries.isEmpty() ? "" : entries.getFirst().ability());
        nextSeconds.set(entries.isEmpty() ? 0.0 : (entries.getFirst().readyMillis() - now) / 1000.0);

        ready.addAll(expired);
        ready.removeIf(e -> now >= e.readyMillis() + 1000);
        if (pickaxe != null && now >= pickaxe.readyMillis() + 1000) pickaxe = null;
        List<Entry> shown = new ArrayList<>(entries);
        shown.addAll(ready);
        if (pickaxe != null) shown.add(pickaxe);
        if (shown.isEmpty() && ticking != null) {
            ticking.close();
            ticking = null;
        } else if (!shown.isEmpty() && ticking == null) {
            ticking = scheduler.every(2, () -> refresh(false));
        }
        long minimum = settings.get(MIN_SECONDS) * 1000;
        shown.removeIf(e -> duration(e) < minimum);
        shown.sort(Comparator.comparingLong(Entry::readyMillis));
        if (shown.isEmpty()) card.clear();
        else {
            var rows = shown.stream().limit(settings.get(MAX_ROWS))
                    .map(e -> new Row(e.ability(), e.readyMillis() - now, duration(e))).toList();
            card.set(new Card(rows, shown.size() - rows.size()));
        }
        expired.forEach(this::notifyReady);
    }

    private record Row(String name, long left, long total) {
        void append(List<Element> body) {
            Tone tone = left <= 0 ? Tone.SUCCESS : Tone.NEUTRAL;
            String time = left <= 0 ? "Ready" : "in " + ActiveEffects.shortTime((left + 999) / 1000);
            body.add(Ui.row(name, time, tone));
            body.add(Ui.meter(left <= 0 ? 1f : 1f - (float) left / total, left <= 0 ? Tone.SUCCESS : Tone.ACCENT));
        }
    }

    private record Card(List<Row> rows, int more) {
        Element draw() {
            List<Element> body = new ArrayList<>();
            rows.forEach(row -> row.append(body));
            if (more > 0) body.add(Ui.hint("+" + more + " more"));
            return Ui.card(Element.EMPTY, body);
        }
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(Card::draw).orElse(Element.EMPTY);
    }
}
