package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record TotemScan(Pattern name, Pattern remaining, Pattern owner) {
    static final TotemScan DEFAULT = new TotemScan(TotemPatterns.NAME.compiled(),
            TotemPatterns.REMAINING.compiled(), TotemPatterns.OWNER.compiled());

    record Seen(int id, Vec3 position, double distance, String owner, OptionalLong seconds,
                double bottom, double top) {
        Seen(int id, Vec3 position, double distance, String owner, OptionalLong seconds) {
            this(id, position, distance, owner, seconds, position.y(), position.y());
        }
    }

    List<Seen> read(List<NameTag> tags, Vec3 player) {
        String anchor = TotemPatterns.NAME.anchor().orElseThrow();
        int first = 0;
        while (first < tags.size() && !tags.get(first).text().contains(anchor)) first++;
        if (first == tags.size()) return List.of();

        List<Seen> result = new ArrayList<>();
        for (int i = first; i < tags.size(); i++) {
            NameTag tag = tags.get(i);
            if (tag.text().contains(anchor) && name.matcher(tag.text()).matches()) {
                result.add(stack(tag, tags, player));
            }
        }
        return result;
    }

    private Seen stack(NameTag nameTag, List<NameTag> tags, Vec3 player) {
        Vec3 p = nameTag.position();
        double ownerY = p.y(), timeY = p.y();
        double nearestOwner = Double.POSITIVE_INFINITY, nearestTime = Double.POSITIVE_INFINITY;
        String who = "";
        OptionalLong time = OptionalLong.empty();
        for (NameTag tag : tags) {
            Vec3 line = tag.position();
            if (tag.id() == nameTag.id() || Math.abs(p.y() - line.y()) > 3
                    || Math.hypot(p.x() - line.x(), p.z() - line.z()) > .6) continue;
            double distance = p.distanceTo(line);
            Matcher timer = remaining.matcher(tag.text());
            if (distance < nearestTime && timer.matches()) {
                OptionalLong parsed = seconds(timer);
                if (parsed.isPresent()) {
                    time = parsed;
                    timeY = line.y();
                    nearestTime = distance;
                }
            }
            Matcher person = owner.matcher(tag.text());
            if (distance < nearestOwner && person.matches()) {
                who = person.group("owner");
                ownerY = line.y();
                nearestOwner = distance;
            }
        }
        return new Seen(nameTag.id(), p, p.distanceTo(player), who, time,
                Math.min(p.y(), Math.min(ownerY, timeY)), Math.max(p.y(), Math.max(ownerY, timeY)));
    }

    static OptionalLong seconds(Matcher timer) {
        try {
            String minutes = timer.group("minutes"), seconds = timer.group("seconds");
            long total = (minutes == null ? 0 : 60L * Integer.parseInt(minutes))
                    + (seconds == null ? 0 : Integer.parseInt(seconds));
            return OptionalLong.of(total);
        } catch (NumberFormatException ignored) {
            return OptionalLong.empty();
        }
    }
}
