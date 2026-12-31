package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites;
import io.github.maltenn.skyblockultimate.api.world.DungeonMaps;
import io.github.maltenn.skyblockultimate.api.world.MapMarker;
import io.github.maltenn.skyblockultimate.api.world.MapPicture;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.studio.Examples;
import io.github.maltenn.skyblockultimate.core.text.Glossary;
import io.github.maltenn.skyblockultimate.core.text.TextRewriteStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What a player adds himself and what a held dungeon map drives: a speedrun role over a map that opens room by room,
 * widgets, rules and text replacements of his own, and a world full of marks. Each scene fails when what it
 * measures never changes.
 */
final class PlayScenes {
    /** The player's own content belongs to no feature, so the scene names it. */
    static final Id OWN = Id.of("core.custom"), REPLACE = Id.of("core.text_replace"), TRANSLATE = Id.of("core.game_language"),
            MARKS = Id.of("core.world_shapes");
    private static final int COPIES = 4, REPLACEMENTS = 100, GROUPS = 20, MARKS_EACH = 10;
    /** Colours of the dungeon map: the entrance, an opened room, a room nobody has been in, a Wither door, the check of a done room. */
    private static final int GREEN = 30, OPEN = 63, UNSEEN = 85, WITHER = 119, DONE = 34;
    private static final int ROOM = 16, ROOMS = 6, EDGE = 5;

    private final Scenes scenes;
    private final ReplayHarness game;
    private MapPicture picture;

    PlayScenes(Scenes scenes) {
        this.scenes = scenes;
        game = scenes.game;
        game.services().setDungeonMaps(new DungeonMaps() {
            @Override
            public boolean available() {
                return true;
            }

            @Override
            public Optional<MapPicture> latest() {
                return Optional.ofNullable(picture);
            }
        });
    }

    void play() {
        role();
        marks();
        own();
    }

    /** A new room opens every three seconds, the player walks along, and the map comes twice a second. */
    private void role() {
        scenes.join("m20A", "dungeon", "The Catacombs (F7)");
        scenes.accept("", new Facts.TabList(GameText.EMPTY, GameText.EMPTY, texts("         Party (3)",
                "[MVP+] Ash (Mage L)", "[VIP] Player (Archer XL)", "[VIP] Oak (Healer XL)")));
        scenes.accept("", board(0));
        scenes.say("", "Starting in 1 second.");
        scenes.say("", "[NPC] Mort: Here, I found this map when I first entered the dungeon.");
        Set<Object> steps = new HashSet<>();
        for (int step = 0; step < Scenes.SETTLE + 6 * 60; step++) {
            scenes.counted = step >= Scenes.SETTLE;
            int room = step / 60 % ROOMS;
            scenes.feet = new Vec3(-185 + room * 32 + step % 60 / 4., 70, -185);
            if (step % 10 == 0) {
                picture = map(step, room);
            }
            scenes.tick("role tick");
            if (step % 4 == 0) {
                scenes.accept("role mobs", new Facts.Entities("Player", scenes.feet.x(), 70, -185, List.of(new SeenEntity(
                        1, SeenEntity.MOB, "Zombie", scenes.feet.x() + 4, 70, -181, .6, 1.95))));
            }
            if (step % 20 == 0) {
                scenes.accept("role sidebar", board(step / 20));
            }
            scenes.frame("role frame");
            game.session().values().get(Id.of("dungeons.role_mark")).ifPresent(steps::add);
        }
        scenes.counted = false;
        picture = null;
        changed("The room a role leads to", steps);
    }

    private MapPicture map(int step, int room) {
        byte[] colors = new byte[128 * 128];
        for (int i = 0; i < Math.min(ROOMS, room + 3); i++) {
            int left = EDGE + i * (ROOM + 4);
            boolean open = i <= room + 1;
            fill(colors, left, EDGE, ROOM, ROOM, i == 0 ? GREEN : open ? OPEN : UNSEEN);
            if (i > 0) {
                fill(colors, left - 4, EDGE + 6, 4, 4, open ? OPEN : WITHER);
            }
            if (i > 0 && i < room) {
                fill(colors, left + ROOM / 2 - 2, EDGE + ROOM / 2 - 2, 5, 5, DONE);
            }
        }
        return new MapPicture(23, step + 1, colors, List.of(new MapMarker("frame",
                EDGE + room * (ROOM + 4) + step % 60 / 4., EDGE + 8, 0, Optional.empty())));
    }

    private static void fill(byte[] colors, int x, int y, int width, int height, int color) {
        for (int row = y; row < y + height; row++) {
            Arrays.fill(colors, row * 128 + x, row * 128 + x + width, (byte) color);
        }
    }

