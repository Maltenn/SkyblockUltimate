package io.github.maltenn.skyblockultimate.features.everyday;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The islands and warps of {@code /sbu warps}, from {@code data/everyday/warp_screen.csv}. */
final class WarpBook {
    record Island(int row, String id, String name, String brief, List<Warp> warps) {}

    /** @param bingo a warp that only Bingo profiles have */
    record Warp(List<String> words, String label, String name, String icon, String note, boolean bingo) {}

    private static final List<Island> ISLANDS = load();

    private WarpBook() {}

    static List<Island> islands() {
        return ISLANDS;
    }

    /** Every name of the place this word leads to. */
    static List<String> words(String word) {
        for (Island island : ISLANDS) {
            for (Warp warp : island.warps()) if (warp.words().contains(word)) return warp.words();
        }
        return List.of(word);
    }

    private static List<Island> load() {
        var islands = new ArrayList<Island>();
        try (var in = WarpBook.class.getResourceAsStream("/data/everyday/warp_screen.csv")) {
            if (in == null) return List.of();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                String[] f = line.split("[|]", -1);
                if (f[0].equals("island") && f.length == 5) {
                    islands.add(new Island(Integer.parseInt(f[1]), f[2], f[3], f[4], new ArrayList<>()));
                } else if (f[0].equals("warp") && f.length == 6 && !islands.isEmpty()) {
                    boolean bingo = f[5].equals("bingo");
                    islands.getLast().warps().add(new Warp(List.of(f[1].split(" ")), f[2], f[3], f[4].replace(';', '|'), bingo ? "" : f[5], bingo));
                }
            }
        } catch (IOException e) {
            return List.of();
        }
        return List.copyOf(islands);
    }
}
