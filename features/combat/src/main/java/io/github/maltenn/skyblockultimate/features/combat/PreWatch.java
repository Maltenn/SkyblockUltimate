package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrateSpot.*;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.combat.CratePriority.Advice;
import java.util.*;

/** One activation or run. A new instance discards all evidence, including completed steps. */
final class PreWatch {
    static final long SPAWN_WINDOW_MS = 3000, TAKEN_MS = 2000;
    static final double SEEN_RANGE = 40, DROP_SLACK = 2.5;
    static final Set<String> BLOCKS = Set.of("minecraft:chest", "minecraft:player_head");

    private final TextMemo<Boolean> received = new TextMemo<>(
            text -> KuudraPatterns.DONE.compiled().matcher(text).matches());
    private final Set<CrateSpot> present = EnumSet.noneOf(CrateSpot.class);
    private final Set<CrateSpot> near = EnumSet.noneOf(CrateSpot.class);
    private final Set<CrateSpot> filled = EnumSet.noneOf(CrateSpot.class);
    private final Set<CrateSpot> visible = EnumSet.noneOf(CrateSpot.class);
    private final Map<CrateSpot, Long> absentSince = new EnumMap<>(CrateSpot.class);
    private final Map<CrateSpot, String> evidence = new LinkedHashMap<>();
    private final Map<CrateSpot, String> missing = new LinkedHashMap<>();
    private CrateSpot learned, manual;
    private boolean learning, late, advanced, ended, completed, settled;
    private boolean infer = true, calls = true;
    private long deadline = Long.MIN_VALUE;
    private Advice advice;
    private int step = 1;
    private long revision;
    private String done;

    CrateSpot pre() { return manual != null ? manual : learned; }
    boolean manual() { return manual != null; }
    boolean late() { return !manual() && late; }
    Map<CrateSpot, String> missing() { return Collections.unmodifiableMap(missing); }
    Advice advice() { return advice; }
    int step() { return step; }
    String done() { return done; }
    boolean ended() { return ended; }
    boolean fell() { return deadline != Long.MIN_VALUE; }
    long revision() { return revision; }

    void configure(CrateSpot preset, boolean advanced, boolean calls, boolean infer) {
        if (ended) return;
        manual = preset;
        this.advanced = advanced;
        this.calls = calls;
        this.infer = infer;
        recompute();
    }

    void platform(Vec3 player) {
        if (ended || fell() || learning || learned != null) return;
        learning = true;
        learn(player, false);
    }

    private void learn(Vec3 player, boolean delayed) {
        if (!learning || player == null) return;
        learned = nearest(player, true);
        if (learned != null) {
            late = delayed;
            learning = false;
            revision++;
        }
    }

    void fall(long now) {
        if (ended || fell()) return;
        learning = false;
        deadline = now + SPAWN_WINDOW_MS;
        recompute();
    }

    void call(CrateSpot spot) {
        if (ended || !calls || spot == null || present.contains(spot) || missing.containsKey(spot)) return;
        evidence.put(spot, "party");
        recompute();
    }

    void scan(long now, Vec3 player, List<BlockSeen> blocks, List<NameTag> tags) {
        if (ended || completed && settled) return;
        if (!fell()) {
            learn(player, true);
            return;
        }
        visible.clear();
        for (var block : blocks) {
            if (block.holder() != BlockSeen.Holder.CARRIED || !BLOCKS.contains(block.block())) continue;
            var spot = nearest(block.position(), false);
            if (spot != null) visible.add(spot);
        }
        received.begin(KuudraPatterns.DONE.compiled());
        for (var tag : tags) {
            if (!received.get(tag.text())) continue;
            for (var spot : values()) {
                if (spot.drop.isPresent() && distance(tag.position(), spot.drop.get()) <= DROP_SLACK) filled.add(spot);
            }
        }
        for (var spot : values()) {
            if (visible.contains(spot)) absentSince.put(spot, null);
            else if (absentSince.containsKey(spot)) absentSince.putIfAbsent(spot, now);
        }
        if (!settled && now <= deadline) {
            for (var spot : values()) {
                if (player != null && distance(player, spot.pickup) <= SEEN_RANGE) near.add(spot);
                if (visible.contains(spot) && present.add(spot) && evidence.remove(spot) != null) recompute();
            }
        }
        advance(now);
    }

    void advance(long now) {
        if (!fell() || ended) return;
        if (!settled && now >= deadline) {
            settled = true;
            boolean six = present.size() == values().length - 1;
            for (var spot : values()) {
                if (!present.contains(spot) && (six || near.contains(spot))) {
                    evidence.putIfAbsent(spot, six ? "inferred" : "seen");
                }
            }
            recompute();
        }
        if (advice != null) {
            Long since = absentSince.get(advice.pickup());
            if (filled.contains(advice.placeOn().orElse(advice.pickup()))) finish("filled");
            else if (since != null && now - since >= TAKEN_MS) finish("taken");
        }
    }

    private void recompute() {
        revision++;
        missing.clear();
        evidence.forEach((spot, source) -> {
            if (source.equals("party") ? calls : infer) missing.put(spot, source);
        });
        advice = null;
        if (!fell() || completed || pre() == null) return;
        for (var spot : missing.keySet()) {
            var candidate = CratePriority.advice(pre(), spot, advanced).orElseThrow();
            if (step == 2) {
                if (candidate.then().isEmpty()) continue;
                candidate = Advice.go(candidate.then().get());
            }
            if (candidate.available(missing.keySet())) {
                advice = candidate;
                break;
            }
        }
        if (advice != null && filled.contains(advice.placeOn().orElse(advice.pickup()))) finish("filled");
    }

    void delivered() {
        if (advice == null) return;
        if (advice.then().isEmpty()) finish("delivered");
        else {
            step = 2;
            recompute();
        }
    }

    private void finish(String how) {
        revision++;
        completed = true;
        done = how;
        advice = null;
    }

    void end() {
        if (advice != null) finish("ended");
        ended = true;
        manual = learned = null;
        missing.clear();
    }
}
