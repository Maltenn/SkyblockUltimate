package io.github.maltenn.skyblockultimate.features.garden;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Cumulative crop counts, with a zero baseline before the first milestone. */
final class MilestoneTable {
    static final int MAX = 46;
    static final Map<String, MilestoneTable> CROPS = load();
    private final long[] totals = new long[MAX + 1];

    private MilestoneTable(String[] row) {
        if (row.length != totals.length) {
            throw new IllegalArgumentException("Incomplete milestones for " + row[0]);
        }
        for (int i = 1; i <= MAX; i++) {
            totals[i] = Long.parseLong(row[i]);
            if (totals[i] <= totals[i - 1]) {
                throw new IllegalArgumentException("Invalid milestone " + i + " for " + row[0]);
            }
        }
    }

    private static Map<String, MilestoneTable> load() {
        Map<String, MilestoneTable> result = new TreeMap<>();
        var stream = MilestoneTable.class.getResourceAsStream("/data/garden/milestones.csv");
        try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] row = line.split(",");
                result.put(row[0], new MilestoneTable(row));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(result);
    }

    long total(int tier) {
        return totals[tier];
    }

    record Progress(int tier, double percent, long remaining) {
        long seconds(long perHour) {
            return perHour > 0 ? (long) Math.ceil(remaining * 3600.0 / perHour) : 0;
        }
    }

    Progress progress(long count) {
        int tier = 0;
        while (tier < MAX && totals[tier + 1] <= count) {
            tier++;
        }
        if (tier == MAX) {
            return new Progress(MAX, 100, 0);
        }
        long next = totals[tier + 1];
        return new Progress(tier, 100.0 * (count - totals[tier]) / (next - totals[tier]), next - count);
    }
}
