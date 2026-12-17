package io.github.maltenn.skyblockultimate.features.items;

final class SlotNames {
    private SlotNames() { }

    static String describe(int slot) {
        return slot < 9 ? "hotbar slot " + (slot + 1) : "inventory slot " + (slot - 8);
    }
}
