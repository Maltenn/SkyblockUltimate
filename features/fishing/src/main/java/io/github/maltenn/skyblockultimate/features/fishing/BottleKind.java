package io.github.maltenn.skyblockultimate.features.fishing;

enum BottleKind {
    // Full charge per bottle from Feesh ThunderBottleProgress.kt (OBSERVED).
    THUNDER("thunder", "Thunder Bottle", BottleCharge.THUNDER_EMPTY, BottleCharge.THUNDER, 50_000),
    STORM("storm", "Storm Bottle", BottleCharge.STORM_EMPTY, BottleCharge.STORM, 500_000),
    HURRICANE("hurricane", "Hurricane Bottle", BottleCharge.HURRICANE_EMPTY, BottleCharge.HURRICANE, 5_000_000);

    private final String id;
    private final String label;
    private final String emptyId;
    private final String fullId;
    private final long maxCharge;

    BottleKind(String id, String label, String emptyId, String fullId, long maxCharge) {
        this.id = id;
        this.label = label;
        this.emptyId = emptyId;
        this.fullId = fullId;
        this.maxCharge = maxCharge;
    }

    String id() { return id; }
    String label() { return label; }
    String emptyId() { return emptyId; }
    String fullId() { return fullId; }
    long maxCharge() { return maxCharge; }
}
