package io.github.maltenn.skyblockultimate.features.garden;

import java.util.Locale;
import java.util.Optional;

final class CropBlocks {
    private CropBlocks() {}

    static Optional<String> crop(String blockId) {
        return Optional.ofNullable(switch (blockId) {
            case "minecraft:wheat" -> "Wheat";
            case "minecraft:carrots" -> "Carrot";
            case "minecraft:potatoes" -> "Potato";
            case "minecraft:sugar_cane" -> "Sugar Cane";
            case "minecraft:nether_wart" -> "Nether Wart";
            case "minecraft:melon" -> "Melon";
            case "minecraft:pumpkin", "minecraft:carved_pumpkin" -> "Pumpkin";
            case "minecraft:cactus" -> "Cactus";
            case "minecraft:cocoa" -> "Cocoa Beans";
            case "minecraft:red_mushroom", "minecraft:brown_mushroom" -> "Mushroom";
            case "minecraft:sunflower" -> "Sunflower";
            case "minecraft:rose_bush" -> "Wild Rose";
            default -> null;
        });
    }

    static String resolve(String crop, String reported) {
        return crop.equals("Sunflower") && reported.equals("Moonflower") ? reported : crop;
    }

    static String key(String crop) {
        return crop.toLowerCase(Locale.ROOT).replace(' ', '_');
    }
}
