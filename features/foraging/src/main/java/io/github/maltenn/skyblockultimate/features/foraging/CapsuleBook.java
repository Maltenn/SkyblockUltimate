package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

record CapsuleBook(Tracker tracker) {
    record Record(long thrown, long caught, long escaped, int samples, double meanMillis) {
        boolean sure() { return caught >= 5 && escaped == 0; }
    }

    static String slug(String name) {
        var key = new StringBuilder();
        for (char c : name.toLowerCase(Locale.ROOT).toCharArray()) {
            key.append(Character.isLetterOrDigit(c) ? c : '_');
        }
        return key.toString();
    }

    private void add(String counter, String name) {
        tracker.add(counter, 1);
        tracker.add(counter + "_" + slug(name), 1);
    }

    void thrown(String name) {
        add("thrown", name);
    }

    void record(CapsuleRun.Result result) {
        if (result.outcome() == CapsuleRun.Outcome.LOST) return;
        add(result.outcome() == CapsuleRun.Outcome.CAUGHT ? "caught" : "escaped", result.critter());
        String key = "times_" + slug(result.critter());
        var times = read(key);
        if (times.size() == 20) times.removeFirst();
        times.add(result.millis());
        var label = new StringJoiner(",");
        for (long time : times) label.add(Long.toString(time));
        tracker.setLabel(key, label.toString());
    }

    Record get(String name) {
        String suffix = "_" + slug(name);
        var times = read("times" + suffix);
        return new Record((long) tracker.total("thrown" + suffix), (long) tracker.total("caught" + suffix),
                (long) tracker.total("escaped" + suffix), times.size(),
                times.stream().mapToLong(Long::longValue).average().orElse(0));
    }

    // Retain the samples themselves so the oldest can be subtracted exactly after a restart.
    private List<Long> read(String key) {
        String label = tracker.label(key).orElse("");
        var times = new ArrayList<Long>();
        if (label.isEmpty() || label.length() > 120) return times;
        int start = 0;
        try {
            while (start <= label.length()) {
                int end = label.indexOf(',', start);
                if (end < 0) end = label.length();
                long millis = Long.parseLong(label, start, end, 10);
                if (times.size() == 20 || millis < 0 || millis > 60000) return new ArrayList<>();
                times.add(millis);
                start = end + 1;
            }
        } catch (NumberFormatException invalid) {
            times.clear();
        }
        return times;
    }
}
