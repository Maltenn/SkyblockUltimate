package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Advice;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Attunement;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Dagger;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Tier;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

/** Hellion Shield guidance on the slayer card. All readings await a live recording. */
@RegisterFeature(id = "combat.blaze_daggers", islands = {"crimson_isle"})
public final class BlazeDaggers implements Feature {
    public static final Setting<Boolean> SOUND = Setting.toggle("combat.blaze_daggers.sound", true);
    public static final Setting<Boolean> TITLE = Setting.toggle("combat.blaze_daggers.title", false);
    public static final Setting<Boolean> HIDE_CHAT = Setting.toggle("combat.blaze_daggers.hide_chat", false);
    /** When your Burning Vengeance strikes: see {@link Vengeance}. */
    public static final Setting<Boolean> VENGEANCE = Setting.toggle("combat.blaze_daggers.vengeance", true);

    /** Boxes in the attunement's colour: your demons here, your boss through {@link BossHighlight}. */
    public static final Setting<Boolean> BOX = Setting.toggle("combat.blaze_daggers.box", false);

    public static final ValueKey<String> ATTUNEMENT = ValueKey.of("slayer.blaze_attunement", String.class);
    public static final ValueKey<Long> HITS_LEFT = ValueKey.of("slayer.blaze_hits_left", Long.class);
    public static final ValueKey<String> DAGGER = ValueKey.of("slayer.blaze_dagger", String.class);
    public static final ValueKey<String> DAGGER_MODE = ValueKey.of("slayer.blaze_dagger_mode", String.class);
    public static final ValueKey<String> ACTION = ValueKey.of("slayer.blaze_action", String.class);
    public static final ValueKey<String> ADVICE = ValueKey.of("slayer.blaze_advice", String.class);
    public static final ValueKey<Long> WRONG_HITS = ValueKey.of("slayer.blaze_wrong_hits", Long.class);

    private static final String MODE = "(?<attunement>ASHEN|AURIC|SPIRIT|CRYSTAL)";
    /**
     * Source: Skyblocker AttunementColors.java (word anywhere in the tag), SkyHanni DamageIndicatorManager.kt
     * checkBlazeSlayer (hits after " ♨"); OBSERVED. Spaces around ♨ are optional in case a colour reset moves them.
     */
    static final TextPattern SHIELD = TextPattern.of("mob.combat.hellion_shield",
            "\\b" + MODE + "\\b(?: *♨ *(?<hits>\\d+))?", "ASHEN ♨8", "SPIRIT ♨3", "CRYSTAL");
    /** Source: Skyblocker AttunementColors.java; OBSERVED */
    static final TextPattern IMMUNE = TextPattern.of("mob.combat.hellion_immune", "\\bIMMUNE\\b", "IMMUNE");
    /** Source: SkyHanni BlazeSlayerDaggerHelper.kt; OBSERVED */
    static final TextPattern STRIKE = TextPattern.anchored("chat.combat.hellion_strike_with", "Strike using",
            "Strike using the " + MODE + " attunement on your dagger!",
            "Strike using the ASHEN attunement on your dagger!", "Strike using the SPIRIT attunement on your dagger!");
    /** Source: SkyHanni BlazeSlayerDaggerHelper.kt; OBSERVED */
    static final TextPattern REDUCED = TextPattern.anchored("chat.combat.hellion_reduced", "Hellion Shield",
            "Your hit was reduced by Hellion Shield!", "Your hit was reduced by Hellion Shield!");


    private record Shield(Attunement need, Long hits) {
        String key() {
            return need == null ? "immune" : need.key();
        }
    }

