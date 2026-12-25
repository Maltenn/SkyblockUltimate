package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.List;
import java.util.Optional;

final class RoomCore {
    /** The only room whose roof lies above the column is Supertall. */
    private static final int TALL = 159;

    /** @param top the height of the roof, where the blue clay is */
    record Core(int hash, int top) {}

    /** Column in descending order. The strings are part of the room data format. */
    static Optional<Core> read(List<String> ids) {
        if (ids.size() != 129) throw new IllegalArgumentException("Expected y 140 through 12");
        int start = 0;
        while (start < ids.size() && (ids.get(start).equals("minecraft:air")
                || ids.get(start).equals("minecraft:gold_block"))) start++;
        if (start == ids.size()) return Optional.empty();
        var text = new StringBuilder(3400).repeat('0', start);
        int base = 0;
        for (int i = start; i < ids.size(); i++) {
            String id = ids.get(i);
            if (i > 71 && base >= 2 && id.equals("minecraft:air")) {
                text.repeat('0', ids.size() - i);
                break;
            }
            base = id.equals("minecraft:bedrock") ? base + 1 : 0;
            switch (id) {
                case "minecraft:oak_planks", "minecraft:chest", "minecraft:trapped_chest" -> { }
                default -> text.append("Block{").append(id).append('}');
            }
        }
        int hash = text.toString().hashCode();
        return hash == -318865360 ? Optional.empty() : Optional.of(new Core(hash, start == 0 ? TALL : 140 - start));
    }
}
