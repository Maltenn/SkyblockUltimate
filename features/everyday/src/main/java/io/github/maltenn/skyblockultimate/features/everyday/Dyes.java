package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.link.Links;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.*;
import java.net.URI;
import java.time.InstantSource;
import java.util.*;

/**
 * Every dye on one page, {@code /sbu dyes}: where it comes from, its odds for this player now and what is left on
 * average. In play it only counts what no other feature counts, and reads Vincent's menus when the player opens them.
 */
@RegisterFeature(id = "everyday.dyes")
public final class Dyes implements Feature {
    /** Below 0: the one the mod has read. */
    public static final Setting<Double> MAGIC_FIND = Setting.number("everyday.dyes.magic_find", -1, -1, 1000);
    private static final String WIKI = "https://hypixelskyblock.minecraft.wiki/w/";

    private Tracker tracker;

    @Override
    public void activate(FeatureContext context) {
        var trackers = context.service(Trackers.class);
        var clock = context.service(InstantSource.class);
        var book = new DyeBook(trackers, context.service(Values.class), context.service(Settings.class), context.service(Prices.class),
                context.service(InventoryQuery.class), clock);
        tracker = trackers.tracker(DyeBook.TRACKER);
        count(context);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(book::menu));
        RareDrops.READING.join(context);

        var links = context.service(Links.class);
        var pages = context.service(RankedPages.class);
        context.own(context.service(ModCommands.class).add(context.featureId(), "dyes", input -> {
            if (!input.isBlank()) throw new IllegalArgumentException("Type /sbu dyes");
            return pages.open(new DyesPage(book::read, clock, item -> links.confirm(new Links.Link("Wiki",
                    URI.create(WIKI + item.replace(' ', '_')))))) ? "" : "Can't open it right now";
        }));
    }

    private void count(FeatureContext context) {
        var triggers = context.service(Triggers.class);
        var kills = new HashMap<String, List<String>>();
        var listened = new HashMap<String, Map<String, String>>();
        for (Dye dye : DyeTable.ALL) {
            for (Source source : dye.sources()) {
                for (Count count : source.counts()) {
                    switch (count) {
                        case Count.Kill kill -> kill.names().forEach(name ->
                                kills.computeIfAbsent(name, n -> new ArrayList<>()).add(source.key()));
                        case Count.On on -> listened.computeIfAbsent(on.trigger() + " " + on.field(), t -> new HashMap<>())
                                .put(on.value(), source.key());
                        case Count.Total ignored -> { }
                    }
                }
            }
        }
        context.on(KillCredited.class, kill -> {
            var sources = kills.get(kill.death().name().toLowerCase(Locale.ROOT));
            if (sources != null) for (String source : sources) tracker.count(source, 1);
        });
        listened.forEach((what, sources) -> {
            String[] words = what.split(" ");
            context.own(triggers.listen(Id.of(words[0]), fields -> {
                String source = sources.get(words[1].equals("runic") ? runic(fields) : String.valueOf(fields.get(words[1])));
                if (source != null) tracker.count(source, 1);
            }));
        });
        // Only the player's own: DyeFinds in the reading sees to that.
        context.own(triggers.listen(Id.of("drop.rare"), fields -> DyeTable.byName(String.valueOf(fields.get("item"))).ifPresent(dye ->
                tracker.add(DyeBook.FOUND + dye.id(), fields.get("count") instanceof Number n ? Math.max(1, n.longValue()) : 1))));
    }

    /** The lowest level of the bracket a runic mob is in, which decides its odds. */
    private static String runic(Map<String, Object> fields) {
        if ("corrupted".equals(fields.get("kind")) || !(fields.get("level") instanceof Number number)) return "";
        long level = number.longValue();
        return level < 1 ? "" : level < 50 ? "1" : Long.toString(Math.min(200, level / 50 * 50));
    }
}
