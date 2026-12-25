package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What every kind of pet adds to the Pet Score: Common 1 up to Mythic 6 for the best copy, and one more at its top
 * level. That adds up to the score Hypixel shows in the recording of 2026-12-17.
 */
final class PetScore {
    static final String ICON = "Pet Score Rewards";

    /** @param after the lore line with the score */
    record Reward(int after, int score, int next, int find) {}

    private final Map<String, Map<String, Integer>> pages = new HashMap<>();
    private Map<String, Integer> best = Map.of();
    private String count = "";
    private int shown = -1;

    static int points(String type, Rarity tier, int level) {
        if (tier.compareTo(Rarity.MYTHIC) > 0) return 0;
        return tier.ordinal() + 1 + (level >= new PetLeveling(type, tier).cap() ? 1 : 0);
    }

    static int points(PetInfo pet) {
        double exp = Double.isFinite(pet.exp()) ? Math.max(0, pet.exp()) : 0;
        return points(pet.type(), pet.tier(), new PetLeveling(pet.type(), pet.tier()).levelAt(exp).level());
    }

    /** One page of the Pets menu, "(1/3) Pets". Not a search, which shows any pets. */
    void read(Menu menu, List<SkyblockItem> items) {
        int end = menu.title().indexOf(')');
        String now = end > 0 ? menu.title().substring(menu.title().indexOf('/') + 1, end) : "1";
        if (!now.equals(count)) pages.clear();
        count = now;
        var page = new HashMap<String, Integer>();
        for (var item : items) item.pet().ifPresent(pet -> page.merge(pet.type(), points(pet), Math::max));
        pages.put(menu.title(), page);
        best = new HashMap<>();
        for (var each : pages.values()) each.forEach((type, points) -> best.merge(type, points, Math::max));
        for (var item : menu.items()) {
            if (!item.name().equals(ICON)) continue;
            var reward = reward(item);
            shown = reward == null ? -1 : reward.score();
        }
    }

    /** Only true while the pets seen add up to Hypixel's own number: then no page is missing or out of date. */
    boolean known() {
        return shown >= 0 && best.values().stream().mapToInt(Integer::intValue).sum() == shown;
    }

    boolean pagesLeft() {
        return !count.equals(Integer.toString(pages.size()));
    }

    int best(String type) {
        return best.getOrDefault(type, 0);
    }

    /** The score and the first reward above it, or null. {@code next} is 0 once every reward is there. */
    static Reward reward(MenuItem icon) {
        int next = 0;
        int find = 0;
        int line = -1;
        int score = 0;
        var steps = new HashMap<Integer, Integer>();
        for (int i = 0; i < icon.lore().size(); i++) {
            String text = icon.lore().get(i).strip();
            if (!text.contains("Score: ")) continue;
            var step = PetItemPatterns.SCORE_STEP.compiled().matcher(text);
            if (step.matches()) {
                steps.put(number(step.group("score")), number(step.group("find")));
                continue;
            }
            var own = PetItemPatterns.SCORE.compiled().matcher(text);
            if (!own.matches()) continue;
            line = i;
            score = number(own.group("score"));
        }
        if (line < 0) return null;
        for (var step : steps.entrySet()) {
            if (step.getKey() <= score || next > 0 && step.getKey() >= next) continue;
            next = step.getKey();
            find = step.getValue();
        }
        return new Reward(line, score, next, find);
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text.replace(",", ""));
        } catch (NumberFormatException tooLong) {
            return 0;
        }
    }
}
