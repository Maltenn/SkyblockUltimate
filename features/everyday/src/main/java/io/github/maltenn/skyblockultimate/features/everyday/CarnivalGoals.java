package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

final class CarnivalGoals {
    enum Measure { GAMES, SCORE, APPLES, UNIQUE, DRAGON, FISH, YELLOW, STREAK, KILLS, DIAMOND, LAMPS }

    enum Goal {
        FRUIT_GAMES(CarnivalGame.FRUIT, Measure.GAMES, 3, "Play 3 games of Fruit Digging."),
        FRUIT_SCORE(CarnivalGame.FRUIT, Measure.SCORE, 3000, "Reach 3,000 score in a single game of Fruit Digging."),
        FRUIT_APPLES(CarnivalGame.FRUIT, Measure.APPLES, 3, "Dig up 3 Apples in a single game of Fruit Digging."),
        FRUIT_UNIQUE(CarnivalGame.FRUIT, Measure.UNIQUE, 5, "Dig up 5 unique Fruits in a single game of Fruit Digging."),
        FRUIT_DRAGON(CarnivalGame.FRUIT, Measure.DRAGON, 1, "Dig up a Dragonfruit."),
        FISH_GAMES(CarnivalGame.FISH, Measure.GAMES, 3, "Play 3 games of Catch a Fish."),
        FISH_SCORE(CarnivalGame.FISH, Measure.SCORE, 3000, "Reach 3,000 score in a single game of Catch a Fish."),
        FISH_FISH(CarnivalGame.FISH, Measure.FISH, 30, "Catch 30 Fish in a single game of Catch a Fish."),
        FISH_YELLOW(CarnivalGame.FISH, Measure.YELLOW, 5, "Catch 5 Yellow Fish in a single game of Catch a Fish."),
        FISH_STREAK(CarnivalGame.FISH, Measure.STREAK, 5, "Reach a 5 Catch Streak in a single game of Catch a Fish."),
        SHOOT_GAMES(CarnivalGame.SHOOT, Measure.GAMES, 3, "Play 3 games of Zombie Shootout."),
        SHOOT_SCORE(CarnivalGame.SHOOT, Measure.SCORE, 3000, "Reach 3,000 score in a single game of Zombie Shootout."),
        SHOOT_KILLS(CarnivalGame.SHOOT, Measure.KILLS, 60, "Shoot 60 Zombies in a single game of Zombie Shootout."),
        SHOOT_DIAMOND(CarnivalGame.SHOOT, Measure.DIAMOND, 5, "Shoot 5 Diamond Zombies in a single game of Zombie Shootout."),
        SHOOT_LAMPS(CarnivalGame.SHOOT, Measure.LAMPS, 5, "Shoot 5 Redstone Lamps in a single game of Zombie Shootout.");

        final CarnivalGame game;
        final Measure measure;
        final int target;
        final String sentence;

        Goal(CarnivalGame game, Measure measure, int target, String sentence) {
            this.game = game;
            this.measure = measure;
            this.target = target;
            this.sentence = sentence;
        }

        String label() {
            return sentence.replace(" of " + game.title, "").split(" in a single")[0].replace(".", "");
        }
    }

    final Set<Goal> done = EnumSet.noneOf(Goal.class);
    final Map<CarnivalGame, Integer> games = new EnumMap<>(CarnivalGame.class);
    int year;
    boolean read;

    void year(int current) {
        if (year == current) return;
        year = current;
        read = false;
        games.clear();
        done.clear();
    }

    Goal complete(String line) {
        for (var g : Goal.values()) {
            if (g.sentence.equals(normalize(line)) && done.add(g)) return g;
        }
        return null;
    }

    private static String normalize(String line) {
        return line.replace("3000 score", "3,000 score");
    }

    boolean menu(Menu menu) {
        if (!CarnivalPatterns.GOALS.compiled().matcher(menu.title()).matches()) return false;
        boolean found = false;
        for (var item : menu.items()) {
            if (item.lore().isEmpty()) continue;
            var m = CarnivalPatterns.GOAL_LORE.compiled().matcher(item.lore().getFirst());
            if (!m.matches()) continue;
            CarnivalGame type = null;
            for (var game : CarnivalGame.values()) if (game.item.equals(item.itemId())) type = game;
            if (type == null && item.lore().size() > 1) {
                for (var game : CarnivalGame.values()) if (item.lore().get(1).contains(game.title)) type = game;
            }
            for (var g : Goal.values()) {
                if (!g.sentence.startsWith(normalize(m.group("goal")))) continue;
                if (g.measure == Measure.SCORE && type != g.game) continue;
                found = true;
                // The menu is the truth: a new year's goals come back open.
                if (CarnivalPatterns.GOAL_DONE.compiled().matcher(item.lore().getLast()).matches()) done.add(g);
                else done.remove(g);
            }
        }
        read |= found;
        return found;
    }
}
