package io.github.maltenn.skyblockultimate.platform;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Which sections of the full game test this game runs (docs/testing.md). Together the parts run every section once:
 * {@code -PsbuPart=2/4} is the second of four with about the same time each, {@code -PsbuOnly=chat,menus} the named
 * ones, and {@code -PsbuShuffle=<number>} puts them in another order, which shows a section that leans on an earlier one.
 */
final class GameTestParts {
    /**
     * @param name what {@code -PsbuOnly} and the report call it
     * @param seconds about how long it takes alone on four cores without a graphics card, to give each part as much; a
     *        new section starts with a guess, and the TIME lines of a run say what it really took
     */
    record Section(String name, int seconds, Runnable run) {
    }

    private GameTestParts() {
    }

    /** Whether the title screen is looked at before the world is made: in the first part, or as {@code title} by name. */
    static boolean title() {
        String only = System.getProperty("sbu.gametest.only");
        return only != null ? Arrays.asList(only.split(",")).contains("title")
                : System.getProperty("sbu.gametest.part", "1/").startsWith("1/");
    }

    /** The sections of {@code all} that this game runs, in the order to run them. */
    static List<Section> chosen(List<Section> all) {
        Set<String> names = new HashSet<>();
        for (Section section : all) {
            if (!names.add(section.name())) {
                throw new IllegalArgumentException("Two sections are called " + section.name());
            }
        }
        List<Section> chosen = all;
        String only = System.getProperty("sbu.gametest.only");
        String part = System.getProperty("sbu.gametest.part");
        if (only != null) {
            Set<String> wanted = new HashSet<>(Arrays.asList(only.split(",")));
            wanted.remove("title");
            if (!names.containsAll(wanted)) {
                wanted.removeAll(names);
                throw new IllegalArgumentException("No section " + wanted + ", there are " + new java.util.TreeSet<>(names));
            }
            chosen = all.stream().filter(section -> wanted.contains(section.name())).toList();
        } else if (part != null) {
            String[] of = part.split("/");
            chosen = split(all, Integer.parseInt(of[1])).get(Integer.parseInt(of[0]) - 1);
        }
        Long shuffle = Long.getLong("sbu.gametest.shuffle");
        if (shuffle != null) {
            chosen = new ArrayList<>(chosen);
            Collections.shuffle(chosen, new Random(shuffle));
        }
        return chosen;
    }

    /** The longest section first, each to the part with the least so far; inside a part the usual order. */
    static List<List<Section>> split(List<Section> all, int parts) {
        List<List<Section>> split = new ArrayList<>();
        for (int i = 0; i < parts; i++) {
            split.add(new ArrayList<>());
        }
        all.stream().sorted(Comparator.comparingInt(Section::seconds).reversed()).forEach(section ->
                split.stream().min(Comparator.comparingInt(part -> part.stream().mapToInt(Section::seconds).sum()))
                        .orElseThrow().add(section));
        split.forEach(part -> part.sort(Comparator.comparingInt(all::indexOf)));
        return split;
    }
}
