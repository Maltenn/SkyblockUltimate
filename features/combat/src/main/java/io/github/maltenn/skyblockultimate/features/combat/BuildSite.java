package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

final class BuildSite {
    private record Line(boolean overall, int percent, String helpers, boolean done) {
        static final Line NONE = new Line(false, -1, null, false);
    }
    private final TagMemo<Line> lines = new TagMemo<>(this::parse);
    private final LineMatcher totals = new LineMatcher(KuudraBuildPatterns.TOTAL);
    private final LineMatcher progresses = new LineMatcher(KuudraBuildPatterns.PILE);
    private final LineMatcher finished = new LineMatcher(KuudraBuildPatterns.DONE);
    private final LineMatcher prompts = new LineMatcher(KuudraPatterns.BUILD);

    private Line parse(String text) {
        var overall = totals.match(text);
        if (overall != null) {
            return new Line(true, Integer.parseInt(overall.group("percent")), overall.group("helpers"), false);
        }
        var progress = progresses.match(text);
        boolean done = finished.matches(text);
        int value = progress != null ? Integer.parseInt(progress.group("percent")) : -1;
        if (value < 0 && !done && !prompts.matches(text)) return Line.NONE;
        return new Line(false, value, null, done);
    }

    record Pile(Vec3 position, OptionalInt percent, boolean done) {}

    record Reading(OptionalInt total, OptionalInt helpers, List<Pile> piles) {
        OptionalInt percent() {
            if (total.isPresent()) return total;
            int sum = 0, count = 0;
            boolean numeric = false;
            for (Pile pile : piles) {
                numeric |= pile.percent.isPresent();
                if (pile.done || pile.percent.isPresent()) {
                    sum += pile.done ? 100 : pile.percent.getAsInt();
                    count++;
                }
            }
            return numeric ? OptionalInt.of(sum / count) : OptionalInt.empty();
        }
    }

    static Reading read(List<NameTag> tags) {
        return new BuildSite().scan(tags);
    }

    Reading scan(List<NameTag> tags) {
        lines.begin(KuudraBuildPatterns.TOTAL.compiled(), KuudraBuildPatterns.PILE.compiled(),
                KuudraBuildPatterns.DONE.compiled(), KuudraPatterns.BUILD.compiled());
        int total = -1;
        OptionalInt helpers = OptionalInt.empty();
        var piles = new ArrayList<Pile>();
        for (var tag : tags) {
            Line line = lines.get(tag.text());
            if (line == Line.NONE) continue;
            if (!line.overall) {
                merge(piles, tag.position(), line.percent, line.done);
            } else if (line.percent > total || (line.percent == total && line.helpers != null)) {
                total = line.percent;
                helpers = line.helpers == null ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(line.helpers));
            }
        }
        return new Reading(optional(total), helpers, List.copyOf(piles));
    }

    private static OptionalInt optional(int n) {
        return n < 0 ? OptionalInt.empty() : OptionalInt.of(n);
    }

    private static void merge(List<Pile> piles, Vec3 pos, int value, boolean done) {
        for (int i = 0; i < piles.size(); i++) {
            Pile pile = piles.get(i);
            Vec3 base = pile.position;
            if (Math.abs(pos.y() - base.y()) > 3 || Math.hypot(pos.x() - base.x(), pos.z() - base.z()) > 1.5) {
                continue;
            }
            value = Math.max(value, pile.percent.orElse(-1));
            piles.set(i, new Pile(pos.y() < base.y() ? pos : base, optional(value), done || pile.done || value == 100));
            return;
        }
        if (piles.size() < 16) piles.add(new Pile(pos, optional(value), done || value == 100));
    }
}
