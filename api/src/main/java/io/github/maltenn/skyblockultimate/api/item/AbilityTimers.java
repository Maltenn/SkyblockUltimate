package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.Entry;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AbilityUsed;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.regex.Pattern;

/**
 * Times the abilities of the player's items and publishes them as {@link AbilityCooldowns#COOLDOWNS}, with
 * {@code cooldowns.active}, {@code cooldowns.next_name} and {@code cooldowns.next_seconds_left}. The cooldown card and
 * the marks on item slots live in two modules: each joins {@link #READING}, so neither depends on the other's switch.
 * Fires {@code cooldowns.used} and {@code cooldowns.ready}.
 */
@Experimental
public final class AbilityTimers implements Feature {
    public static final SharedReading<AbilityTimers> READING = new SharedReading<>(AbilityTimers::new);
    public static final Setting<Boolean> CLICK_DETECTION = Setting.toggle("everyday.cooldowns.click_detection", true);
    /** Durations that differ from the lore, for the next game. */
    public static final Setting<String> LEARNED = Setting.text("everyday.cooldowns.learned", "");
    public static final ValueKey<Long> ACTIVE = ValueKey.of("cooldowns.active", Long.class);
    public static final ValueKey<String> NEXT_NAME = ValueKey.of("cooldowns.next_name", String.class);
    public static final ValueKey<Double> NEXT_SECONDS = ValueKey.of("cooldowns.next_seconds_left", Double.class);
    private static final String SECONDS = "(?<seconds>\\d{1,8}(?:\\.\\d+)?)s";
    /** Source: Skyblocker AbilityFilter.java; OBSERVED */
    private static final TextPattern ON_COOLDOWN = TextPattern.anchored("cooldowns.on_cooldown", "on cooldown for",
            "This ability is on cooldown for " + SECONDS + "\\.", "This ability is on cooldown for 4s.",
            "This ability is on cooldown for 42s.");
    /** Source: Skyblocker AbilityFilter.java; OBSERVED */
    private static final TextPattern CHARGE = TextPattern.anchored("cooldowns.charge", "No more charges",
            "No more charges, next one in " + SECONDS + "!", "No more charges, next one in 0.5s!",
            "No more charges, next one in 13.2s!");
    /** Source: SkyHanni ChickenHeadTimer.kt; OBSERVED */
    public static final TextPattern EGG = TextPattern.anchored("cooldowns.egg", "laid an egg",
            "You laid an egg!", "You laid an egg!");

    /** Percent, from the teammates of a dungeon run. */
    private static final ValueKey<Long> MAGE = ValueKey.of("dungeon.team_mage_reduction", Long.class);
    /** A Mage waits as long as anyone for these. Source: SkyHanni ItemAbility.kt */
    private static final Set<String> NOT_REDUCED = Set.of(
            "Wither Impact", "Wither Shield", "Speed Boost", "Soulcry");
    private static final String CHICKEN_HEAD = "CHICKEN_HEAD";
    private static final String EGG_NAME = "Egg";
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
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription ticking;
    private Subscription listening;
    private Triggers triggers;
    private ValuePublisher<Long> active;
    private ValuePublisher<String> nextName;
    private ValuePublisher<Double> nextSeconds;
    private ValuePublisher<AbilityCooldowns> state;
    /** The abilities of the item last used: the same one is clicked again and again. */
    private SkyblockItem read;
    private List<Pattern> readWith = List.of();
    private List<AbilityLore.Ability> abilities = List.of();

    private AbilityTimers() {}

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        triggers = context.service(Triggers.class);
        active = context.own(values.publish(ACTIVE));
        nextName = context.own(values.publish(NEXT_NAME));
        nextSeconds = context.own(values.publish(NEXT_SECONDS));
        state = context.own(values.publish(AbilityCooldowns.COOLDOWNS));
        book.load(settings.get(LEARNED));
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                book.forget();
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
        for (var pattern : List.of(ON_COOLDOWN, CHARGE)) {
            context.own(chat.on(context.featureId(), pattern, m ->
                    values.get(SkyblockValues.HELD_ITEM).ifPresent(item ->
                            correct(item, Double.parseDouble(m.group("seconds"))))));
        }
        context.own(chat.on(context.featureId(), EGG, ignored -> {
            if (wearsChickenHead(values)) begin(EGG_NAME, now -> book.confirm(EGG_NAME, CHICKEN_HEAD, EGG_SECONDS, now));
        }));
        refresh(true);
    }

    /**
     * Shows these timers instead of what was read, until the next cast: for tests and pictures. Null is the tick in
     * which the reading moves from one feature to another.
     */
    @Internal
    public void show(AbilityCooldowns timers) {
        if (timers == null) state.clear();
        else state.set(timers);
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

    /** False while the helmet has not been read yet: an unknown hat starts and hides nothing. */
    public static boolean wearsChickenHead(Values values) {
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
            // A confirmed early reuse closes the previous cycle.
            ready(previous);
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
        String learned = book.encode();
        if (!learned.equals(settings.get(LEARNED))) settings.set(LEARNED, learned);
        refresh(true);
        if (started) triggers.fire(Id.of("cooldowns.used"), Map.of("ability", entry.ability(),
                "item", entry.itemId(), "seconds", duration(entry) / 1000.0));
    }

    private static long duration(Entry entry) {
        return entry.readyMillis() - entry.startedMillis();
    }

    private void ready(Entry entry) {
        triggers.fire(Id.of("cooldowns.ready"), Map.of("ability", entry.ability(), "item", entry.itemId()));
    }

    private void refresh(boolean changed) {
        long now = clock.millis();
        var expired = book.expire(now);
        var entries = book.active(now);
        if (changed || !expired.isEmpty()) state.set(new AbilityCooldowns(entries));
        active.set((long) entries.size());
        nextName.set(entries.isEmpty() ? "" : entries.getFirst().ability());
        nextSeconds.set(entries.isEmpty() ? 0.0 : (entries.getFirst().readyMillis() - now) / 1000.0);
        if (entries.isEmpty() && ticking != null) {
            ticking.close();
            ticking = null;
        } else if (!entries.isEmpty() && ticking == null) {
            ticking = scheduler.every(2, () -> refresh(false));
        }
        expired.forEach(this::ready);
    }
}
