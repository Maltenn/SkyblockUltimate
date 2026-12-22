package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clutter;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.EndScene;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Run-local state. Duplicate defeat lines must never restart the music mute. */
final class CleanEnd {
    // Exact 26.4 SoundEvents ids, including trumpet weathering and mob imitations.
    static final Map<String, Integer> MUSIC = Stream.of("basedrum", "bass", "bell", "chime", "flute",
            "guitar", "harp", "hat", "pling", "snare", "trumpet", "trumpet_exposed", "trumpet_oxidized",
            "trumpet_weathered", "xylophone", "iron_xylophone", "cow_bell", "didgeridoo", "bit", "banjo",
            "imitate.zombie", "imitate.skeleton", "imitate.creeper", "imitate.ender_dragon",
            "imitate.wither_skeleton", "imitate.piglin")
            .collect(Collectors.toUnmodifiableMap(id -> "minecraft:block.note_block." + id, id -> 0));

    static final Map<String, Integer> SOUNDS = Stream.of("generic.explode", "lightning_bolt.thunder",
            "lightning_bolt.impact", "wither.death", "wither.spawn", "ender_dragon.death",
            "firework_rocket.blast", "firework_rocket.large_blast", "firework_rocket.twinkle")
            .collect(Collectors.toUnmodifiableMap(id -> "minecraft:entity." + id, id -> 0));
    static final Map<String, Integer> ALL = Stream.concat(MUSIC.entrySet().stream(), SOUNDS.entrySet().stream())
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    private static final Clutter FLASHES = new Clutter(false, true, true, false);

    private boolean early;
    private boolean defeated;
    private boolean scored;
    private boolean third;

    void defeat(String floor) {
        if (defeated) return;
        defeated = true;
        third = floor.equals("F3") || floor.equals("M3");
    }

    void death(String floor) {
        if (!defeated) early = true;
        defeat(floor);
    }

    boolean early() {
        return early;
    }

    boolean defeated() {
        return defeated;
    }

    static Clutter clutter(EndScene scene) {
        return scene.hide() ? FLASHES : Clutter.NONE;
    }

    void score() {
        if (defeated) scored = true;
    }

    boolean mute() {
        return defeated && !scored;
    }

    EndScene scene(boolean enabled, boolean players, boolean guardians) {
        if (!enabled || !defeated) return EndScene.NONE;
        return new EndScene(true, players, Set.of(), third && guardians ? Set.of("minecraft:guardian") : Set.of());
    }

    void reset() {
        early = false;
        defeated = false;
        scored = false;
        third = false;
    }
}
