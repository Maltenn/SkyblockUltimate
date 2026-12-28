package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.OrderBook.Rank;
import io.github.maltenn.skyblockultimate.features.items.OrderBook.Tracked;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Immutable display snapshot so equal refreshes don't invalidate the HUD. */
record OrderCard(List<Row> rows, long ready, long locked, long offers, String hint) {
    record Row(String name, String detail, Tone tone) {}

    static OrderCard preview() {
        return new OrderCard(List.of(new Row("Wheat", "64/64 · Claim", Tone.SUCCESS),
                new Row("Clay", "38% · Undercut", Tone.WARNING)), 1, 3400, 15200, "");
    }

    static OrderCard snapshot(OrderBook book, OrderBook.Totals totals, long now, long stale, long warn, long limit) {
        var rows = book.orders.stream().sorted(Comparator.comparingInt((Tracked o) ->
                        o.claimable > 0 ? 0 : o.rank == Rank.BEATEN ? 1 : o.stale(now, stale) ? 2 : 3)
                .thenComparingLong(o -> o.placedAt)).limit(limit).map(o -> row(o, now, stale, warn)).toList();
        String hint = book.unsure ? "Open Manage Orders to update" : book.lastSync < 0 ? "Not read yet · open Manage Orders" : "";
        return new OrderCard(rows, totals.claimable(), totals.coins(), totals.offers(), hint);
    }

    private static Row row(Tracked o, long now, long stale, long warn) {
        String fill = o.full || o.amount < 100 ? o.filled + "/" + o.amount
                : Math.min(99, Math.round(100.0 * o.filled / o.amount)) + "%";
        String state;
        Tone tone;
        if (o.claimable > 0) {
            state = "Claim";
            tone = Tone.SUCCESS;
        } else if (o.expiring(now, warn)) {
            state = o.expiresAt <= now ? o.estimated ? "Probably expired" : "Expired" : "Expires soon";
            tone = Tone.WARNING;
        } else if (o.rank == Rank.BEATEN) {
            state = o.buy ? "Outbid" : "Undercut";
            tone = Tone.WARNING;
        } else if (o.stale(now, stale)) {
            state = "No progress";
            tone = Tone.WARNING;
        } else {
            state = o.full ? "Filled" : o.rank == Rank.TIED ? "Tied for best" : o.buy ? "Buy order" : "Sell offer";
            tone = Tone.NEUTRAL;
        }
        return new Row(o.product, fill + " · " + state + (Double.isNaN(o.price) ? " · price unknown" : ""), tone);
    }

    Element draw() {
        List<Element> body = new ArrayList<>();
        if (!hint.isEmpty()) body.add(Ui.hint(hint));
        for (Row row : rows) body.add(Ui.row(row.name(), row.detail(), row.tone()));
        body.add(Ui.row("Coins in orders", Format.coins(locked) + " buy · " + Format.coins(offers) + " sell"));
        return Ui.card(header(ready), body);
    }

    private static Element header(long ready) {
        return Ui.header("Bazaar orders", Ui.chip(ready + " ready", ready > 0 ? Tone.SUCCESS : Tone.NEUTRAL));
    }

    static Element panel(OrderBook book, OrderBook.Totals totals, long now) {
        long oldest = book.orders.stream().mapToLong(o -> o.placedAt).min().orElse(now);
        List<Element> rows = new ArrayList<>();
        if (totals.open() > 0) rows.add(Ui.row("Open orders", Long.toString(totals.open())));
        if (totals.coins() > 0) rows.add(Ui.row("Coins in buy orders", Format.coins(totals.coins())));
        if (totals.offers() > 0) rows.add(Ui.row("Coins in sell offers", Format.coins(totals.offers())));
        if (totals.open() > 0 && now - oldest >= 60_000) rows.add(Ui.row("Oldest order", ago(now - oldest)));
        if (totals.beaten() > 0) rows.add(Ui.row("Outbid or undercut", Long.toString(totals.beaten()), Tone.WARNING));
        if (book.unsure) rows.add(Ui.hint("Reopen this menu to update"));
        if (rows.isEmpty() && totals.claimable() == 0) return Element.EMPTY;
        return Ui.card(totals.claimable() > 0 ? header(totals.claimable()) : Ui.header("Orders"), rows);
    }

    static String ago(long millis) {
        return millis < 60_000 ? "just now" : age(millis) + " ago";
    }

    static String age(long millis) {
        long minutes = Math.max(0, millis / 60000);
        if (minutes == 0) return "0m";
        return minutes < 24 * 60 ? SkyblockCalendar.rough(minutes * 60) : SkyblockCalendar.countdown(minutes * 60);
    }
}
