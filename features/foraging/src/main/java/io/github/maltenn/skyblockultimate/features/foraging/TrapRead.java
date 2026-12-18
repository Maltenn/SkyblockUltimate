package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.List;
import java.util.Optional;

final class TrapRead {
    private TrapRead() {}

    static boolean toolkit(String title) {
        return ForagingPatterns.TOOLKIT_TITLE.compiled().matcher(title).matches();
    }

    static boolean empty(List<String> lore) {
        return lore.stream().anyMatch(line -> ForagingPatterns.TRAP_EMPTY.compiled().matcher(line).matches());
    }

    // Hypixel item-list ids, not game text. Plain icons have no known tier.
    static Optional<String> tier(String id) {
        return switch (id) {
            case "RETIA_BASICA" -> Optional.of("small");
            case "RETIA_MELIORA" -> Optional.of("medium");
            case "RETIA_ROBUSTA" -> Optional.of("large");
            case "RETIA_FORTA" -> Optional.of("greater");
            case "RETIA_SUPREMA" -> Optional.of("astral");
            default -> Optional.empty();
        };
    }
}
