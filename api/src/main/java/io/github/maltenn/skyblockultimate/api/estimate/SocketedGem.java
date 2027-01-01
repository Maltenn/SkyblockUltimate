package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Typed slots name their gem directly. Universal slots store it separately in gem_types. */
@Experimental
public record SocketedGem(String quality, String type) {
    public static Map<SocketedGem, Integer> counts(SkyblockItem item) {
        Map<?, ?> types = item.attribute("gem_types").filter(Map.class::isInstance).map(Map.class::cast).orElse(Map.of());
        Map<SocketedGem, Integer> counted = new LinkedHashMap<>();
        item.gems().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(gem -> {
            String slot = gem.getKey();
            int cut = slot.lastIndexOf('_');
            String type = types.get(slot) instanceof String t ? t : cut > 0 ? slot.substring(0, cut) : slot;
            counted.merge(new SocketedGem(gem.getValue().toUpperCase(Locale.ROOT), type.toUpperCase(Locale.ROOT)),
                    1, Integer::sum);
        });
        return counted;
    }

    public String id() {
        return quality + "_" + type + "_GEM";
    }

    public String name() {
        return Part.name(quality + "_" + type);
    }
}
