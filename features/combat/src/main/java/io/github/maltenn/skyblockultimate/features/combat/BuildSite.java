package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

final class BuildSite {
    private BuildSite() {}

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
        int total = -1;
        OptionalInt helpers = OptionalInt.empty();
        var piles = new ArrayList<Pile>();
        for (var tag : tags) {
            String text = tag.text();
            var overall = KuudraBuildPatterns.TOTAL.compiled().matcher(text);
            if (overall.matches()) {
                int value = Integer.parseInt(overall.group("percent"));
                String count = overall.group("helpers");
                if (value > total || (value == total && count != null)) {
                    total = value;
                    helpers = count == null ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(count));
                }
                continue;
            }
            var progress = KuudraBuildPatterns.PILE.compiled().matcher(text);
            boolean done = KuudraBuildPatterns.DONE.compiled().matcher(text).matches();
            int value = progress.matches() ? Integer.parseInt(progress.group("percent")) : -1;
            if (value < 0 && !done && !KuudraPatterns.BUILD.compiled().matcher(text).matches()) continue;
            merge(piles, tag.position(), value, done);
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
