package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Invites that can still be accepted, the newest first. */
final class PartyInvites {
    static final long LASTS_MILLIS = 60_000;
    /** An invite younger than this may have come while the player was typing about another one. */
    static final long READ_MILLIS = 1_000;
    static final long BOOP_MILLIS = 30_000;
    private static final int KEEP = 5;

    /** @param again the player disbanded your party less than a minute before, so it is the same party again */
    record Invite(String player, long at, long until, boolean again) {
        long secondsLeft(long now) {
            return Math.max(0, (until - now + 999) / 1000);
        }
    }

    private final List<Invite> open = new ArrayList<>();
    private String disbandedBy = "";
    private long disbandedAt;
    private String booper = "";
    private long boopedUntil;

    /** Someone booped the player: who, and until when an answer makes sense. */
    void booped(String player, long now) {
        booper = player;
        boopedUntil = now + BOOP_MILLIS;
    }

    void answered() {
        booper = "";
    }

    /** The last player who booped, while that is news and no invite waits. */
    Optional<Invite> boop(long now) {
        if (booper.isEmpty() || now >= boopedUntil || !open(now).isEmpty()) return Optional.empty();
        return Optional.of(new Invite(booper, boopedUntil - BOOP_MILLIS, boopedUntil, false));
    }

    void disbanded(String player, long now) {
        disbandedBy = player;
        disbandedAt = now;
    }

    Invite invited(String player, long lasts, long now) {
        boolean again = player.equalsIgnoreCase(disbandedBy) && now - disbandedAt < LASTS_MILLIS;
        gone(player);
        // Whoever booped and then invites wants you in their party, not an invite to yours.
        if (player.equalsIgnoreCase(booper)) answered();
        var invite = new Invite(player, now, now + lasts, again);
        open.addFirst(invite);
        if (open.size() > KEEP) open.removeLast();
        return invite;
    }

    void gone(String player) {
        open.removeIf(invite -> invite.player().equalsIgnoreCase(player));
    }

    void clear() {
        open.clear();
    }

    List<Invite> open(long now) {
        open.removeIf(invite -> now >= invite.until());
        return List.copyOf(open);
    }

    Optional<Invite> newest(long now) {
        return open(now).stream().findFirst();
    }
}
