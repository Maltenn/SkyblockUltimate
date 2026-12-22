package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * How far each worn piece has turned into Living Metal. The item field {@code lm_evo} counts to 100
 * (SkyHanni SkyBlockItemModifierUtils.kt and LivingMetalSuitProgress.kt).
 */
record SuitProgress(List<Piece> pieces) {
    static final String FIELD = "lm_evo";
    static final int FULL = 100;

    /** Empty percent: a worn piece that has not started. */
    record Piece(String slot, Optional<Integer> percent) {
        boolean full() { return percent.orElse(0) >= FULL; }
    }

    SuitProgress {
        pieces = List.copyOf(pieces);
    }

    /** Reads helmet to boots; empty slots are left out. */
    static SuitProgress of(List<Optional<SkyblockItem>> worn) {
        String[] slots = {"Helmet", "Chestplate", "Leggings", "Boots"};
        var pieces = new ArrayList<Piece>();
        for (int i = 0; i < slots.length; i++) {
            if (worn.get(i).isEmpty()) continue;
            pieces.add(new Piece(slots[i], worn.get(i).get().number(FIELD)
                    .map(n -> Math.clamp(n.longValue(), 0, FULL))));
        }
        return new SuitProgress(pieces);
    }

    boolean started() { return pieces.stream().anyMatch(p -> p.percent().isPresent()); }

    /** Pieces at full, out of the four slots. */
    int full() { return (int) pieces.stream().filter(Piece::full).count(); }

    boolean done() { return full() == 4; }

    /** Of the whole suit: an empty slot or an unstarted piece counts as nothing. */
    int percent() { return pieces.stream().mapToInt(p -> p.percent().orElse(0)).sum() / 4; }
}
