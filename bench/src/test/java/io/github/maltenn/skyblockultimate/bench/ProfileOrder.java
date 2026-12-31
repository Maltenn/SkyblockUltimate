package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.InflaterInputStream;

/**
 * Plays the same first seconds after a warp twice through every feature: with the profile id at once, and with it as late
 * as the live server sends it. What features publish, show, say and save must be the same both times
 * (docs/audits/2026-12-31/before-the-profile.md).
 */
final class ProfileOrder {
    /** Ticks after the new connection, from the recordings of 2026-12-14 and 2026-12-29 (68, 68, 69 and 69 for the id). */
    static final int ITEMS = 3, SIDEBAR = 6, TAB = 14, FIRST_MENU = 31, ID = 69;
    private static final int SETTLED = 170;
    static final String FIRST = "00000000-0000-0000-0000-000000000001", SECOND = "00000000-0000-0000-0000-000000000002";
    private static final Pattern MOMENT = Pattern.compile("(?<!\\d)1[78]\\d{11}(?!\\d)|(?<!\\d)1[78]\\d{8}(?!\\d)");

    /** The bench makes up a lobby name when it reads a recording. */
    private static final Pattern LOBBY = Pattern.compile("\\bmini\\d+[A-Z]+\\b");
    /** Labels that are the entries of one list, whose order says nothing. */
    private static final Pattern NUMBERED = Pattern.compile("(.* items\\.supercraft_presets unlock\\.)\\d+");
    private static final Pattern PACKED = Pattern.compile("[A-Za-z0-9+/]+=*");
    /** Milliseconds of 2026 as eight bytes. */
    private static final Pattern PACKED_MOMENT = Pattern.compile("\\x00\\x00\\x01[\\x98-\\xa8].{4}", Pattern.DOTALL);

    /** What happens to the profile between the visit before and the one that is looked at. */
    enum Order {
        /** The same profile, on another island. */
        WARP(false, true),
        /** Another profile the player has played before. */
        SWITCH(true, true),
        /** The mod has never seen the id that belongs to the profile's name, and saw the same things on the visit before. */
        UNKNOWN_NAME(false, false),
        /** Another profile the mod has never seen. */
        NEW_PROFILE(true, false);

        private final boolean other;
        private final boolean known;

        Order(boolean other, boolean known) {
            this.other = other;
            this.known = known;
        }
    }

    /** What arrives at one tick. */
    record Step(int tick, Fact fact) {
    }

    /** @param kit which items the player holds, wears and carries, see {@link #kit} */
    record Scene(String name, String mode, int kit, Facts.Scoreboard sidebar, List<String> tab, List<Step> steps) {
    }

    /** One thing that is not the same: text, set of texts, or null for nothing. */
    record Difference(String key, Object early, Object late) {
        @Override
        public String toString() {
            String a = String.valueOf(early);
            String b = String.valueOf(late);
            int same = 0;
            while (same < Math.min(a.length(), b.length()) && a.charAt(same) == b.charAt(same)) same++;
            return key + "\n      with the id at once: " + part(a, same) + "\n      with the id late:    " + part(b, same);
        }

        /** The text from just before the first letter that is not the same. */
        private static String part(String text, int same) {
            int from = same < 100 ? 0 : same - 60;
            int to = Math.min(text.length(), same + 200);
            return (from > 0 ? "..." : "") + text.substring(from, to) + (to < text.length() ? "..." : "");
        }
    }

    static List<Difference> differences(Path folder, Scene scene, Order order) {
        Map<String, Object> early = play(folder.resolve("early"), scene, order, 0);
        Map<String, Object> late = play(folder.resolve("late"), scene, order, ID);
        List<Difference> out = new ArrayList<>();
        var keys = new TreeSet<>(early.keySet());
        keys.addAll(late.keySet());
        for (String key : keys) {
            if (early.get(key) instanceof TreeSet<?> before && late.get(key) instanceof TreeSet<?> after) {
                var gone = new TreeSet<>(before);
                gone.removeAll(after);
                var added = new TreeSet<>(after);
                added.removeAll(before);
                if (!gone.isEmpty() || !added.isEmpty()) {
                    out.add(new Difference(key, gone, added));
                }
            } else if (!Objects.equals(early.get(key), late.get(key))) {
                out.add(new Difference(key, early.get(key), late.get(key)));
            }
        }
        return out;
    }

