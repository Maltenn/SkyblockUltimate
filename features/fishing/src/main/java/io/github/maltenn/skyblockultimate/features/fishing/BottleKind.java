package io.github.maltenn.skyblockultimate.features.fishing;

enum BottleKind {
    THUNDER("thunder", "Thunder Bottle", BottleCharge.THUNDER_EMPTY, BottleCharge.THUNDER),
    STORM("storm", "Storm Bottle", BottleCharge.STORM_EMPTY, BottleCharge.STORM),
    HURRICANE("hurricane", "Hurricane Bottle", BottleCharge.HURRICANE_EMPTY, BottleCharge.HURRICANE);

    private final String id;
    private final String label;
    private final String emptyId;
    private final String fullId;

    BottleKind(String id, String label, String emptyId, String fullId) {
        this.id = id;
        this.label = label;
        this.emptyId = emptyId;
        this.fullId = fullId;
    }

    String id() { return id; }
    String label() { return label; }
    String emptyId() { return emptyId; }
    String fullId() { return fullId; }
}
