package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;

record BeaconBoard(boolean upgrade, List<Beat> beats) {
    /** Source: SkyHanni ForagingBeaconSolver.kt; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.foraging.beacon_tune",
            "Tune Frequency|(?<upgrade>Upgrade Signal Strength)", "Tune Frequency", "Upgrade Signal Strength");
    /** Source: SkyHanni ForagingBeaconSolver.kt; OBSERVED */
    static final TextPattern COLOR = TextPattern.of("menu.foraging.beacon_color",
            "Current color: (?<color>[A-Za-z ]+)", "Current color: Light Blue", "Current color: Red");
    /** Source: SkyHanni ForagingBeaconSolver.kt; OBSERVED */
    static final TextPattern SPEED = TextPattern.of("menu.foraging.beacon_speed",
            "Current speed: (?<speed>[1-5])", "Current speed: 3");
    /** Source: SkyHanni ForagingBeaconSolver.kt; OBSERVED */
    static final TextPattern PITCH = TextPattern.of("menu.foraging.beacon_pitch",
            "Current pitch: (?<pitch>(?i:Low|Normal|High))", "Current pitch: Low", "Current pitch: Normal");
    /** Item SkyHanni ForagingBeaconSolver.kt (isPaused) reads at the pause slot while the beacon is paused. */
    static final String PAUSED_BLOCK = "minecraft:red_terracotta";
    /** Source: no reference (SkyHanni ForagingBeaconSolver.kt reads the item, not its name); UNVERIFIED */
    static final TextPattern PAUSE = TextPattern.of("menu.foraging.beacon_pause",
            "Pause|(?<paused>Paused|Resume)", "Pause", "Paused", "Resume");

    record Beat(boolean glint, String target, int targetSlot, int ownSlot, String color,
            boolean disagreement, Integer speed, String pitch, boolean paused,
            int colorSlot, int speedSlot, int pitchSlot, int pauseSlot) {}

    static Optional<BeaconBoard> read(Menu menu) {
        var title = TITLE.compiled().matcher(menu.title());
        if (!title.matches()) return Optional.empty();
        boolean upgrade = title.group("upgrade") != null;
        List<Beat> beats = new ArrayList<>();
        var plain = rows(menu, false);
        var shiny = upgrade ? rows(menu, true) : new TreeMap<Integer, MenuItem>();
        for (boolean glint : upgrade ? List.of(false, true) : List.of(false)) {
            var rows = glint ? shiny : plain;
            if (rows.size() < 2) continue;
            var target = rows.firstEntry().getValue();
            var own = rows.higherEntry(rows.firstKey()).getValue();
            var other = glint ? plain : shiny;
            int otherRow = other.size() < 2 ? -1 : other.higherKey(other.firstKey());
            int colorSlot = -1, speedSlot = -1, pitchSlot = -1, pauseSlot = -1;
            String color = null, pitch = null;
            Integer speed = null;
            boolean paused = false;
            for (var item : menu.items()) {
                int slot = item.slot();
                if (!valid(item, menu) || slot / 9 <= own.slot() / 9) continue;
                var pause = PAUSE.compiled().matcher(item.name());
                boolean named = pause.matches();
                // SkyHanni reads the pause control as a clay block: red terracotta while paused.
                boolean clay = item.itemId().endsWith("_terracotta");
                if ((named || clay) && (pauseSlot < 0 || item.glint() == glint)) {
                    pauseSlot = slot;
                    paused = (named && pause.group("paused") != null) || item.itemId().equals(PAUSED_BLOCK)
                            || item.lore().stream().anyMatch(line -> {
                                var state = PAUSE.compiled().matcher(line.trim());
                                return state.matches() && state.group("paused") != null;
                            });
                }
                // Stacked sets use the nearest pair above. Side by side, glint breaks the tie.
                if (otherRow >= 0 && otherRow < slot / 9 && otherRow > own.slot() / 9) continue;
                if ((!upgrade || otherRow == own.slot() / 9 || otherRow < 0) && item.glint() != glint) continue;
                for (String line : item.lore()) {
                    var c = COLOR.compiled().matcher(line.trim());
                    var s = SPEED.compiled().matcher(line.trim());
                    var p = PITCH.compiled().matcher(line.trim());
                    if (c.matches()) {
                        String found = canonical(BeaconCycle.COLORS, c.group("color"));
                        if (found == null) continue;
                        color = found;
                        colorSlot = slot;
                    } else if (s.matches()) {
                        speed = Integer.valueOf(s.group("speed"));
                        speedSlot = slot;
                    } else if (p.matches()) {
                        pitch = canonical(BeaconCycle.PITCHES, p.group("pitch"));
                        pitchSlot = slot;
                    }
                }
            }
            beats.add(new Beat(glint, pane(target), target.slot(), own.slot(),
                    color == null ? pane(own) : color, color != null && !color.equals(pane(own)),
                    speed, pitch, paused, colorSlot, speedSlot, pitchSlot, pauseSlot));
        }
        return Optional.of(new BeaconBoard(upgrade, List.copyOf(beats)));
    }

    private static TreeMap<Integer, MenuItem> rows(Menu menu, boolean glint) {
        var rows = new TreeMap<Integer, MenuItem>();
        for (var item : menu.items()) {
            if (valid(item, menu) && item.glint() == glint && pane(item) != null) {
                rows.put(item.slot() / 9, item);
            }
        }
        return rows;
    }

    private static String canonical(List<String> choices, String label) {
        for (String choice : choices) if (choice.equalsIgnoreCase(label)) return choice;
        return null;
    }

    private static boolean valid(MenuItem item, Menu menu) {
        return item.slot() >= 0 && item.slot() < menu.slots();
    }

    private static String pane(MenuItem item) {
        int i = BeaconCycle.PANES.indexOf(item.itemId());
        return i < 0 ? null : BeaconCycle.COLORS.get(i);
    }
}
