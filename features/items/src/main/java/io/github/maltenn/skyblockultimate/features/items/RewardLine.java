package io.github.maltenn.skyblockultimate.features.items;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

sealed interface RewardLine {
    record Xp(long amount, String source) implements RewardLine {}
    record Bottle(String id) implements RewardLine {}
    record Book(String enchant, int level, String name) implements RewardLine {}
    record Pet(String type) implements RewardLine {}
    record Clicks() implements RewardLine {}
    record Item(String name) implements RewardLine {}

    static RewardLine parse(String reward, Optional<String> source) {
        if (ExperimentPatterns.BONUS_CLICKS.compiled().matcher(reward).matches()) return new Clicks();
        var xp = ExperimentPatterns.ENCHANTING_XP.compiled().matcher(reward);
        if (xp.matches()) {
            int power = switch (xp.group("unit")) {
                case "k" -> 3;
                case "M" -> 6;
                case "B" -> 9;
                default -> 0;
            };
            return new Xp(new BigDecimal(xp.group("amount").replace(",", "")).movePointRight(power).longValue(),
                    source.orElse(""));
        }
        var bottle = ExperimentPatterns.BOTTLE.compiled().matcher(reward);
        if (bottle.matches()) {
            String size = bottle.group("size");
            return new Bottle((size == null ? "" : size.toUpperCase(Locale.ROOT).replace(' ', '_')) + "EXP_BOTTLE");
        }
        var pet = SuperpairsPatterns.PET.compiled().matcher(reward);
        if (pet.matches()) return new Pet(pet.group("pet"));
        if (reward.equals("Guardian")) return new Pet(reward);
        if (SuperpairsPatterns.BOOK.compiled().matcher(reward).matches()) {
            int split = reward.lastIndexOf(' ');
            int level = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
                    .indexOf(reward.substring(split + 1)) + 1;
            if (level > 0) return new Book(reward.substring(0, split), level, reward);
        }
        return new Item(reward);
    }
}
