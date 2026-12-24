package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.garden.PlotBook.Plots;
import io.github.maltenn.skyblockultimate.features.garden.PlotBook.State;
import io.github.maltenn.skyblockultimate.features.garden.PlotGrid.Cell;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Five rows of five tiles: the picture or number, a red tint for pests, a thin bar for the spray left. */
final class PlotMapCard {
    /**
     * @param number the plot's number, {@code barn} in the middle
     * @param name what the teleport command takes
     * @param pests how many, 0 for none
     * @param exact false when there may be more
     * @param spray 0 to 1 of a full spray left, below 0 without one
     */
    record Tile(Cell cell, String number, String name, String icon, boolean picture, boolean locked, boolean here,
                int pests, boolean exact, float spray, String title, List<String> lore) {}

    private static final Cell BARN = new Cell(2, 2);
    private static final float INNER = 14;
    private static final float SPRAY_HEIGHT = 2;
    private static final float GAP = 2;
    /** What the plain Sprayonator gives. A longer spray shows a full bar until then. */
    private static final float FULL_SPRAY_SECONDS = 30 * 60;

    private PlotMapCard() {}

    /**
     * @param route pests per plot from the pest finder, or null while it is off
     * @param listed infested plots as the tab list names them, for when there is no route
     */
    static List<Tile> tiles(Plots plots, List<PestFinder.Plot> route, Set<String> listed,
                            Map<String, SprayBook.Effect> sprays, String here, Instant now) {
        var tiles = new ArrayList<Tile>();
        for (int row = 0; row < 5; row++) {
            for (int col = 0; col < 5; col++) {
                Cell cell = new Cell(col, row);
                if (cell.equals(BARN)) {
                    tiles.add(new Tile(cell, "barn", "barn", "minecraft:light_blue_terracotta", true, false,
                            here.equals("barn"), 0, true, -1, "§bThe Barn",
                            here.equals("barn") ? List.of("§7You are here") : List.of()));
                    continue;
                }
                var info = plots.byCell().get(cell);
                String number = info.number(), name = info.name();
                int pests = 0;
                boolean exact = false;
                if (route != null) {
                    for (var plot : route) {
                        if (!PestWarpChoice.matches(plot, name) && !PestWarpChoice.matches(plot, number)) continue;
                        pests = plot.pests();
                        exact = plot.exact();
                    }
                } else if (listed.contains(number) || listed.contains(name)) pests = 1;
                var spray = sprays.getOrDefault(name, sprays.get(number));
                long left = spray == null ? 0 : spray.left(now);
                boolean standing = here.equals(name) || here.equals(number);
                var lore = new ArrayList<String>();
                if (standing) lore.add("§7You are here");
                if (pests > 0) lore.add("§7Pests: §c" + pests + (exact ? "" : " or more"));
                if (left > 0) lore.add("§7Spray: §a" + spray.material() + " §7· " + Sprays.time(left));
                info.preset().ifPresent(preset -> lore.add("§7Preset: §f" + preset));
                switch (info.state()) {
                    case LOCKED -> lore.add("§7Locked");
                    case GREENHOUSE -> lore.add("§7Greenhouse");
                    case UNKNOWN -> lore.add("§8Open Configure Plots once for its name and icon");
                    case OPEN -> { }
                }
                tiles.add(new Tile(cell, number, name, info.icon().orElse("minecraft:lime_stained_glass_pane"),
                        info.icon().isPresent(), info.state() == State.LOCKED, standing, pests, exact,
                        left > 0 ? Math.min(1, left / FULL_SPRAY_SECONDS) : -1,
                        "§bPlot " + number + (name.equals(number) ? "" : " · " + name), List.copyOf(lore)));
            }
        }
        return tiles;
    }

    /** @param parts filled with each tile's element, to answer for it under the pointer */
    static Element build(List<Tile> tiles, long pests, Map<Element, Tile> parts, List<Element> buttons) {
        var rows = new ArrayList<Element>();
        for (int row = 0; row < 5; row++) {
            var line = new ArrayList<Element>();
            for (Tile tile : tiles.subList(row * 5, row * 5 + 5)) {
                Element drawn = draw(tile);
                parts.put(drawn, tile);
                line.add(drawn);
            }
            rows.add(new Element.Flow(true, line, GAP, Align.CENTER));
        }
        return Ui.card(Ui.header(null, "Plots", pests <= 0 ? Element.EMPTY
                        : Ui.value(pests == 1 ? "1 pest" : pests + " pests", Tone.DANGER)),
                Stream.concat(Stream.of(new Element.Flow(false, rows, GAP, Align.START)), buttons.stream()).toList());
    }

    private static Element draw(Tile tile) {
        Element face = tile.picture() ? new Element.ItemIcon(tile.icon(), 12)
                : Ui.flat(tile.pests() > 0 ? new Span(tile.number(), Tone.DANGER.text(), true)
                        : Span.of(tile.number(), tile.locked() ? ThemeTokens.HUD_LABEL : ThemeTokens.TEXT));
        Element middle = new Element.Stack(List.of(new Element.Spacer(INNER, INNER - SPRAY_HEIGHT), face), Anchor.CENTER);
        Element spray = tile.spray() < 0 ? new Element.Spacer(INNER, SPRAY_HEIGHT)
                : new Element.Bar(tile.spray(), INNER, SPRAY_HEIGHT, Tone.SUCCESS.color(), ThemeTokens.BAR_TRACK);
        var fill = tile.pests() > 0 ? Tone.DANGER.soft() : tile.locked() ? null : Tone.NEUTRAL.soft();
        var edge = tile.here() ? Tone.ACCENT.color() : tile.pests() > 0 ? Tone.DANGER.color() : null;
        // The edge takes a pixel of its own; without one the padding does, so every tile is as wide.
        return new Element.Box(new Element.Flow(false, List.of(middle, spray), 0, Align.CENTER),
                new BoxStyle(fill, edge, 1, BoxStyle.RADIUS_THEME_SMALL, edge == null ? Insets.symmetric(1, 1)
                        : Insets.NONE, 0, 0));
    }
}
