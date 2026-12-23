package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.InstantSource;
import java.util.Set;

/** One discovery note or opening chord per personal chest message. Fail open without evidence. */
final class ChestSounds {
    static final String FOUND = "minecraft:entity.player.levelup";
    static final String OPEN = "minecraft:block.chest.open";
    static final String ORB = "minecraft:entity.experience_orb.pickup";

    private final FeatureContext context;
    private final ChestBook book;
    private final InstantSource clock;
    private final Sounds sounds;
    private Subscription watch;
    private Subscription chat;
    private boolean discovery;
    private boolean opening;
    private long foundAt;
    private long openedAt;
    private boolean foundEarly;
    private boolean openedEarly;
    private boolean ding;
    private Vec3 chest;
    private int notes;

    ChestSounds(FeatureContext context, ChestBook book) {
        this.context = context;
        this.book = book;
        clock = context.service(InstantSource.class);
        sounds = context.service(Sounds.class);
        var settings = context.service(Settings.class);
        context.own(settings.onChange(TreasureChests.QUIET_DISCOVERY, ignored -> configure()));
        context.own(settings.onChange(TreasureChests.QUIET_OPENING, ignored -> configure()));
        context.own(context.service(Values.class).observe(SkyblockValues.ISLAND, ignored -> configure()));
        context.own(this::release);
        context.on(SoundHeard.class, this::heard);
        configure();
    }

    void clear() {
        ding = foundEarly = openedEarly = false;
        chest = null;
    }

    private void release() {
        if (watch != null) watch.close();
        if (chat != null) chat.close();
        watch = chat = null;
        clear();
    }

    private void configure() {
        release();
        var settings = context.service(Settings.class);
        boolean hollows = context.service(Values.class).get(SkyblockValues.ISLAND)
                .map(Islands::id).filter(MiningTab.CRYSTAL_HOLLOWS::equals).isPresent();
        discovery = hollows && settings.get(TreasureChests.QUIET_DISCOVERY);
        opening = hollows && settings.get(TreasureChests.QUIET_OPENING);
        if (!discovery && !opening) return;
        watch = sounds.watch(discovery && opening ? Set.of(FOUND, OPEN, ORB)
                : discovery ? Set.of(FOUND) : Set.of(OPEN, ORB));
        // Playback is synchronous, while the normal chat facts wait in the tick queue.
        chat = context.service(ChatFilter.class).add(context.featureId(), line -> {
            if (discovery && ChestPatterns.FOUND.compiled().matcher(line).matches()) {
                found(true);
            } else if (opening && ChestPatterns.OPENED.compiled().matcher(line).matches()) {
                opened(true);
            }
            return ChatFilter.Decision.KEEP;
        });
    }

    void found(boolean early) {
        if (!discovery) return;
        if (early || !foundEarly) {
            foundAt = clock.millis();
            ding = true;
        }
        foundEarly = early;
    }

    private Vec3 player() {
        return context.service(PlayerPosition.class).feet().orElseGet(() -> context.service(Mobs.class).player().orElse(null));
    }

    void opened(boolean early) {
        if (!opening) return;
        if (early || !openedEarly) {
            openedAt = clock.millis();
            notes = 0;
            Vec3 feet = player();
            chest = feet == null ? null : book.nearest(feet)
                    .filter(c -> c.state() == ChestBook.State.LOCKED && c.distance(feet) <= 6
                            && openedAt - c.foundAt() <= 60_000)
                    .flatMap(ChestBook.Chest::block).orElse(null);
        }
        openedEarly = early;
    }

    private void heard(SoundHeard sound) {
        if (sound.relative() || sound.volume() != 1f) return;
        long now = sound.atMillis();
        if (ding && FOUND.equals(sound.id()) && sound.pitch() == 1f && now >= foundAt && now - foundAt <= 300) {
            Vec3 feet = player();
            if (feet != null && sound.position().distanceTo(feet) <= 3) {
                ding = false;
                sounds.quietCurrent(sound);
            }
        } else if (chest != null && now >= openedAt && now - openedAt <= 750) {
            int bit = note(sound.id(), sound.pitch());
            if (bit == 0 || (notes & bit) != 0) return;
            Vec3 feet = player();
            if (feet == null || feet.distanceTo(chest) > 6) return;
            if (sound.position().distanceTo(chest) > 2 && sound.position().distanceTo(feet) > 2) return;
            notes |= bit;
            sounds.quietCurrent(sound);
        }
    }

    // SkyHanni PowderChestTimer.onPlaySound, raw pitches before vanilla samples the sound.
    private static int note(String id, float pitch) {
        if (OPEN.equals(id) && pitch == 1f) return 1;
        if (!ORB.equals(id)) return 0;
        if (pitch == 1.4920635f) return 2;
        if (pitch == 0f) return 4;
        if (pitch == 0.4920635f) return 8;
        if (pitch == 1f) return 16;
        return 0;
    }
}