    private WorldShapes.Handle boxes;
    private InstantSource clock;
    private InventoryQuery inventory;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<String> attunement, dagger, mode, action, advice;
    private ValuePublisher<Long> hits, wrongHits;
    private Values values;
    private Shield visible, fallback;
    private SpawnOwners owners;
    private List<Mob> demons = List.of();
    private Instant expires;
    private Instant heldAt;
    private Dagger held;
    private String previous;
    private long mistakes;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        new Vengeance(context);
        clock = context.service(InstantSource.class);
        inventory = context.service(InventoryQuery.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        attunement = context.own(values.publish(ATTUNEMENT));
        hits = context.own(values.publish(HITS_LEFT));
        dagger = context.own(values.publish(DAGGER));
        mode = context.own(values.publish(DAGGER_MODE));
        action = context.own(values.publish(ACTION));
        advice = context.own(values.publish(ADVICE));
        wrongHits = context.own(values.publish(WRONG_HITS));
        previous = "";
        mistakes = 0;
        visible = fallback = null;
        owners = new SpawnOwners(8);
        demons = List.of();
        heldAt = null;
        boxes = context.own(context.service(WorldShapes.class).add(List.of()));
        held = DaggerAdvice.held(values.get(SkyblockValues.HELD_ITEM).orElse(null));
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> {
            held = DaggerAdvice.held(item.orElse(null));
            update();
            draw();
        }));
        Mobs mobs = context.service(Mobs.class);
        context.own(mobs.need());
        context.on(MobsUpdated.class, event -> {
            lines.begin(IMMUNE.compiled(), SHIELD.compiled());
            demons = demons(event.mobs());
            visible = select(event.mobs(), demons);
            update();
            draw();
        });
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), STRIKE, match -> {
            fallback = new Shield(Attunement.valueOf(match.group("attunement")), null);
            expires = clock.instant().plusSeconds(3);
            update();
        }));
        // Chat can be the only signal. Expire it even without another mob snapshot.
        context.scheduler().every(2, () -> {
            if (fallback != null && !clock.instant().isBefore(expires)) {
                fallback = null;
                update();
            }
        });
        context.own(chat.on(context.featureId(), REDUCED, match -> {
            mistakes++;
            update();
            triggers.fire(Id.of("slayer.blaze_wrong_hit"), Map.of("attunement", previous,
                    "dagger", held == null ? "" : held.name()));
        }));
        context.own(context.service(ChatFilter.class).add(context.featureId(), ChatFilter.Filter.named(
                ChatFilter.Kind.of("Dagger messages", settings, HIDE_CHAT), line ->
                settings.get(HIDE_CHAT) && (STRIKE.compiled().matcher(line).matches()
                        || REDUCED.compiled().matcher(line).matches())
                        ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP)));
    }

    /** A helper who swaps to a wand and back keeps the card. */
    private static final Duration SWAP = Duration.ofSeconds(10);

    /** What one line of a tag says; no need means immune. */
    private final TextMemo<Shield> lines = new TextMemo<>(BlazeDaggers::line);

    /**
     * Your boss, else the nearest demon of yours. The fight of another player next to you counts only while you
     * help with it: without a boss of your own in sight and with a dagger in hand, or in hand a moment ago.
     */
    private Shield select(List<Mob> mobs, List<Mob> own) {
        for (Mob mob : mobs) {
            Shield shield = mob.boss() && mob.ownedByPlayer() ? read(mob.lines()) : null;
            if (shield != null) {
                return shield;
            }
        }
        if (!own.isEmpty()) {
            return read(own.getFirst().lines());
        }
        if (!helping() || mobs.stream().anyMatch(mob -> mob.boss() && mob.ownedByPlayer())) {
            return null;
        }
        for (Mob mob : mobs) {
            Shield shield = mob.spawnedBy().isEmpty() ? read(mob.lines()) : null;
            if (shield != null) {
                return shield;
            }
        }
        return null;
    }

    private boolean helping() {
        Instant now = clock.instant();
        if (held != null) {
            heldAt = now;
        }
        return heldAt != null && now.isBefore(heldAt.plus(SWAP));
    }

    private List<Mob> demons(List<Mob> mobs) {
        Instant now = clock.instant();
        owners.forget(now);
        for (Mob mob : mobs) {
            if (mob.boss() && SlayerLevels.fromBoss(mob.name()) == SlayerLevels.BLAZE) {
                owners.boss(mob, now);
            }
        }
        List<Mob> own = new ArrayList<>();
        for (Mob mob : mobs) {
            if (!mob.boss() && read(mob.lines()) != null && owners.own(mob, now)) {
                own.add(mob);
            }
        }
        return own;
    }

    /** Only demons you can hit now: an immune one has no box. Never through walls. */
    private void draw() {
        List<Shape> shapes = new ArrayList<>();
        if (settings.get(BOX)) {
            for (Mob demon : demons) {
                Shield shield = read(demon.lines());
                if (shield != null && shield.need() != null && demon.box().isPresent()) {
                    boolean ready = held != null && held.mode() == shield.need();
                    shapes.add(new Shape.Outline(demon.box().get().grow(0.1), shield.need().argb, ready, false));
                }
            }
        }
        boxes.set(shapes);
    }

    /** The attunement one mob's tag asks for; null when it shows none or is immune. */
    static Attunement need(List<String> tag) {
        Attunement need = null;
        for (String line : tag) {
            Shield shield = line(line);
            if (shield != null && shield.need() == null) {
                return null;
            }
            if (need == null && shield != null) {
                need = shield.need();
            }
        }
        return need;
    }

    private Shield read(List<String> tag) {
        Shield result = null;
        for (String line : tag) {
            Shield shield = lines.get(line);
            if (shield != null && shield.need() == null) {
                return shield;
            }
            if (result == null) {
                result = shield;
            }
        }
        return result;
    }

    private static Shield line(String line) {
        if (IMMUNE.compiled().matcher(line).find()) {
            return new Shield(null, null);
        }
        Matcher match = SHIELD.compiled().matcher(line);
        if (!match.find()) {
            return null;
        }
        String digits = match.group("hits");
        Long count = digits == null || digits.length() > 18 ? null : Long.valueOf(digits);
        return new Shield(Attunement.valueOf(match.group("attunement")), count);
    }

    /** Check modes only on the tier we will name. Prefer an already matching copy on ties. */
    static Dagger best(InventoryQuery inventory, Attunement need) {
        for (Tier tier : need.line.tiers.reversed()) {
            if (inventory.contains(item -> tier.id().equals(item.id()))) {
                if (inventory.contains(item -> tier.id().equals(item.id()) && DaggerAdvice.mode(item) == need)) {
                    return new Dagger(need.line, tier.name(), need);
                }
                boolean flip = inventory.contains(item -> tier.id().equals(item.id())
                        && DaggerAdvice.mode(item) == need.other());
                return new Dagger(need.line, tier.name(), flip ? need.other() : null);
            }
        }
        return null;
    }

    private void update() {
        Shield shield = visible;
        if (shield == null && fallback != null && clock.instant().isBefore(expires)) {
            shield = fallback;
        }
        if (shield == null) {
            if (!previous.isEmpty()) {
                previous = "";
                attunement.clear();
                hits.clear();
                dagger.clear();
                mode.clear();
                action.clear();
                advice.clear();
                wrongHits.clear();
            }
            return;
        }
        Attunement need = shield.need();
        Dagger other = need != null && (held == null || held.line() != need.line) ? best(inventory, need) : null;
        Advice result = DaggerAdvice.advise(need, shield.hits(), held, other);
        if (shield.hits() == null) {
            hits.clear();
        } else {
            hits.set(shield.hits());
        }
        if (held == null) {
            dagger.clear();
        } else {
            dagger.set(held.name());
        }
        if (held == null || held.mode() == null) {
            mode.clear();
        } else {
            mode.set(held.mode().key());
        }
        wrongHits.set(mistakes);
        action.set(result.action());
        advice.set(result.text());
        String current = shield.key();
        if (!current.equals(previous)) {
            String before = previous;
            previous = current;
            attunement.set(current);
            triggers.fire(Id.of("slayer.blaze_attunement"), Map.of("attunement", current,
                    "previous", before, "action", result.action()));
            if (!result.action().equals("hit")) {
                if (settings.get(SOUND)) {
                    alerts.sound(Alerts.Sound.PING);
                }
                if (settings.get(TITLE)) {
                    alerts.title(result.text(), 1.0);
                }
            }
        }
    }
}
