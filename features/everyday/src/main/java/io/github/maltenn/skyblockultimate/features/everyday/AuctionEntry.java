package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth;

/** Whether to fetch coins before the Dark Auction: its door asks for them in the purse. */
final class AuctionEntry {
    /** docs/game/guides/trading.md, from both wikis; no recording shows a player turned away. */
    static final long COINS = 400_000;
    /** Long enough to reach the bank and the door, short enough to matter now. */
    private static final long SOON_SECONDS = 300;

    private AuctionEntry() {
    }

    /** The event's name, with what to bring while that is missing and the player can still fetch it. */
    static String name(SkyblockEvent event, long secondsLeft, ValueReader reader) {
        return event == SkyblockEvent.DARK_AUCTION && secondsLeft <= SOON_SECONDS && bring(reader)
                ? event.displayName() + " · bring " + Format.shortNumber(COINS) : event.displayName();
    }

    private static boolean bring(ValueReader reader) {
        long purse = reader.get(SkyblockValues.PURSE).orElse(COINS);
        if (purse >= COINS || reader.get(SkyblockValues.PROFILE_MODE).filter("Bingo"::equalsIgnoreCase).isPresent()) {
            return false; // Bingo profiles cannot join at all
        }
        // Without enough in the bank there is nothing to do about it. An unread bank may have it.
        var bank = NetWorth.bank(reader.get(SkyblockValues.BANK).orElse(""));
        return bank.isEmpty() || purse + bank.getAsDouble() >= COINS;
    }
}
