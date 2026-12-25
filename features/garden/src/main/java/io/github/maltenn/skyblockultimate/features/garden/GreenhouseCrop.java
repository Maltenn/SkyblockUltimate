package io.github.maltenn.skyblockultimate.features.garden;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Something that can stand in a Greenhouse bed.
 *
 * @param number ours, in saved layouts
 * @param stand part of the name of the head its stand wears, letters only
 * @param size blocks along each side
 * @param shards its place in the list SkyShards numbers crops by, -1 for none
 * @param look a skin's hash, or the block
 */
record GreenhouseCrop(int number, String name, String item, String stand, int size, int shards, String look) {
    static final List<GreenhouseCrop> ALL = load();
    private static final Map<Integer, GreenhouseCrop> BY_NUMBER = by(GreenhouseCrop::number);
    private static final Map<Integer, GreenhouseCrop> BY_SHARDS = ALL.stream().filter(c -> c.shards >= 0)
            .collect(Collectors.toUnmodifiableMap(GreenhouseCrop::shards, Function.identity()));
    private static final Map<String, GreenhouseCrop> BY_NAME = by(c -> letters(c.name));
    private static final Map<String, GreenhouseCrop> BY_ITEM = by(GreenhouseCrop::item);
    private static final Map<String, GreenhouseCrop> BY_LOOK = by(c -> c.block() ? c.blockId() : c.look);
    /** The longest word that fits is the crop. */
    private static final List<GreenhouseCrop> BY_STAND = ALL.stream()
            .sorted(Comparator.comparingInt((GreenhouseCrop c) -> c.stand.length()).reversed()).toList();
    /** Parts of big crops with a head of their own. */
    private static final Set<String> PARTS = Set.of("plantboyroots", "godseedpillar");

    private static <K> Map<K, GreenhouseCrop> by(Function<GreenhouseCrop, K> key) {
        return ALL.stream().collect(Collectors.toUnmodifiableMap(key, Function.identity()));
    }

    private static List<GreenhouseCrop> load() {
        try (var in = GreenhouseCrop.class.getResourceAsStream("/data/garden/greenhouse_crops.csv")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(row -> !row.startsWith("#") && !row.startsWith("number,")).map(row -> {
                        String[] p = row.split(",", 7);
                        return new GreenhouseCrop(Integer.parseInt(p[0]), p[1], p[2], p[3], Integer.parseInt(p[4]),
                                Integer.parseInt(p[5]), p[6]);
                    }).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Optional<GreenhouseCrop> number(int number) {
        return Optional.ofNullable(BY_NUMBER.get(number));
    }

    static Optional<GreenhouseCrop> shards(int index) {
        return Optional.ofNullable(BY_SHARDS.get(index));
    }

    static Optional<GreenhouseCrop> name(String name) {
        return Optional.ofNullable(BY_NAME.get(letters(name)));
    }

    static Optional<GreenhouseCrop> item(String id) {
        return Optional.ofNullable(BY_ITEM.get(id));
    }

    static Optional<GreenhouseCrop> block(String id) {
        return id.startsWith("minecraft:") ? Optional.ofNullable(BY_LOOK.get(id)) : Optional.empty();
    }

    /** What a stand is, by the name of its head first: a growing crop may wear another skin. */
    static Optional<GreenhouseCrop> stand(Optional<String> headName, Optional<String> item, String skin) {
        if (headName.isPresent()) {
            String name = letters(headName.get());
            if (PARTS.contains(name)) return Optional.empty();
            for (var crop : BY_STAND) if (name.contains(crop.stand)) return Optional.of(crop);
        }
        var known = item.flatMap(GreenhouseCrop::item);
        return known.isPresent() ? known : Optional.ofNullable(BY_LOOK.get(skin));
    }

    private static String letters(String text) {
        var out = new StringBuilder();
        for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) if (c >= 'a' && c <= 'z') out.append(c);
        return out.toString();
    }

    boolean block() {
        return look.startsWith("minecraft:");
    }

    private String blockId() {
        int states = look.indexOf('[');
        return states < 0 ? look : look.substring(0, states);
    }

    private boolean mushroom() {
        return name.equals("Red Mushroom") || name.equals("Brown Mushroom");
    }

    /** Whether the other one does as well here. Either mushroom does. */
    boolean same(GreenhouseCrop other) {
        return equals(other) || mushroom() && other.mushroom();
    }
}
