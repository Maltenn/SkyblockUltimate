package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

final class BuildSite {
    private record Line(boolean overall, int percent, String helpers, boolean done) {}
    private final TextMemo<Line> lines = new TextMemo<>(BuildSite::parse);

    private static Line parse(String text) {
        var overall = KuudraBuildPatterns.TOTAL.compiled().matcher(text);
        if (overall.matches()) {
            return new Line(true, Integer.parseInt(overall.group("percent")), overall.group("helpers"), false);
        }
        var progress = KuudraBuildPatterns.PILE.compiled().matcher(text);
        boolean done = KuudraBuildPatterns.DONE.compiled().matcher(text).matches();
        int value = progress.matches() ? Integer.parseInt(progress.group("percent")) : -1;
        if (value < 0 && !done && !KuudraPatterns.BUILD.compiled().matcher(text).matches()) return null;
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
            if (line == null) continue;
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
