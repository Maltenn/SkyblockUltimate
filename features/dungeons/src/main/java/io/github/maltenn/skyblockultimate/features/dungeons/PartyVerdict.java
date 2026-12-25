package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.EnumSet;
import java.util.Set;

record PartyVerdict(Status status, Set<DungeonClass> missing, int copies, int ownLevel) {
    enum Status {
        BLOCKED(0x55F7768E), MATCH(0x5566D9A0), DUPLICATE(0x55E0AF68), NEUTRAL(0x22A9B1D6);

        final int tint;

        Status(int tint) {
            this.tint = tint;
        }
    }

    static PartyVerdict assess(PartyListing party, OwnClasses own) {
        var missing = EnumSet.allOf(DungeonClass.class);
        var selected = own.selected().orElse(null);
        int copies = 0;
        for (var member : party.members()) {
            missing.remove(member.role());
            if (member.role() == selected) copies++;
        }
        int level = selected == null ? -1 : own.level(selected);
        Status status = Status.NEUTRAL;
        if (!party.blocked().isEmpty()) status = Status.BLOCKED;
        else if (copies > 0) status = Status.DUPLICATE;
        else if (selected != null && party.open() && !party.members().isEmpty()
                && (party.dungeonMinimum() == 0 || own.catacombs() >= party.dungeonMinimum())
                && (party.classMinimum() == 0 || level >= party.classMinimum())) {
            status = Status.MATCH;
        }
        return new PartyVerdict(status, missing, copies, level);
    }
}
