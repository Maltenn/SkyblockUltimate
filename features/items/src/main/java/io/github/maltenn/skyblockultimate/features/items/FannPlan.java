package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.OptionalDouble;

record FannPlan(int before, int level, double useful, double wasted, double coinsPerXp, double xpPerBit,
                OptionalDouble net, boolean rough) {
    static FannPlan calculate(FannOffer offer, Prices prices, double claim) {
        int before = 0;
        int level = 0;
        double useful = offer.earned();
        var net = OptionalDouble.empty();
        boolean rough = false;
        if (offer.pet().isPresent()) {
            var pet = offer.pet().get().info();
            var curve = new PetLeveling(pet.type(), pet.tier());
            var start = curve.levelAt(pet.exp());
            before = start.level();
            useful = Math.min(useful, start.xpToMax());
            level = curve.levelAt(pet.exp() + useful).level();
            if (useful > 0 && offer.coins() > 0) {
                var quote = PetLevelQuote.step(pet.type(), pet.tier(), 1, curve.cap(), prices, claim);
                if (quote.coinsPerXp().isPresent()) {
                    net = OptionalDouble.of(useful * quote.coinsPerXp().getAsDouble() - offer.coins());
                    rough = quote.rough();
                }
            }
        }
        return new FannPlan(before, level, useful, offer.earned() - useful,
                useful > 0 ? offer.coins() / useful : 0, offer.bits() > 0 ? useful / offer.bits() : 0, net, rough);
    }
}
