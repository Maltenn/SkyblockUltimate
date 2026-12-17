package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.Optional;
import java.util.OptionalDouble;

record SprayAdvice(String goal, String pest, String material, String pests, OptionalDouble price) {
    static Optional<SprayAdvice> advise(String aim, String farmedCrop, String contestCrops, Prices prices) {
        boolean farming = aim.strip().equalsIgnoreCase("farming");
        boolean crop = farming || aim.strip().equalsIgnoreCase("contest");
        String name = farming && !farmedCrop.isBlank() ? farmedCrop : contestCrops.split(",", 2)[0];
        return SprayTable.target(crop ? name : aim, crop).map(t -> new SprayAdvice(
                crop ? t.crop() : t.pest(), t.pest(), t.material(),
                String.join(", ", SprayTable.pestsFor(t.material())),
                prices.bazaarBuy(prices.idForName(t.material()).orElse(t.id()))));
    }

    String state(String current) {
        return current.isEmpty() ? "none" : material.equalsIgnoreCase(current) ? "ok" : "wrong";
    }
}
