package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class EggSacs {
    static final double PAIR = 2.0;
    static final double SAC_DROP = 1.4;

    record Sac(int id, Vec3 position, Vec3 timer, long seconds, boolean fresh) {}
    record Read(long time, List<Sac> sacs, long lowest, long added) {}
    private record Timer(Vec3 position, long seconds) {}

    private Set<Integer> previous;

    Read read(List<NameTag> tags, Vec3 boss, long range, long now) {
        var shoots = new ArrayList<NameTag>();
        var timers = new ArrayList<Timer>();
        var shoot = TarantulaPatterns.SHOOT.compiled().matcher("");
        var timer = TarantulaPatterns.TIMER.compiled().matcher("");
        for (var tag : tags) {
            String text = tag.text().strip();
            if (shoot.reset(text).matches()) {
                shoots.add(tag);
            } else if (timer.reset(text).matches()) {
                long seconds;
                try {
                    seconds = Long.parseLong(timer.group("seconds"));
                } catch (NumberFormatException ignored) {
                    seconds = -1;
                }
                timers.add(new Timer(tag.position(), seconds));
            }
        }

        var ids = new HashSet<Integer>();
        var sacs = new ArrayList<Sac>();
        long lowest = -1, added = 0;
        for (var tag : shoots) {
            Vec3 p = tag.position();
            Timer nearest = null;
            double best = PAIR;
            for (var candidate : timers) {
                Vec3 q = candidate.position();
                double distance = p.distanceTo(q);
                if (distance <= best && Math.hypot((p.x() + q.x()) / 2 - boss.x(),
                        (p.z() + q.z()) / 2 - boss.z()) <= range) {
                    best = distance;
                    nearest = candidate;
                }
            }
            if (nearest == null || !ids.add(tag.id())) continue;
            timers.remove(nearest);
            boolean fresh = previous != null && !previous.contains(tag.id());
            if (fresh) added++;
            long seconds = nearest.seconds();
            if (seconds >= 0 && (lowest < 0 || seconds < lowest)) lowest = seconds;
            sacs.add(new Sac(tag.id(), p, nearest.position(), seconds, fresh));
        }
        previous = ids;
        return new Read(now, sacs, lowest, added);
    }

    // Key by the actual marked stand so head parts can appear after the timer.
    static Map<Integer, Mark> marks(List<Sac> sacs, List<HeadStand> heads) {
        var marks = new HashMap<Integer, Mark>();
        for (var sac : sacs) {
            boolean found = false;
            for (var head : heads) {
                if (head.position().distanceTo(sac.timer()) <= 1.5) {
                    marks.put(head.id(), new Mark(head.position(), true));
                    found = true;
                }
            }
            if (!found) marks.put(sac.id(), new Mark(sac.position(), false));
        }
        return marks;
    }

    record Mark(Vec3 position, boolean head) {
        Box box() {
            return head ? Box.around(position.add(0, 1.4, 0), .7, .7)
                    : Box.around(position.add(0, -SAC_DROP, 0), 1, 1.2);
        }
    }
}
