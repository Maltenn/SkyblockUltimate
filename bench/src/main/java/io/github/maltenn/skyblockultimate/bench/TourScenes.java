package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Every island once, and on it every chat line that a feature active there listens for. Nobody has to add a feature
 * here: a new one is measured from the moment it is registered, with the examples of its own patterns.
 *
 * <p>Each island and each line has a name of its own, so that what costs much in one place is not lost in an average.
 * A line comes twice and counts the second time: the first loads classes and learns what is learned once.
 */
final class TourScenes {
    static final List<String> ISLANDS = List.of("dynamic", "hub", "garden", "farming_1", "foraging_1", "foraging_2",
            "foraging_3", "mining_1", "mining_2", "mining_3", "crystal_hollows", "mineshaft", "combat_1", "combat_3",
            "crimson_isle", "kuudra", "dungeon_hub", "dungeon", "rift", "fishing_1", "winter", "safari", "lotus_atoll");
    static final List<String> PARTS = List.of("tick", "mobs", "frame", "inventory");
    /** Before an island in the name of its work. */
    static final String AT = "at ";
    /** Before a line of chat in the name of its work. */
    static final String LINE = "line ";
    private static final int TICKS = 40;

    private final Scenes scenes;
    private final Set<String> heard = new HashSet<>();

    TourScenes(Scenes scenes) {
        this.scenes = scenes;
    }

    void play() {
        int server = 0;
        for (String island : ISLANDS) {
            scenes.join("mini" + ++server + "Y", island, "Village");
            scenes.fill();
            scenes.hold("", Scenes.item(server, 0));
            for (int step = 0; step < Scenes.SETTLE + TICKS; step++) {
                scenes.counted = step >= Scenes.SETTLE;
                step(island, step);
            }
            scenes.counted = false;
            chat(server);
        }
    }

    private void step(String island, int step) {
        scenes.feet = scenes.feet.add(step % 40 < 20 ? .28 : -.28, 0, 0);
        scenes.tick(AT + island + " tick");
        if (step % 4 == 0) {
            scenes.accept(AT + island + " mobs", mobs(step));
        }
        if (step % 4 == 2) {
            scenes.changeOne(step, AT + island + " inventory");
        }
        scenes.frame(AT + island + " frame");
    }

    private Facts.Entities mobs(int step) {
        List<SeenEntity> seen = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            double x = i % 5 * 3 + Math.sin((step + i) / 5.0);
            double z = 8 + i / 5 * 3;
            seen.add(new SeenEntity(100 + i, SeenEntity.MOB, "Zombie", x, 70, z, .6, 1.95));
            seen.add(new SeenEntity(200 + i, SeenEntity.NAME_TAG,
                    "[Lv15] Zombie " + (100 + (step + i) % 100) + "/200❤", x, 72, z, 0, 0));
        }
        return new Facts.Entities("Player", scenes.feet.x(), scenes.feet.y(), scenes.feet.z(), seen);
    }

    private void chat(int server) {
        for (TextPattern pattern : List.copyOf(scenes.game.chat().listening())) {
            for (String line : pattern.examples()) {
                if (!heard.add(line)) {
                    continue;
                }
                for (int time = 0; time < 2; time++) {
                    scenes.counted = time == 1;
                    var fact = new Facts.Chat(GameText.of(line), false);
                    scenes.work(LINE + pattern.key() + ": " + line, () -> {
                        scenes.game.accept(fact);
                        scenes.game.services().chatFilter().decide(line);
                    });
                    scenes.counted = false;
                    scenes.tick("");
                }
            }
        }
    }
}
