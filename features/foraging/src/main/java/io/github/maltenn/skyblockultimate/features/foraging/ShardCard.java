package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.ShardTracker.*;

import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

record ShardCard(List<Row> rows, Long lifetime, long highlightUntil, InstantSource clock) {
    static final ValueKey<ShardCard> KEY = ValueKey.of("foraging.shard_card", ShardCard.class);

    static final ValueKey<Loot> LOOT = ValueKey.of("foraging.hunt_loot_card", Loot.class);
    /** Items named while the details are held. */
    static final int LOOT_ROWS = 3;

    record Loot(List<Row> rows) {}

    record Row(String name, long count, long coins, Double hourly) {}

    static HudWidget widget() {
        return HudWidget.builder("foraging.shards").hiddenByDefault().name("Shards").show(Show.WHEN_ACTIVE)
                .activity(SESSION).happening(r -> r.get(SESSION).orElse(0L) > 0)
                .placement(Placement.below(Id.of("foraging.lasso"), 4)).content(ShardCard::render)
                .preview(KEY, new ShardCard(List.of(new Row("Cinderbat", 12, 640000, 6.4),
                        new Row("Hideonleaf", 9, 210000, 4.8), new Row("Water Snake", 5, 88000, 2.6)),
                        412L, Long.MAX_VALUE, InstantSource.system()))
                .preview(SESSION, 34L)
                .preview(TOTAL, 1204L)
                .preview(RATE, 18.0)
                .preview(COINS, 1080000L)
                .preview(COINS_RATE, 571765L)
                .preview(UNPRICED, 0L)
                .preview(LOOT, new Loot(List.of(new Row("Sea Lumies", 41, 98400, null),
                        new Row("Lushlilac", 12, 21600, null))))
                .preview(ITEM_COUNT, 53L)
                .preview(ITEM_COINS, 120000L)
                .preview(HUNT_COINS, 1200000L)
                .preview(HUNT_RATE, 635294L)
                .preview(KINDS, 6L)
                .preview(PER_CATCH, 1.7)
                .preview(LAST, "Cinderbat")
                .preview(LAST_COUNT, 2L)
                .preview(LAST_SOURCE, "hunt")
                .preview(LAST_VALUE, 106667L)
                .preview(GAP, 32.5)
                .preview(TOP, "Cinderbat")
                .preview(SENT, 6L)
                .build();
    }

    static String alert(ShardLines.Gain gain, long value) {
        return gain.name() + " Shard ×" + gain.count() + " · " + compact(value);
    }

    private static String compact(long coins) {
        return coins < 0 ? "no price" : WoodCard.number(coins) + " coins";
    }

    /** What came in, what it is worth and how fast: the same columns for shards and other drops. */
    private static Element line(String name, long count, String coins, String hourly, Tone tone) {
        return Ui.columns(name, Ui.value("×" + WoodCard.number(count), tone), Ui.value(coins, tone), Ui.value(hourly, tone));
    }

    private static Element drops(String name, long count, long coins) {
        return line(name, count, coins > 0 ? compact(coins) : "", "", Tone.NEUTRAL);
    }

    private static String rate(double value) {
        return String.format(Locale.ROOT, "%.1f", value).replace(".0", "") + "/h";
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        var lines = new ArrayList<Element>();
        String count = WoodCard.number(reader.get(SESSION).orElse(0L));
        var coins = reader.get(COINS);
        var all = reader.get(HUNT_COINS);
        String partial = reader.get(UNPRICED).orElse(0L) > 0 ? "+" : "";
        Element trailing = Ui.value(all.isPresent() ? WoodCard.number(all.get()) + partial + " coins" : count + " " + Plural.of(reader.get(SESSION).orElse(0L), "shard"));
        lines.add(Ui.row("This session", count + " " + Plural.of(reader.get(SESSION).orElse(0L), "shard") + reader.get(RATE).map(r -> " · " + rate(r)).orElse("")));
        String newest = reader.get(LAST).orElse("");
        boolean fresh = card.clock.millis() < card.highlightUntil;
        // The HUD retains its draw list. While accented, also rebuild on the next sidebar time change.
        if (fresh) reader.get(SkyblockValues.TIME);
        boolean details = reader.get(HudWidget.EXPANDED).orElse(false);
        for (Row row : card.rows) {
            lines.add(line(row.name, row.count, coins.isPresent() ? compact(row.coins) : "",
                    details && row.hourly != null ? rate(row.hourly) : "", fresh && newest.equals(row.name) ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        long others = reader.get(ITEM_COUNT).orElse(0L);
        if (others > 0) {
            var worth = reader.get(ITEM_COINS);
            lines.add(drops("Other drops", others, worth.orElse(0L)));
            if (details) reader.get(LOOT).ifPresent(loot -> {
                for (Row row : loot.rows()) lines.add(drops("  " + row.name, row.count, row.coins));
            });
        }
        if (!newest.isEmpty()) {
            String hint = "+" + reader.get(LAST_COUNT).orElse(1L) + " " + newest + " · "
                    + reader.get(LAST_SOURCE).orElse("").replace('_', ' ');
            if (card.lifetime != null) hint += String.format(Locale.US, " · %,d all time", card.lifetime);
            lines.add(Ui.hint(hint));
        }
        return Ui.card(Ui.header("Shards", trailing), lines);
    }
}
