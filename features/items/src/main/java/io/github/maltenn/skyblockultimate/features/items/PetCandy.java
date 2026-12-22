package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.List;
import java.util.Optional;

final class PetCandy {
    private PetCandy() {}

    static Optional<LoreEdit> edit(SkyblockItem item) {
        if (item.pet().isEmpty()) return Optional.empty();
        int count = item.pet().get().candyUsed();
        if (count <= 0 || count > 10) return Optional.empty();
        int max = -1;
        for (int i = 0; i < item.lore().size(); i++) {
            String text = item.lore().get(i).strip();
            if (ItemDetailPatterns.PET_CANDY.compiled().matcher(text).matches()) return Optional.empty();
            if (ItemDetailPatterns.PET_MAX.compiled().matcher(text).matches()) max = i;
        }
        if (max < 0) return Optional.empty();
        return Optional.of(new LoreEdit(max, max, List.of(
                LoreLine.of(new LoreSpan("(" + count + "/10) Pet Candy Used", TooltipLine.GREEN, false)),
                LoreLine.of(new LoreSpan("", TooltipLine.GRAY, false)))));
    }
}
