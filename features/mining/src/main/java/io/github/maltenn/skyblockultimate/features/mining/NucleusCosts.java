package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.ArrayList;
import java.util.List;

final class NucleusCosts {
    static final List<String> PARTS = List.of("Control Switch", "Electron Transmitter", "FTX 3070",
            "Robotron Reflector", "Superlite Motor", "Synthetic Heart");
    record Config(boolean jungleKey, boolean goblinEgg, String sapphire, boolean buy) {}
    record Cost(String name, long count, long value, boolean priced) {
        String category() {
            return switch (name) {
                case "Jungle Key" -> "jungle_key";
                case "Goblin Egg" -> "goblin_egg";
                default -> "sapphire";
            };
        }
    }

    private boolean named;
    private boolean completed;

    void professor(TextMatch line) {
        named |= line.group("part") != null;
        completed |= line.group("all") != null || line.group("wait") != null;
    }

    void clear() {
        named = completed = false;
    }

    /** What the run used up, at market prices. Where only NPC prices count nobody bought it: no cost. */
    List<Cost> charge(Config config, Prices prices) {
        if (CorpseLedger.npcOnly(prices)) return List.of();
        var names = new ArrayList<String>();
        if (config.jungleKey()) names.add("Jungle Key");
        // A completion without any named parts suggests the apparatus. Confirm with a recording.
        String mode = config.sapphire().equals("auto") ? (completed && !named ? "apparatus" : "parts") : config.sapphire();
        if (mode.equals("parts")) names.addAll(PARTS);
        if (mode.equals("apparatus")) names.add("Precursor Apparatus");
        if (config.goblinEgg()) names.add("Goblin Egg");
        return names.stream().map(name -> {
            double price = prices.idForName(name).map(id -> CorpseLedger.keyPrice(prices, id, config.buy())).orElse(0.0);
            return new Cost(name, 1, price > 0 ? Math.round(price) : 0, price > 0);
        }).toList();
    }
}
