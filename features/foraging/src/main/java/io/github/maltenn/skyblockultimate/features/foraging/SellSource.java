package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.OptionalDouble;

/** Where wood and shards are sold: what the player picked, else what the profile allows. */
final class SellSource {
    static final String AUTO = "auto";

    private SellSource() {}

    /** The source that counts now, never {@link #AUTO}: NPC where only that counts, else instant sell. */
    static String of(Settings settings, Setting<String> setting, Prices prices) {
        String chosen = settings.get(setting);
        if (!chosen.equals(AUTO)) return chosen;
        return prices.valuation() == Valuation.NPC ? "npc" : "insta_sell";
    }

    /** What an NPC pays. Nothing, or 0, means unknown. */
    static OptionalDouble npc(Prices prices, String id) {
        var price = prices.npcSell(id);
        return price.orElse(0) > 0 ? price : OptionalDouble.empty();
    }

    /** One shard at a source from {@link #of}. A missing quote stays missing. */
    static OptionalDouble shard(Prices prices, String id, String source) {
        return switch (source) {
            case "none" -> OptionalDouble.empty();
            case "npc" -> npc(prices, id);
            case "sell_order" -> prices.bazaarBuy(id);
            default -> prices.bazaarSell(id);
        };
    }
}
