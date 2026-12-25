package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Finds the surfaced fish. SkyHanni GoldenFishTimer.kt proves that it is a stand wearing a player
 * head that appears within ten seconds of the spawn message. Its published skin is looked for first. Should the
 * game change it, the one new head near the player is taken, none when there are several, and its skin
 * is remembered once it twice left together with the fish.
 */
final class FishMark {
    /** "skin hash|times confirmed". */
    static final Setting<String> SKIN = Setting.text("fishing.golden_fish.skin", "");
    /** Source: SkyHanni-REPO constants/Skulls.json, GOLDEN_FISH (MIT); see data/fishing/fishing_places.LICENSE.txt. */
    static final String PUBLISHED = "120cf3c0a40fc67e0e5fe0c46b0ae409ac71030a7656da17b11ed001645888fe";
    private static final Duration PAIRING = Duration.ofSeconds(10);
    private static final Duration SETTLE = Duration.ofSeconds(1);
    private static final Duration LEAVES = Duration.ofSeconds(3);
    private static final double RANGE = 32;
    private static final int PROVEN = 2;

    private final Mobs mobs;
    private final WorldShapes.Handle shapes;
    private final Settings settings;
    private final Map<String, Instant> firstSeen = new HashMap<>();
    private Subscription need;
    private Instant spawned, ended;
    private Integer fish;
    private String skin = "";
    private Vec3 at;

    FishMark(Mobs mobs, WorldShapes.Handle shapes, Settings settings) {
        this.mobs = mobs;
        this.shapes = shapes;
        this.settings = settings;
    }

    /** Reads heads from the moment a fish can appear until it left. */
    void follow(boolean wanted) {
        if (wanted || ended != null) {
            if (need == null) need = mobs.need();
        } else {
            clear();
        }
    }

    void spawned(Instant now) {
        forget();
        spawned = now;
    }

    void ended(Instant now) {
        ended = fish == null ? null : now;
        spawned = null;
        at = null;
        shapes.set(List.of());
    }

    void read(Instant now) {
        var player = mobs.player();
        if (need == null || player.isEmpty()) return;
        for (var head : mobs.heads()) firstSeen.putIfAbsent(head.texture(), now);
        if (ended != null) {
            if (mobs.heads().stream().noneMatch(head -> head.id() == fish)) {
                confirm();
                forget();
            } else if (now.isAfter(ended.plus(LEAVES))) {
                forget();
            }
            return;
        }
        if (spawned == null) return;
        // A guess gives way as soon as the published skin shows up.
        if (fish == null || !skin.equals(PUBLISHED)) find(player.get(), now).ifPresent(head -> {
            if (fish != null && !head.texture().equals(PUBLISHED)) return;
            fish = head.id();
            skin = head.texture();
        });
        at = null;
        if (fish == null) return;
        for (var head : mobs.heads()) {
            if (head.id() == fish && head.position().distanceTo(player.get()) <= RANGE) at = head.position();
        }
    }

    private Optional<HeadStand> find(Vec3 player, Instant now) {
        String known = known();
        HeadStand young = null, only = null;
        boolean several = false;
        for (var head : mobs.heads()) {
            if (head.texture().isEmpty() || head.position().distanceTo(player) > RANGE) continue;
            boolean named = head.item().filter(item -> item.startsWith("GOLDEN_FISH_")).isPresent();
            if (named || head.texture().equals(known) || head.texture().equals(PUBLISHED)) {
                if (young == null || age(head) < age(young)) young = head;
            } else if (head.item().isEmpty() && fresh(head, now)) {
                several |= only != null;
                only = head;
            }
        }
        if (young != null) return Optional.of(young);
        boolean open = !now.isBefore(spawned.plus(SETTLE)) && !now.isAfter(spawned.plus(PAIRING));
        return open && known.isEmpty() && !several ? Optional.ofNullable(only) : Optional.empty();
    }

    /** Neither this stand nor its skin was here before the spawn message could belong to it. */
    private boolean fresh(HeadStand head, Instant now) {
        long since = Duration.between(spawned.minus(PAIRING), now).toSeconds();
        return age(head) <= since * 20 && !firstSeen.get(head.texture()).isBefore(spawned.minus(PAIRING));
    }

    private static long age(HeadStand head) {
        return head.ageTicks().orElse(Long.MAX_VALUE);
    }

    private String known() {
        String[] saved = settings.get(SKIN).split("\\|", 2);
        return saved.length == 2 && times(saved[1]) >= PROVEN ? saved[0] : "";
    }

    private static int times(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException damaged) {
            return 0;
        }
    }

    private void confirm() {
        String[] saved = settings.get(SKIN).split("\\|", 2);
        int before = saved.length == 2 && saved[0].equals(skin) ? times(saved[1]) : 0;
        if (before < PROVEN) settings.set(SKIN, skin + "|" + (before + 1));
    }

    void draw(String text, int color) {
        shapes.set(at == null ? List.of()
                : List.of(new Shape.Label(at.add(0, 2.5, 0), text, color, false, false)));
    }

    private void forget() {
        spawned = ended = null;
        fish = null;
        skin = "";
        at = null;
        shapes.set(List.of());
    }

    void clear() {
        forget();
        firstSeen.clear();
        if (need != null) need.close();
        need = null;
    }
}