    private static Map<String, Object> play(Path folder, Scene scene, Order order, int id) {
        boolean other = order.other;
        long[] millis = {Bench.START};
        ReplayHarness game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(millis[0]), ProfileOrder::plays,
                Bench.modules().toArray(ModuleDescriptor[]::new));
        game.showEveryCard();
        game.kernel().features().introduce();
        var run = new Run(game, millis);
        if (order == Order.SWITCH) {
            run.visit(scene, 0, "Banana", SECOND, scene.kit + 1, List.of());
        }
        // A visit before, so that something is saved and kept.
        run.visit(scene, 0, "Apple", FIRST, scene.kit + 1, order == Order.UNKNOWN_NAME ? scene.steps : List.of());
        run.said = game.said().size();
        game.forgetProfiles(!order.known);
        run.visit(scene, id, other ? "Banana" : "Apple", other ? SECOND : FIRST, scene.kit, scene.steps);
        Map<String, Object> out = new TreeMap<>();
        run.look("now ", out);
        out.put("said", game.said().subList(run.said, game.said().size()).stream().sorted().toList().toString());
        game.forgetProfiles(false);
        // What is kept in memory shows on the next island.
        run.visit(scene, 0, other ? "Banana" : "Apple", other ? SECOND : FIRST, scene.kit, List.of());
        run.look("next ", out);
        game.accept(new Facts.Connection(false));
        game.services().flush();
        files(folder, out);
        // What is kept for the next warp would hold on to a finished game, and there are hundreds.
        game.kernel().features().shutdown();
        AcrossWarps.accountChanged(game.session().values());
        out.put("errors", game.errors().toString());
        return out;
    }

    /** Every feature but the one that talks to Discord on a thread of its own, which would outlive each game. */
    private static boolean plays(FeatureDescriptor feature) {
        return !feature.id().value().equals("social.discord");
    }

    private static final class Run {
        private final ReplayHarness game;
        private final long[] millis;
        private final Map<ValueKey<SkyblockItem>, ValuePublisher<SkyblockItem>> body = new HashMap<>();
        private int said;
        private int visits;
        private boolean again;

        Run(ReplayHarness game, long[] millis) {
            this.game = game;
            this.millis = millis;
            var values = game.session().values();
            for (var key : List.of(SkyblockValues.HELD_ITEM, SkyblockValues.ARMOR_HELMET, SkyblockValues.ARMOR_CHESTPLATE,
                    SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS)) {
                body.put(key, values.publish(key));
            }
            // As SkyblockUltimateClient does: both send the items once more.
            values.observe(SkyblockValues.PROFILE, ignored -> again = true);
            values.observe(SkyblockValues.PROFILE_ID, ignored -> again = true);
        }

        private void visit(Scene scene, int id, String name, String profile, int kit, List<Step> steps) {
            body.values().forEach(ValuePublisher::clear);
            game.accept(new Facts.Connection(true));
            game.accept(new Facts.HypixelHello("PRODUCTION"));
            game.accept(new Facts.Location("mini" + ++visits + "A", "SKYBLOCK", null, scene.mode, null));
            again = false;
            int end = Math.max(SETTLED, steps.isEmpty() ? 0 : steps.getLast().tick + 100);
            Map<Integer, List<Step>> at = steps.stream().collect(Collectors.groupingBy(Step::tick));
            for (int tick = 0; tick <= end; tick++) {
                if (tick == id) {
                    game.accept(chat("You are playing on profile: " + name));
                    game.accept(chat("Profile ID: " + profile));
                }
                if (tick == ITEMS) {
                    body.get(SkyblockValues.HELD_ITEM).set(kit(kit, 0));
                    body.get(SkyblockValues.ARMOR_BOOTS).set(kit(kit, 1));
                    body.get(SkyblockValues.ARMOR_LEGGINGS).set(kit(kit, 2));
                    body.get(SkyblockValues.ARMOR_CHESTPLATE).set(kit(kit, 3));
                    body.get(SkyblockValues.ARMOR_HELMET).set(kit(kit, 4));
                }
                if (tick >= ITEMS && (again || tick == ITEMS)) {
                    again = false;
                    items(kit);
                }
                if (tick == SIDEBAR && scene.sidebar != null) {
                    game.accept(scene.sidebar);
                }
                if (tick == TAB && scene.tab != null) {
                    List<GameText> lines = new ArrayList<>(List.of(GameText.of("Info"), GameText.of("Profile: " + name)));
                    scene.tab.forEach(line -> lines.add(GameText.of(line)));
                    game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines));
                }
                for (Step step : at.getOrDefault(tick, List.of())) {
                    game.accept(step.fact);
                    // InventoryWatch stops for a menu and looks at the inventory again after it.
                    again |= step.fact instanceof Facts.MenuClosed;
                }
                millis[0] += 50;
                game.ticks(1);
            }
        }

        private void items(int kit) {
            Map<Integer, SkyblockItem> carried = new HashMap<>();
            for (int slot = 0; slot < 9; slot++) {
                carried.put(slot, slot == 0 ? kit(kit, 0) : Scenes.item(slot, 0));
            }
            Map<Integer, SkyblockItem> worn = new HashMap<>();
            for (int slot = 36; slot < 40; slot++) {
                worn.put(slot, kit(kit, slot - 35));
            }
            game.kernel().events().post(new InventorySnapshot(carried));
            game.kernel().events().post(new WornSnapshot(worn));
        }

        /** Every value, and every text on a card. */
        private void look(String when, Map<String, Object> out) {
            var values = game.session().values();
            for (var id : values.published()) {
                values.get(id).ifPresent(value -> out.put(when + "value " + id.value(),
                        moments(value.toString()).replaceAll("@[0-9a-f]{1,8}\\b", "")));
            }
            var texts = new TreeSet<String>();
            Painter painter = (Painter) Proxy.newProxyInstance(Painter.class.getClassLoader(), new Class<?>[] {Painter.class},
                    (proxy, method, args) -> {
                        if (args != null) {
                            for (Object arg : args) {
                                if (arg instanceof String text) texts.add(LOBBY.matcher(text).replaceAll("<lobby>"));
                            }
                        }
                        return method.getReturnType() == boolean.class ? Boolean.FALSE : null;
                    });
            game.hud().frame(painter, HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
            out.put(when + "cards", texts);
        }
    }

    static Fact chat(String text) {
        return new Facts.Chat(GameText.of(text), false);
    }

    private static final String[][] KITS = {
        {"HYPERION", "NECRON_BOOTS", "NECRON_LEGGINGS", "NECRON_CHESTPLATE", "NECRON_HELMET", "LEGENDARY DUNGEON SWORD"},
        {"THEORETICAL_HOE_WHEAT_3", "FERMENTO_BOOTS", "FERMENTO_LEGGINGS", "FERMENTO_CHESTPLATE", "FERMENTO_HELMET", "MYTHIC HOE"},
        {"DIVAN_DRILL", "DIVAN_BOOTS", "DIVAN_LEGGINGS", "DIVAN_CHESTPLATE", "DIVAN_HELMET", "MYTHIC DRILL"},
        {"ROD_OF_THE_SEA", "MAGMA_LORD_BOOTS", "MAGMA_LORD_LEGGINGS", "MAGMA_LORD_CHESTPLATE", "MAGMA_LORD_HELMET", "LEGENDARY FISHING ROD"},
        {"DAEDALUS_AXE", "CRIMSON_BOOTS", "CRIMSON_LEGGINGS", "CRIMSON_CHESTPLATE", "CRIMSON_HELMET", "MYTHIC SWORD"},
        {"FIGSTONE_AXE", "FIG_BOOTS", "FIG_LEGGINGS", "FIG_CHESTPLATE", "FIG_HELMET", "EPIC AXE"},
    };
    private static final int KIT_WORDS = 5;

    /** Piece 0 is held, 1 to 4 are boots to helmet. */
    private static SkyblockItem kit(int kit, int piece) {
        String[] row = KITS[Math.floorMod(kit, KITS.length)];
        String id = row[piece];
        List<String> lore = List.of("Gear Score: 700", "Health: +250", "Strength: +50", "Crit Damage: +30%", "Intelligence: +50",
                "Farming Fortune: +40", "Mining Speed: +300", "Magic Find: +2", "", "Growth V", "",
                piece == 0 ? row[KIT_WORDS] : "MYTHIC " + id.substring(id.lastIndexOf('_') + 1));
        return ItemReader.read(Map.of("id", id, "modifier", "ancient", "uuid", "0000-" + id, "enchantments",
                Map.of("growth", 5)), "Ancient " + id, lore, 1).orElseThrow();
    }

    private static String moments(String text) {
        return MOMENT.matcher(text).replaceAll("<moment>");
    }

    /** A label that is packed bytes, as text without the moments in it. */
    private static String unpacked(String label) {
        String packed = label.substring(label.indexOf('\n') + 1); // storage pages name their version first
        if (packed.length() < 40 || !PACKED.matcher(packed).matches()) return label;
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(packed);
            if (bytes[0] == 0x78) {
                try (var in = new InflaterInputStream(new ByteArrayInputStream(bytes))) {
                    bytes = in.readAllBytes();
                }
            }
        } catch (IllegalArgumentException | IOException other) {
            return label;
        }
        return moments(PACKED_MOMENT.matcher(new String(bytes, StandardCharsets.ISO_8859_1)).replaceAll("<moment>"));
    }

    private static void files(Path folder, Map<String, Object> out) {
        try (Stream<Path> all = Files.walk(folder)) {
            for (Path file : all.filter(Files::isRegularFile).filter(f -> !f.toString().endsWith(".bak")).toList()) {
                String name = folder.relativize(file).toString().replace('\\', '/');
                String text = Files.readString(file);
                try {
                    flat(name, JsonParser.parseString(text), out);
                } catch (JsonParseException none) {
                    out.put(name, moments(text));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void flat(String name, JsonElement json, Map<String, Object> out) {
        if (json.isJsonObject()) {
            json.getAsJsonObject().entrySet().forEach(e -> flat(name + " " + moments(e.getKey()), e.getValue(), out));
        } else {
            String text = moments(json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()
                    ? unpacked(json.getAsString()) : json.toString());
            var numbered = NUMBERED.matcher(name);
            if (numbered.matches()) {
                ((TreeSet<Object>) out.computeIfAbsent(numbered.group(1) + "*", ignored -> new TreeSet<>())).add(text);
            } else {
                out.put(name, text);
            }
        }
    }
}
