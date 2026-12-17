package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

final class SplashStack {
    private static final int LIMIT = 256;
    private final LinkedHashMap<Integer, Member> members = new LinkedHashMap<>();
    private final List<Group> open = new ArrayList<>();

    private static final class Group {
        final Vec3 origin;
        final Instant expires;
        int newest;
        int count;
        long sum;

        Group(Vec3 origin, Instant now) {
            this.origin = origin;
            expires = now.plusSeconds(1);
        }

        boolean near(Vec3 point) {
            return Math.abs(origin.y() - point.y()) <= 1
                    && Math.hypot(origin.x() - point.x(), origin.z() - point.z()) <= 0.8;
        }
    }

    private static final class Member {
        final String text;
        final Group group;
        Instant seen;

        Member(String text, Group group, Instant now) {
            this.text = text;
            this.group = group;
            seen = now;
        }
    }

    record Decision(boolean hidden, long sum, int count) {}

    // Expired members stay known so drifting stands cannot join another burst.
    boolean begin(Instant now) {
        boolean changed = false;
        var groups = open.iterator();
        while (groups.hasNext()) {
            Group group = groups.next();
            if (!now.isBefore(group.expires)) {
                changed |= group.count > 1;
                group.count = 0;
                groups.remove();
            }
        }
        Instant cutoff = now.minusSeconds(2);
        members.values().removeIf(member -> !member.seen.isAfter(cutoff));
        return changed;
    }

    boolean offer(NameTag tag, long amount, Instant now) {
        Member known = members.get(tag.id());
        if (known != null) {
            known.seen = now;
            return false;
        }
        Group group = null;
        for (Group candidate : open) {
            if (candidate.near(tag.position())) {
                group = candidate;
                break;
            }
        }
        if (group == null) {
            group = new Group(tag.position(), now);
            open.add(group);
        }
        group.newest = tag.id();
        group.count++;
        group.sum = DamageLedger.add(group.sum, amount);
        members.put(tag.id(), new Member(tag.text(), group, now));
        if (members.size() > LIMIT) {
            Group evicted = members.pollFirstEntry().getValue().group;
            open.remove(evicted);
            evicted.count = 0;
            return true;
        }
        return group.count > 1;
    }

    Decision decision(int id, String text) {
        Member member = members.get(id);
        if (member == null || !member.text.equals(text) || member.group.count < 2) {
            return null;
        }
        Group group = member.group;
        return new Decision(id != group.newest, group.sum, group.count);
    }

    int size() {
        return members.size();
    }
}