    private static Facts.Scoreboard board(int seconds) {
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), texts(" ⏣ The Catacombs (F7)", "Time Elapsed: " + seconds + "s",
                "Cleared: 10%", "[M] Ash 1,234❤", "[H] Oak 1,234❤"));
    }

    private static final List<String> TOOLTIP = List.of("Damage: +295", "Strength: +150 (+30)", "Crit Damage: +70%", "Health: +100",
            "Increases your damage by 5% for every", "nearby enemy.", "", "Ability: Instant Transmission RIGHT CLICK",
            "Teleport 8 blocks ahead of you.", "Mana Cost: 50", "Cooldown: 1s", "", "Buy price: 1,234.5 coins",
            "Sell price: 1,200.1 coins", "7d Avg. price: 1,210 coins", "Click to view details!", "Right-Click for stack!", "",
            "LEGENDARY DUNGEON SWORD");

    /** Every example the editor offers, four times over, and as many text replacements as fit. */
    private void own() {
        CustomContent custom = game.services().custom();
        for (int copy = 0; copy < COPIES; copy++) {
            for (var widget : Examples.WIDGETS) {
                custom.putWidget(new CustomContent.CustomWidget(widget.id() + copy, widget.lines(), widget.showIf(),
                        Optional.of(widget.title() + " " + copy)));
            }
            for (var example : Examples.RULES) {
                var rule = example.rule();
                custom.putRule(new CustomContent.Rule(rule.name() + " " + copy, rule.enabled(), rule.when(), rule.condition(),
                        rule.title(), rule.chat(), rule.sound(), rule.cooldownSeconds(), rule.hide(), rule.replace(),
                        rule.line(), rule.toast(), rule.soundChoice()));
            }
        }
        scenes.join("mini20B", "hub", "Village");
        TextRewriteStore replacements = game.services().textRewrites();
        replacements.save(IntStream.range(0, REPLACEMENTS).mapToObj(i -> new TextRewrites.Rule("word" + i,
                "&bother" + i, i % 2 == 0, i % 3 == 0, EnumSet.of(TextRewrites.Place.CHAT, TextRewrites.Place.TOOLTIP), true)).toList());
        var words = game.services().glossaries();
        words.language("de_de");
        var translating = words.activate();
        Set<Object> translated = new HashSet<>();
        Set<Object> lines = new HashSet<>();
        for (int step = 0; step < Scenes.STEPS; step++) {
            scenes.counted = step >= Scenes.SETTLE;
            scenes.tick("own tick");
            int now = step;
            if (step % 4 == 0) {
                named("own sidebar", OWN, () -> game.accept(Scenes.sidebar("⏣ Village", "Purse: "
                        + String.format(Locale.ROOT, "%,d", 1_234_567 + now * 10))));
            }
            if (step % 3 == 0) {
                named("own chat", OWN, () -> game.accept(new Facts.Chat(GameText.of(now % 2 == 0
                        ? "Party > Ash: word" + now % 100 + " is ready" : "Somebody said line " + now), false)));
            }
            named("replace line", REPLACE, () -> lines.add(replacements.edits(TextRewrites.Place.CHAT,
                    "Party > Ash: word" + now % 100 + " and WORD" + (now + 7) % 100 + " are on the way to line " + now)));
            // A tooltip under the mouse: twenty lines, one of them new.
            named("translate tooltip", TRANSLATE, () -> {
                for (String line : TOOLTIP) translated.add(words.line(Glossary.Place.LINES, line));
                translated.add(words.line(Glossary.Place.LINES, "Requires Copper Ingot Collection " + now + "!"));
            });
            scenes.frame("own frame");
        }
        translating.close();
        words.language("en_us");
        scenes.counted = false;
        changed("Lines in another language", translated);
        changed("Text with replacements", lines);
        replacements.save(List.of());
        custom.widgets().forEach(widget -> custom.removeWidget(widget.id()));
        custom.rules().forEach(rule -> custom.removeRule(rule.name()));
    }

    /** Twenty features with ten marks each that stand still, and one line that follows the player. */
    private void marks() {
        scenes.join("mini20C", "hub", "Village");
        var shapes = game.kernel().services().get(WorldShapes.class);
        List<WorldShapes.Handle> groups = new ArrayList<>();
        List<List<Shape>> still = new ArrayList<>();
        for (int g = 0; g < GROUPS; g++) {
            List<Shape> marks = new ArrayList<>();
            for (int i = 0; i < MARKS_EACH; i++) {
                marks.add(new Shape.Line(new Vec3(g * 5, 70, i * 5), new Vec3(g * 5, 72, i * 5), 0xFF7AA2F7, true));
            }
            still.add(marks);
            groups.add(shapes.add(marks));
        }
        Set<Object> seen = new HashSet<>();
        for (int step = 0; step < Scenes.STEPS; step++) {
            scenes.counted = step >= Scenes.SETTLE;
            // Many features hand over all of their marks again whether anything moved or not.
            var group = groups.get(step % (GROUPS - 1));
            var same = List.copyOf(still.get(step % (GROUPS - 1)));
            named("marks unchanged", MARKS, () -> {
                group.set(same);
                seen.add(System.identityHashCode(game.services().worldShapes().shapes()));
            });
            var moved = List.of(new Shape.Line(new Vec3(step, 70, 0), new Vec3(0, 70, 0), 0xFF010203, true));
            named("marks moved", MARKS, () -> {
                groups.getLast().set(moved);
                seen.add(System.identityHashCode(game.services().worldShapes().shapes()));
            });
        }
        scenes.counted = false;
        groups.forEach(WorldShapes.Handle::close);
        changed("What is drawn", seen);
    }

    private void named(String name, Id owner, Runnable work) {
        scenes.work(name, () -> {
            Id before = CostMeter.enter(owner);
            try {
                work.run();
            } finally {
                CostMeter.leave(before);
            }
        });
    }

    private static void changed(String what, Set<Object> seen) {
        if (Scenes.measures() && seen.size() < 2) {
            throw new IllegalStateException(what + " never changes, so the scene measures nothing: " + seen);
        }
    }

    private static List<GameText> texts(String... lines) {
        return Stream.of(lines).map(GameText::of).toList();
    }
}
