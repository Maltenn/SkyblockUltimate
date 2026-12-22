package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

record EggWalk(long blocks, long remaining, Optional<LoreEdit> edit, List<TooltipLine> footer) {
    static final EggWalk EMPTY = new EggWalk(-1, -1, Optional.empty(), List.of());

    static EggWalk read(SkyblockItem item) {
        if (!item.id().equals("PREHISTORIC_EGG")) return EMPTY;
        long blocks = ItemDetails.whole(item, "blocks_walked");
        if (blocks < 0) return EMPTY;

        var format = NumberFormat.getIntegerInstance(Locale.US);
        String count = format.format(blocks) + " walked";
        var step = ItemDetailPatterns.EGG_STEP.compiled().matcher("");
        long previous = 0;
        long remaining = -1;
        int after = -1;
        String goal = "last step reached";
        for (int i = 0; i < item.lore().size(); i++) {
            if (!step.reset(item.lore().get(i).strip()).matches()) continue;
            long threshold = ItemDetailPatterns.count(step.group("blocks"));
            if (threshold <= previous) return EMPTY;
            previous = threshold;
            after = i + 1;
            if (remaining < 0 && threshold > blocks) {
                remaining = threshold - blocks;
                goal = format.format(remaining) + " to " + step.group("tier") + " (" + step.group("chance") + "%)";
            }
        }
        if (after < 0) return new EggWalk(blocks, -1, Optional.empty(), List.of(new TooltipLine(count, TooltipLine.GRAY)));
        var line = LoreLine.of(new LoreSpan(count + " · " + goal, TooltipLine.GRAY, false));
        return new EggWalk(blocks, remaining, Optional.of(new LoreEdit(after, after, List.of(line))), List.of());
    }
}
