package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CompactorReading.*;

import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import java.util.*;
import java.util.function.Function;

final class CompactorLines {
    private CompactorLines() {}

    static List<TooltipLine> lines(Device device, Function<String, String> names, boolean shift) {
        int size = device.entries().size();
        String count = size == 0 ? "no items set" : size + (size == 1 ? " item" : " items");
        int color = switch (device.status()) {
            case ON -> TooltipLine.GREEN;
            case OFF -> TooltipLine.RED;
            case UNKNOWN -> TooltipLine.GRAY;
        };
        var result = new ArrayList<TooltipLine>();
        result.add(new TooltipLine(!device.ofSkill()
                ? device.title() + " · " + count + " · " + words(device.status().name())
                : size == 0 ? device.title() : device.title() + " · " + count, color));
        int limit = shift ? size : Math.min(size, 6);
        for (var entry : device.entries().subList(0, limit)) {
            result.add(new TooltipLine(names.apply(entry.skyblockId()), TooltipLine.GRAY));
        }
        if (size > limit) result.add(new TooltipLine("+" + (size - limit) + " more", TooltipLine.GRAY));
        if (!device.hint().isEmpty()) result.add(new TooltipLine(device.hint(), TooltipLine.GRAY));
        return List.copyOf(result);
    }
}
