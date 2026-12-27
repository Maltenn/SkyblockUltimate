package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth;
import java.util.OptionalDouble;
import java.util.Set;

/** What the event timers say about the Dark Auction and the New Year: who can go, and what for. */
final class AuctionEntry {
    /** docs/game/guides/trading.md, from both wikis; no recording shows a player turned away. */
    static final long COINS = 400_000;
    /** Long enough to reach the bank and the door, short enough to matter now. */
    private static final long SOON_SECONDS = 300;
    private static final Set<String> CANNOT_JOIN = Set.of("Bingo", "Stranded");

    private AuctionEntry() {
    }

    /** Whether this profile can do anything with the event: Bingo cannot join a Dark Auction, Stranded never gets to the Hub. */
    static boolean open(SkyblockEvent event, ValueReader reader) {
        return event != SkyblockEvent.DARK_AUCTION
                || reader.get(SkyblockValues.PROFILE_MODE).filter(CANNOT_JOIN::contains).isEmpty();
    }

    /** What a reminder calls the event: the New Year's one errand instead of its name. */
    static String errand(SkyblockEvent event, long secondsLeft, ValueReader reader) {
        return cake(event, reader) ? "New Year cake at the Baker" : name(event, secondsLeft, reader);
    }

    /** Stranded profiles never get to the Baker. */
    static boolean cake(SkyblockEvent event, ValueReader reader) {
        return event == SkyblockEvent.NEW_YEAR && reader.get(SkyblockValues.PROFILE_MODE).filter("Stranded"::equals).isEmpty();
    }

    /** The event's name, with what to bring while that is missing and the player can still fetch it. */
    static String name(SkyblockEvent event, long secondsLeft, ValueReader reader) {
        return event == SkyblockEvent.DARK_AUCTION && secondsLeft <= SOON_SECONDS && bring(reader)
                ? event.displayName() + " · bring " + Format.shortNumber(COINS) : event.displayName();
    }

    private static boolean bring(ValueReader reader) {
        long purse = reader.get(SkyblockValues.PURSE).orElse(COINS);
        if (purse >= COINS || !open(SkyblockEvent.DARK_AUCTION, reader)) {
            return false;
        }
        // Without enough in the bank there is nothing to do about it. An unread bank may have it.
        var bank = NetWorth.bank(reader.get(SkyblockValues.BANK).orElse(""));
        var own = reader.get(SkyblockValues.PERSONAL_BANK).map(NetWorth::bank).orElse(OptionalDouble.of(0));
        return bank.isEmpty() || own.isEmpty() || purse + bank.getAsDouble() + own.getAsDouble() >= COINS;
    }
}
