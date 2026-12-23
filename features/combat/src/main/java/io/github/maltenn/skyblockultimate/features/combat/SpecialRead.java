package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;

final class SpecialRead {
    // SkyHanni Mob.kt treats a tag starting in §5 (Minecraft dark purple) as runic.
    static final int RUNIC_RGB = 0xAA00AA;

    record Special(int id, SpecialKind kind, String baseName, OptionalInt level, boolean confirmed,
            String source, Optional<Box> box, Vec3 position) {}

    static Optional<Special> read(Mob mob, OptionalInt rgb, boolean colours, NormalHealth normal) {
        if (mob.boss() || mob.spawnedBy().isPresent()) {
            return Optional.empty();
        }
        return read(mob, rgb, colours, normal, corrupted(mob.lines()));
    }

    /**
     * Whether {@link #read} finds nothing special whatever the usual health of the mob is. Only for a mob that is no
     * boss and has no owner, with tag colours at hand.
     */
    static boolean plain(Mob mob, OptionalInt rgb, Optional<Matcher> mark) {
        return mark.isEmpty() && (rgb.orElse(-1) != RUNIC_RGB || mob.level().isEmpty() && mob.health().isEmpty());
    }

    /** {@link #read} for a mob that is no boss and has no owner, with its lines read before. */
    static Optional<Special> read(Mob mob, OptionalInt rgb, boolean colours, NormalHealth normal,
            Optional<Matcher> mark) {
        boolean corrupted = mark.isPresent();
        String name = mark.map(m -> m.group("name")).orElse(mob.name());
        boolean purple = colours && rgb.orElse(-1) == RUNIC_RGB
                && (mob.level().isPresent() || mob.health().isPresent())
                && (!corrupted || (mark.get().group("level") != null && mob.level().isPresent()));
        if (colours && !purple && !corrupted) {
            return Optional.empty();
        }
        int ratio = normal.ratio(name, mob.level(), mob.maxHealth().orElse(0)).orElse(0);
        boolean fallback = !colours && (ratio == 4 || ratio == 12);
        boolean runic = purple || fallback;
        corrupted |= fallback && ratio == 12;
        if (!runic && !corrupted) {
            return Optional.empty();
        }
        SpecialKind kind = runic && corrupted ? SpecialKind.BOTH
                : runic ? SpecialKind.RUNIC : SpecialKind.CORRUPTED;
        boolean confirmed = ratio == (runic ? 4 : 1) * (corrupted ? 3 : 1);
        return Optional.of(new Special(mob.id(), kind, name, mob.level(), confirmed,
                fallback ? "health" : purple ? "tag" : "name", mob.box(), mob.position()));
    }

    static Optional<Special> readTag(NameTag tag) {
        return corrupted(List.of(tag.text())).map(m -> new Special(tag.id(), SpecialKind.CORRUPTED,
                m.group("name"), m.group("level") == null ? OptionalInt.empty()
                        : OptionalInt.of(Integer.parseInt(m.group("level"))),
                false, "name", Optional.empty(), tag.position()));
    }

    static String baseName(Mob mob) {
        return corrupted(mob.lines()).map(m -> m.group("name")).orElse(mob.name());
    }

    static Optional<Matcher> corrupted(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.contains("Corrupted")) {
                Matcher match = SpecialPatterns.CORRUPTED.compiled().matcher(line.strip());
                if (match.matches()) {
                    return Optional.of(match);
                }
            }
        }
        return Optional.empty();
    }
}
