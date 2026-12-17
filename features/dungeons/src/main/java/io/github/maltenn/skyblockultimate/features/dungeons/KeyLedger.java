package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind;
import java.util.EnumMap;

final class KeyLedger {
    static final long DEDUPE_MILLIS = 1500; // Check paired pickup lines in a party recording.
    private final EnumMap<Kind, Long> picked = new EnumMap<>(Kind.class);
    private long wither;
    private boolean blood;
    private String picker = "";
    private Kind lastKind;

    void obtained(Kind kind, String player, long now) {
        Long previous = picked.get(kind);
        if (previous != null && now >= previous && now - previous <= DEDUPE_MILLIS) {
            if (lastKind == kind && picker.isEmpty()) picker = player;
            return;
        }
        picked.put(kind, now);
        lastKind = kind;
        picker = player;
        if (kind == Kind.WITHER) wither++;
        else blood = true;
    }

    void doorOpened(Kind kind) {
        if (kind == Kind.WITHER) wither = Math.max(0, wither - 1);
        else blood = false;
    }

    long witherKeys() { return wither; }
    boolean bloodKey() { return blood; }
    String lastPicker() { return picker; }

    void reset() {
        picked.clear();
        wither = 0;
        blood = false;
        picker = "";
        lastKind = null;
    }
}
