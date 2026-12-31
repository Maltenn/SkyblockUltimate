package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind;
import java.util.EnumMap;
import java.util.List;

final class KeyLedger {
    static final long DEDUPE_MILLIS = 1500; // Check paired pickup lines in a party recording.
    private final EnumMap<Kind, Long> picked = new EnumMap<>(Kind.class);
    private long wither;
    private boolean blood;
    private String picker = "";
    private Kind lastKind;
    /** The sidebar line last taken over. */
    private String shown = "";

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

    /**
     * What the sidebar shows is right, also after a rejoin or a pickup out of hearing, but it comes up to two seconds
     * after chat. So only a line that changed counts. True when it was taken over.
     */
    boolean sidebar(List<String> lines) {
        var line = DungeonText.find(lines, DoorPatterns.KEYS).orElse(null);
        if (line == null || line.group().equals(shown)) return false;
        shown = line.group();
        blood = line.group("blood").equals("✓");
        wither = Integer.parseInt(line.group("wither"));
        return true;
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
        shown = "";
    }
}
