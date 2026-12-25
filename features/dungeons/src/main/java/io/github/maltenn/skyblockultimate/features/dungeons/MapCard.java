package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record MapCard(MapDecoder grid, MapMarks marks, int own, String arrow, Options options,
               Map<Integer, String> names, int target, boolean symbols) {
    MapCard(MapDecoder grid, MapMarks marks, int own, String arrow, Options options) {
        this(grid, marks, own, arrow, options, Map.of(), -1, false);
    }

    record Options(int cell, boolean legend, boolean players, boolean ownArrow, boolean checks,
                   boolean unopened, boolean puzzles) {}

    static Element preview() {
        var start = new MapRoom(List.of(14), Kind.ENTRANCE, State.DISCOVERED, "");
        var puzzle = new MapRoom(List.of(15), Kind.PUZZLE, State.WHITE, "");
        var grid = new MapDecoder(List.of(start, puzzle), Map.of(14, start, 15, puzzle), Map.of(28, Edge.NORMAL));
        return render(new MapCard(grid, new MapMarks(List.of(), false), 14, "↑",
                new Options(10, true, true, true, true, true, true)));
    }

    static Element render(MapCard model) {
        if (model == null || model.grid.rooms().isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        for (int y = 0; y < 11; y++) rows.add(model.line(y));
        var body = new ArrayList<Element>();
        // Keep all grid lines in one HUD row when a look folds vertical flows.
        body.add(Element.row(0, Element.column(0, rows)));
        if (model.options.legend) {
            var kinds = EnumSet.noneOf(Kind.class);
            for (var room : model.grid.rooms()) if (model.visible(room)) kinds.add(room.kind());
            var legend = new ArrayList<Element>();
            for (var kind : kinds) {
                var name = kind.name().charAt(0) + kind.name().substring(1).toLowerCase(Locale.ROOT);
                if (model.symbols && !MapPalette.symbol(kind).isEmpty()) name = MapPalette.symbol(kind) + " " + name;
                legend.add(Element.row(1, bar(4, 4, MapPalette.fill(kind)),
                        Ui.flat(Span.of(name)).withScale(0.65f)));
            }
            body.add(Element.row(3, legend.toArray(Element[]::new)));
        }
        return Ui.card(body.toArray(Element[]::new));
    }

    private boolean visible(MapRoom room) {
        return room != null && (room.discovered() || options.unopened);
    }

    private static Element bar(int w, int h, ColorRef color) {
        return color == MapPalette.EMPTY ? new Element.Spacer(w, h) : new Element.Bar(1, w, h, color, color);
    }

    private Element line(int y) {
        int size = options.cell, gap = 4;
        int height = y % 2 == 0 ? size : gap;
        var row = new ArrayList<Element>();
        ColorRef run = null;
        int length = 0;
        for (int x = 0; x < 11; x++) {
            int tile = y / 2 * 6 + x / 2;
            int width = x % 2 == 0 ? size : gap;
            var room = grid.tiles().get(tile);
            ColorRef color = MapPalette.EMPTY;
            Element overlay = null;
            if (visible(room)) {
                var fill = MapPalette.fill(room.kind());
                if (width == size && height == size) {
                    color = fill;
                    overlay = overlay(tile, room);
                } else if (width == gap && height == gap) {
                    if (room == grid.tiles().get(tile + 1) && room == grid.tiles().get(tile + 6)
                            && room == grid.tiles().get(tile + 7)) color = fill;
                } else {
                    boolean down = height == gap;
                    var edge = grid.edges().get(tile * 2 + (down ? 1 : 0));
                    if (edge == Edge.JOIN) color = fill;
                    else if (edge != null && visible(grid.tiles().get(tile + (down ? 6 : 1))))
                        overlay = bar(down ? 3 : gap, down ? gap : 3, MapPalette.door(edge));
                }
            }
            if (length > 0 && (overlay != null || !color.equals(run))) {
                row.add(bar(length, height, run));
                length = 0;
            }
            if (overlay != null) {
                row.add(new Element.Stack(List.of(bar(width, height, color), overlay), Anchor.CENTER));
            } else {
                run = color;
                length += width;
            }
        }
        if (length > 0) row.add(bar(length, height, run));
        return Element.row(0, row.toArray(Element[]::new));
    }

    private Element overlay(int tile, MapRoom room) {
        var spans = new ArrayList<Span>();
        // Where the player's role goes next.
        if (tile == target) spans.add(Span.of("◆", Tone.ACCENT.text()));
        if (symbols && tile == room.first() && !MapPalette.symbol(room.kind()).isEmpty()) {
            spans.add(Span.of(MapPalette.symbol(room.kind())));
        }
        if (!room.discovered()) spans.add(Span.of("?", Tone.INFO.text()));
        else if (options.checks && tile == room.first()) {
            switch (room.state()) {
                case WHITE -> spans.add(Span.of("✔", Tone.NEUTRAL.text()));
                case GREEN -> spans.add(Span.of("✔", Tone.SUCCESS.text()));
                case FAILED -> spans.add(Span.of("✖", Tone.DANGER.text()));
                default -> { }
            }
        }
        if (options.ownArrow && tile == own && !arrow.isEmpty()) spans.add(Span.of(arrow, Tone.ACCENT.text()));
        if (options.players) {
            for (var player : marks.players()) {
                if (player.tile() != tile) continue;
                var cls = player.cls();
                spans.add(cls == null ? Span.of("•") : Span.of(cls.letter, ColorRef.rgb(cls.tint & 0xffffff)));
            }
        }
        String label = "";
        if (room.discovered() && tile == room.first()) {
            if (options.puzzles && room.kind() == Kind.PUZZLE) label = room.puzzle();
            if (label.isEmpty()) {
                for (int part : room.tiles()) {
                    label = names.getOrDefault(part, "");
                    if (!label.isEmpty()) break;
                }
            }
        }
        if (spans.isEmpty() && label.isEmpty()) return null;
        float scale = Math.min(0.85f, options.cell / (10f * Math.max(1, spans.size())));
        var symbols = Ui.flat(spans.toArray(Span[]::new)).withScale(scale);
        if (label.isEmpty()) return symbols;
        String word = label.split(" ", 2)[0];
        return Element.column(0, symbols.withScale(Math.min(scale, options.cell / 20f)),
                Ui.flat(Span.of(word)).withScale(options.cell / (float) Math.max(20, word.length() * 7)));
    }
}
