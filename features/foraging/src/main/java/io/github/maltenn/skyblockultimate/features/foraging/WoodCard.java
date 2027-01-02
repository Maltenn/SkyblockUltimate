package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.Comparator;

/** @param partial whether a wood without an NPC price is missing from the coins */
record WoodCard(long rows, boolean axeOnly, boolean coins, boolean partial, boolean xp, String target, long goal, long current) {
    static final ValueKey<WoodCard> KEY = ValueKey.of("foraging.wood_card", WoodCard.class);

    static HudWidget widget() {
        var fig = WoodRate.KEYS.get("fig");
        var mangrove = WoodRate.KEYS.get("mangrove");
        return HudWidget.builder("foraging.wood_rate").hiddenByDefault().name("Wood").show(Show.WHEN_ACTIVE)
                .activity(WoodRate.LOGS_SESSION).placement(Placement.below(Id.of("foraging.tree_progress"), 4))
                .happening(reader -> reader.get(WoodRate.LOGS_PER_HOUR_LIVE).isPresent()
                        || reader.get(SkyblockValues.HELD_ITEM).filter(item -> "AXE".equals(item.type())).isPresent())
                .content(WoodCard::render)
                .preview(KEY, new WoodCard(3, true, true, false, true, "all", 0, 14_450))
                .preview(WoodRate.LOGS_SESSION, 14_450L).preview(WoodRate.LOGS_PER_HOUR_LIVE, 4000L)
                .preview(fig.session(), 12_400L).preview(fig.rate(), 3100L)
                .preview(mangrove.session(), 2050L).preview(mangrove.rate(), 900L)
                .preview(WoodRate.WOOD_COINS_PER_HOUR, 1_200_000L).preview(WoodRate.XP_PER_HOUR, 210_000L)
                .build();
    }

    static String name(String type) {
        return Woods.ALL.stream().filter(w -> w.type().equals(type)).map(Woods.Wood::name)
                .findFirst().orElse("logs");
    }

    static String number(long n) {
        return ShortNumber.of(n);
    }

    static Element render(ValueReader reader) {
        WoodCard view = reader.get(KEY).orElse(null);
        if (reader.get(WoodRate.LOGS_SESSION).orElse(0L) == 0 || view == null) return Element.EMPTY;
        boolean paused = reader.get(WoodRate.WOOD_PAUSED).orElse(false);
        if (view.axeOnly && paused && reader.get(SkyblockValues.HELD_ITEM)
                .filter(item -> "AXE".equals(item.type())).isEmpty()) return Element.EMPTY;

        boolean reached = view.goal > 0 && view.current >= view.goal;
        Tone tone = reached ? Tone.SUCCESS : Tone.NEUTRAL;
        long rate = reader.get(WoodRate.LOGS_PER_HOUR_LIVE).orElseGet(() -> reader.get(WoodRate.LOGS_PER_HOUR).orElse(0L));
        var lines = new ArrayList<Element>();
        record Row(Woods.Wood wood, long count) {}
        Woods.ALL.stream().map(w -> new Row(w, reader.get(WoodRate.KEYS.get(w.type()).session()).orElse(0L)))
                .filter(row -> row.count > 0).sorted(Comparator.comparingLong(Row::count).reversed())
                .limit(view.rows).forEach(row -> {
                    var keys = WoodRate.KEYS.get(row.wood.type());
                    long hourly = reader.get(keys.live()).orElseGet(() -> reader.get(keys.rate()).orElse(0L));
                    lines.add(Ui.itemColumns(row.wood.icon(), row.wood.name(), Ui.value(number(row.count) + " " + Plural.of(row.count, "log")),
                            Ui.value(hourly == 0 ? "" : number(hourly) + "/h")));
                });
        if (view.coins) reader.get(WoodRate.WOOD_COINS_PER_HOUR)
                .ifPresent(n -> lines.add(Ui.row("Profit/h", number(n) + (view.partial ? "+" : ""))));
        if (reader.get(HudWidget.EXPANDED).orElse(false)) {
            if (reader.get(FrogMask.SHOW_ROW).orElse(false)) {
                String region = reader.get(FrogMask.REGION).orElse("");
                long seconds = reader.get(FrogMask.LEFT).orElse(0L);
                if (!region.isEmpty() && seconds > 0) {
                    String time = SkyblockCalendar.rough(seconds);
                    lines.add(Ui.row("Frog Mask", region + " · " + time + " left",
                            reader.get(FrogMask.ACTIVE).orElse(false) ? Tone.SUCCESS : Tone.NEUTRAL));
                }
            }
            if (view.coins) {
                reader.get(TreeGifts.COINS).ifPresent(n -> lines.add(Ui.row("Tree gifts/h", number(n))));
                reader.get(TreeGifts.UNPRICED).ifPresent(names -> lines.add(Ui.hint("No price: " + names)));
            }
            reader.get(TreeGifts.WHISPERS_HOUR).ifPresent(hourly -> {
                lines.add(Ui.row("Whispers/h", number(hourly)));
                String next = reader.get(Hotf.CHEAPEST).orElse("");
                long missing = reader.get(Hotf.CHEAPEST_COST).orElse(0L) - reader.get(Hotf.WHISPERS).orElse(Long.MAX_VALUE);
                if (!next.isEmpty() && missing > 0) lines.add(Ui.hint(next + " in ~" + minutes(missing * 60.0 / hourly)));
            });
            reader.get(TreeGifts.SHARES).ifPresent(rows -> rows.lines().forEach(row -> lines.add(Ui.hint(row))));
        }
        if (view.xp) reader.get(WoodRate.XP_PER_HOUR).ifPresent(n -> lines.add(Ui.row("Foraging XP/h", number(n))));
        if (view.goal > 0) {
            lines.add(Ui.meter(Math.min(1f, (float) view.current / view.goal), reached ? tone : Tone.ACCENT));
            String eta = reader.get(WoodRate.WOOD_GOAL_SECONDS)
                    .map(s -> "About " + SkyblockCalendar.countdown(s < 60 ? s : (s + 59) / 60 * 60) + " to ").orElse("");
            lines.add(Ui.hint((reached ? "Reached " : eta) + number(view.goal) + " " + name(view.target)));
        }
        if (rate == 0) return Ui.card(paused ? Ui.header("Wood", Ui.chip("Paused", Tone.NEUTRAL)) : Ui.header("Wood"), lines);
        return Ui.card(Ui.header("Wood", Ui.value(number(rate) + " logs/h" + (paused ? " · paused" : ""), tone)), lines);
    }

    private static String minutes(double minutes) {
        long all = (long) Math.ceil(minutes);
        return SkyblockCalendar.countdown(all * 60);
    }
}
