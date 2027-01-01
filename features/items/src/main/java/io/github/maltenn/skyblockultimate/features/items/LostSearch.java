package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

/** Lets {@code /sbu find} list what {@link LostItems} remembers of items that are no longer where they were. */
final class LostSearch {
    private static final AcrossWarps<LostSearch> GAMES = new AcrossWarps<>(LostSearch::new);
    private static final int LISTED = 5;

    /** What the feature hands out. */
    interface Source {
        /** Null while nobody knows whose items they are. */
        LostLedger ledger();
        void forget();
    }

    private Source source;

    private LostSearch() {}

    static LostSearch of(Values values) { return GAMES.of(values); }

    Subscription serve(Source source) {
        this.source = source;
        return () -> {
            if (this.source == source) this.source = null;
        };
    }

    private Optional<LostLedger> ledger() {
        return Optional.ofNullable(source).map(Source::ledger);
    }

    /** @return false when nothing is remembered */
    boolean forget() {
        if (ledger().isEmpty()) return false;
        source.forget();
        return true;
    }

    /** The group below the answer, empty when nothing fits. */
    String text(ChestSearch search, Values values, boolean coop, long now) {
        var ledger = ledger().orElse(null);
        if (ledger == null) return "";
        var seen = elsewhere(values);
        var sets = values.get(KeptItems.WARDROBE).map(KeptItems::items).orElse(List.of());
        var gone = ledger.all().stream().filter(item -> !item.there() && search.matches(item.id(), item.name())
                        && seen.getOrDefault(item.print(), 0L) <= item.seen()
                        // A set of the wardrobe keeps its pieces, whichever is worn.
                        && (item.why() != LostItem.Why.UNSEEN || sets.stream().noneMatch(piece -> piece.fingerprint().filter(item.print()::equals).isPresent())))
                .sorted(Comparator.comparingLong(LostItem::at).reversed().thenComparing(LostItem::print)).toList();
        if (gone.isEmpty()) return "";
        var lines = new StringBuilder("\nNo longer there:");
        for (var item : gone.subList(0, Math.min(LISTED, gone.size()))) {
            lines.append('\n').append(item.name()).append(" · ").append(words(ledger, item, coop, now));
        }
        if (gone.size() > LISTED) lines.append("\n+").append(gone.size() - LISTED).append(" more");
        return lines.toString();
    }

    /** When a storage page showed each item last. */
    private static HashMap<String, Long> elsewhere(Values values) {
        var seen = new HashMap<String, Long>();
        for (var page : values.get(StorageStock.STOCK).map(StorageStock::pages).orElse(List.of())) {
            for (var entry : page.entries()) entry.fingerprint().ifPresent(id -> seen.merge(id, page.readMillis(), Math::max));
        }
        for (var chest : values.get(IslandChestStock.STOCK).map(IslandChestStock::chests).orElse(List.of())) {
            for (var entry : chest.entries()) entry.fingerprint().ifPresent(id -> seen.merge(id, chest.seenMillis(), Math::max));
        }
        return seen;
    }

    private static String words(LostLedger ledger, LostItem item, boolean coop, long now) {
        String when = ago(now - item.at());
        String coins = item.coins() > 0 ? " for " + Format.coins(item.coins()) : "";
        return switch (item.why()) {
            case SOLD -> {
                long left = ledger.buyBack(item, now) / 60_000;
                yield "sold to an NPC" + coins + ", " + when + (left > 0 ? " · buy it back within " + left + "m" : "");
            }
            case TRADED -> "traded " + when;
            case AUCTIONED -> "sold in the Auction House" + coins + ", " + when;
            case LISTED -> "in the Auction House, seen " + ago(now - item.seen());
            case DONATED -> "donated to the Museum " + when;
            case SALVAGED -> "salvaged " + when;
            case UNSEEN, THERE -> "last seen " + ago(now - item.seen()) + " " + LostPlace.label(item.place()).orElse("")
                    // Only chests are shared: each player has an Ender Chest and Backpacks of their own.
                    + (coop && LostPlace.chest(item.place()) ? " · a co-op partner may have moved it" : "")
                    + (item.id().startsWith("PET") && item.place().equals(LostPlace.CARRIED) ? " · look in your Pets menu" : "");
        };
    }

    private static String ago(long millis) {
        long minutes = Math.max(0, millis) / 60_000;
        return minutes < 1 ? "just now" : minutes < 60 ? minutes + "m ago" : minutes < 1440 ? minutes / 60 + "h ago" : minutes / 1440 + "d ago";
    }
}
