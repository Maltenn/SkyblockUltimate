package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Locale;

/** The last server destination stays in force even when our local DM estimate reaches zero. */
final class ChannelState {
    enum Channel {
        ALL("All"), PARTY("Party"), GUILD("Guild"), OFFICER("Officer"), COOP("Co-op"),
        PRIVATE("DM"), UNKNOWN("Unknown");

        final String label;

        Channel(String label) {
            this.label = label;
        }

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Channel remembered(String value) {
            for (Channel channel : values()) {
                if (channel != PRIVATE && channel.name().equalsIgnoreCase(value)) return channel;
            }
            return UNKNOWN;
        }
    }

    private final InstantSource clock;
    Channel channel = Channel.UNKNOWN;
    String label = channel.label;
    boolean confirmed;
    String privatePartner = "";
    private Instant privateUntil;
    boolean partyGone;
    Long partySize;
    private boolean notified;

    ChannelState(InstantSource clock) {
        this.clock = clock;
    }

    void restore(String saved) {
        select(Channel.remembered(saved));
        confirmed = false;
        partyGone = false;
    }

    void switchTo(String name) {
        select(switch (name.toUpperCase(Locale.ROOT)) {
            case "ALL" -> Channel.ALL;
            case "PARTY" -> Channel.PARTY;
            case "GUILD" -> Channel.GUILD;
            case "OFFICER" -> Channel.OFFICER;
            case "SKYBLOCK CO-OP" -> Channel.COOP;
            default -> Channel.UNKNOWN;
        });
        if (channel == Channel.UNKNOWN) label = name;
    }

    private void select(Channel next) {
        if (next != channel) partyGone = false;
        channel = next;
        label = next.label;
        confirmed = true;
        privatePartner = "";
        privateUntil = null;
        notified = false;
    }

    void open(String player) {
        select(Channel.PRIVATE);
        privatePartner = player;
        label = "DM " + player;
        message(player);
    }

    boolean message(String player) {
        if (channel != Channel.PRIVATE || !privatePartner.equalsIgnoreCase(player)) return false;
        privateUntil = clock.instant().plusSeconds(300);
        return true;
    }

    long secondsLeft() {
        if (privateUntil == null) return 0;
        Duration left = Duration.between(clock.instant(), privateUntil);
        return Math.max(0, left.getSeconds() + (left.getNano() == 0 ? 0 : 1));
    }

    boolean notifyExpiring(long seconds) {
        if (channel != Channel.PRIVATE || notified || seconds > 30) return false;
        notified = true;
        return true;
    }

    boolean risky(long seconds, boolean warnOfficer) {
        if (!confirmed && channel != Channel.ALL) return true;
        return switch (channel) {
            case PARTY -> partyGone || Long.valueOf(0).equals(partySize);
            case PRIVATE -> seconds <= 30;
            case OFFICER -> warnOfficer;
            case UNKNOWN -> true;
            default -> false;
        };
    }
}
