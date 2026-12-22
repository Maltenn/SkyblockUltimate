package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.List;

record PartyListing(String leader, boolean master, String floor, List<Member> members,
        int classMinimum, int dungeonMinimum, String note, String blocked, boolean carry, boolean nonPug) {
    record Member(String player, DungeonClass role, int level) {}

    boolean open() {
        return members.size() < 5;
    }
}
