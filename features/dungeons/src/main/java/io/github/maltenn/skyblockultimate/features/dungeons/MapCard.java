package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.features.dungeons.MapMarks.Spot;
import java.util.*;

/**
 * @param me where the player stands on the Magical Map, null if unknown
 * @param own the square the player is in, -1 between rooms
 * @param names of rooms by square, only of those the player has entered
 * @param secrets found and all, by a room's first square
 */
record MapCard(MapDecoder grid, MapLayout layout, MapMarks marks, Spot me, int own, String arrow, Options options,
               Map<Integer, String> names, Map<Integer, MapSecrets.Count> secrets, int target, List<TeamJobs.Job> jobs) {
    MapCard(MapDecoder grid, MapLayout layout, MapMarks marks, Spot me, int own, String arrow, Options options,
            Map<Integer, String> names, Map<Integer, MapSecrets.Count> secrets, int target) {
        this(grid, layout, marks, me, own, arrow, options, names, secrets, target, List.of());
    }

    /** For the Spirit Leap menu, also while the map itself is off. */
    static final ValueKey<MapCard> KEY = ValueKey.of("dungeons.map_model", MapCard.class);
    private static final int GAP = 4;
    private static final float NAME = 0.5f, KEY_TEXT = 0.55f, TEAM_TEXT = 0.6f;

    /** @param teamNames beside the marks, while a leap is chosen */
    record Options(int cell, boolean legend, boolean players, boolean ownArrow, boolean checks, boolean unopened,
                   boolean puzzles, boolean secrets, boolean heads, boolean teamNames, List<ColorRef> colors, boolean symbols) {
        Options { colors = List.copyOf(colors); }

        Options(int cell, boolean legend, boolean players, boolean ownArrow, boolean checks, boolean unopened,
                boolean puzzles, boolean secrets, boolean heads, boolean teamNames, List<ColorRef> colors) {
            this(cell, legend, players, ownArrow, checks, unopened, puzzles, secrets, heads, teamNames, colors, false);
        }

        ColorRef fill(Kind kind) { return colors.get(kind.ordinal()); }
    }

    static Element preview() {
        // Half a run in, so the editor shows what the card really looks like.
        var altar = new MapRoom(List.of(7, 8), Kind.NORMAL, State.WHITE, "");
        var rooms = List.of(new MapRoom(List.of(2), Kind.ENTRANCE, State.DISCOVERED, ""),
                new MapRoom(List.of(6), Kind.PUZZLE, State.WHITE, ""), altar,
                new MapRoom(List.of(9), Kind.FAIRY, State.DISCOVERED, ""),
                new MapRoom(List.of(10, 15, 16), Kind.NORMAL, State.GREEN, ""),
                new MapRoom(List.of(12), Kind.UNOPENED, State.UNOPENED, ""),
                new MapRoom(List.of(13, 19), Kind.NORMAL, State.DISCOVERED, ""),
                new MapRoom(List.of(17), Kind.BLOOD, State.DISCOVERED, ""),
                new MapRoom(List.of(21), Kind.UNOPENED, State.UNOPENED, ""),
                new MapRoom(List.of(22), Kind.MINIBOSS, State.WHITE, ""));
        var tiles = new HashMap<Integer, MapRoom>();
        for (var room : rooms) room.tiles().forEach(tile -> tiles.put(tile, room));
        var edges = Map.ofEntries(Map.entry(5, Edge.NORMAL), Map.entry(12, Edge.NORMAL), Map.entry(14, Edge.JOIN),
                Map.entry(16, Edge.FAIRY), Map.entry(19, Edge.WITHER), Map.entry(21, Edge.JOIN), Map.entry(30, Edge.JOIN),
                Map.entry(13, Edge.NORMAL), Map.entry(15, Edge.NORMAL), Map.entry(27, Edge.JOIN), Map.entry(32, Edge.BLOOD),
                Map.entry(31, Edge.NORMAL), Map.entry(33, Edge.NORMAL));
        return render(new MapCard(new MapDecoder(rooms, tiles, edges), new MapLayout(5, 5, 16),
                new MapMarks(List.of(), false, List.of(new Spot(33, 73, "Juniper", DungeonClass.HEALER))),
                new Spot(93, 53, "", null), 16, "↗", new Options(10, false, true, true, true, true, true, true, true, false,
                MapPalette.DEFAULTS), Map.of(7, "Altar"), Map.of(7, new MapSecrets.Count(3, 7)), -1,
                List.of(new TeamJobs.Job("Juniper", DungeonClass.HEALER, "Clearing", Tone.NEUTRAL, 15))));
    }

    /** Beside the Spirit Leap menu: who is where, so the names are on it and nothing else is. */
    MapCard leaping() {
        var o = options;
        return new MapCard(grid, layout, marks, me, own, arrow, new Options(Math.clamp(o.cell, 10, 14), false, true, o.ownArrow,
                o.checks, o.unopened, o.puzzles, false, o.heads, true, o.colors, o.symbols), names, secrets, -1);
    }

    /** The room a teammate is in and how far that is, empty while the map does not say who is where. */
    String where(String player) {
        for (var mate : marks.players()) {
            if (!mate.name().equalsIgnoreCase(player)) continue;
            var room = grid.tiles().get(mate.tile());
            if (own >= 0 && room.tiles().contains(own)) return "Same room";
            String name = RoomDone.name(room, names);
            if (name.isEmpty()) name = switch (room.kind()) {
                case NORMAL, UNOPENED -> "";
                case BLOOD, FAIRY -> room.kind().name().charAt(0) + room.kind().name().substring(1).toLowerCase(Locale.ROOT) + " room";
                default -> room.kind().name().charAt(0) + room.kind().name().substring(1).toLowerCase(Locale.ROOT);
            };
            String far = "";
            for (var spot : marks.spots()) {
                if (me == null || !spot.name().equals(mate.name())) continue;
                double blocks = Math.hypot(spot.x() - me.x(), spot.y() - me.y()) * 32 / layout.pitch();
                far = "~" + Math.max(10, Math.round(blocks / 10) * 10) + " m";
            }
            return name.isEmpty() || far.isEmpty() ? name + far : name + " " + far;
        }
        return "";
    }

    /** The rooms as drawn last. People move all the time, rooms change every few seconds. */
    static final class Sheet {
        private MapCard of;
        private Element rooms, legend;
        private int width, height, teamWidth;
        private List<TeamJobs.Job> jobs;
        private Element team;
        /** Only where they stand changes from one drawing to the next. */
        private final Map<String, Element> faces = new HashMap<>();

        private void lay(MapCard model) {
            if (of != null && model.sameRooms(of)) return;
            of = model;
            faces.clear();
            // Only as large as this floor, so the small ones have no empty edge.
            int columns = model.layout.columns(), lines = model.layout.rows();
            for (int tile : model.grid.tiles().keySet()) {
                columns = Math.max(columns, tile % 6 + 1);
                lines = Math.max(lines, tile / 6 + 1);
            }
            var rows = new ArrayList<Element>();
            for (int y = 0; y < 2 * lines - 1; y++) rows.add(model.line(y, columns));
            rooms = Element.column(0, rows);
            width = columns * (model.options.cell + GAP) - GAP;
            height = lines * (model.options.cell + GAP) - GAP;
            legend = model.options.legend ? model.legend(width) : null;
        }
    }

    private boolean sameRooms(MapCard other) {
        return grid == other.grid && names == other.names && secrets == other.secrets && target == other.target
                && layout.equals(other.layout) && options.equals(other.options);
    }

    static Element render(MapCard model) { return render(model, new Sheet()); }

    static Element render(MapCard model, Sheet sheet) {
        var picture = picture(model, sheet);
        if (picture == Element.EMPTY) return picture;
        // What they do changes far less often than where they stand.
        if (sheet.jobs != model.jobs || sheet.teamWidth != sheet.width) {
            sheet.jobs = model.jobs;
            sheet.teamWidth = sheet.width;
            sheet.team = model.team(sheet.width);
        }
        var team = sheet.team;
        if (sheet.legend == null) return team == null ? Ui.card(picture) : Ui.card(picture, team);
        return team == null ? Ui.card(picture, sheet.legend) : Ui.card(picture, sheet.legend, team);
    }

    /** One small line for each teammate: who, and what they do. Never wider than the map. */
    private Element team(int width) {
        if (jobs.isEmpty()) return null;
        var lines = new ArrayList<Element>();
        for (var job : jobs) {
            String time = TeamJobs.time(job.seconds());
            // Ink of the game's font is at most six wide.
            int room = (int) (width / (6 * TEAM_TEXT)) - time.length() - (time.isEmpty() ? 1 : 2);
            String text = cut(job.text(), room - 4), name = cut(job.name(), room - text.length());
            var row = new ArrayList<Element>();
            row.add(Ui.flat(Span.of(name, tint(job.cls()))).withScale(TEAM_TEXT));
            row.add(new Element.Flex(Ui.flat(Span.of(text, job.tone().text())).withScale(TEAM_TEXT), 1));
            if (!time.isEmpty()) row.add(Ui.flat(Span.of(time, ThemeTokens.TEXT_MUTED)).withScale(TEAM_TEXT));
            lines.add(new Element.Flow(true, row, 3, Align.CENTER));
        }
        // One HUD row, as above.
        return Element.row(0, new Element.Flow(false, lines, 1, Align.STRETCH));
    }

    private static String cut(String text, int letters) {
        return text.length() <= letters ? text : text.substring(0, Math.max(1, letters - 1)) + "…";
    }

    /** Under the map in as many lines as it takes, never wider than the map. */
    private Element legend(int width) {
        var kinds = EnumSet.noneOf(Kind.class);
        for (var room : grid.rooms()) if (visible(room)) kinds.add(room.kind());
        // Plain rooms need no name and an unopened one has its question mark.
        kinds.removeAll(EnumSet.of(Kind.NORMAL, Kind.UNOPENED));
        if (kinds.isEmpty()) return null;
        var lines = new ArrayList<Element>();
        var line = new ArrayList<Element>();
        float used = 0;
        for (var kind : kinds) {
            var name = kind.name().charAt(0) + kind.name().substring(1).toLowerCase(Locale.ROOT);
            if (options.symbols && !MapPalette.symbol(kind).isEmpty()) name = MapPalette.symbol(kind) + " " + name;
            // Ink of the game's font is at most six wide.
            float wide = 5 + name.length() * 6 * KEY_TEXT;
            if (!line.isEmpty() && used + 3 + wide > width) {
                lines.add(Element.row(3, line.toArray(Element[]::new)));
                line.clear();
                used = 0;
            }
            used += wide + 3;
            line.add(Element.row(1, bar(4, 4, options.fill(kind)), Ui.flat(Span.of(name)).withScale(KEY_TEXT)));
        }
        lines.add(Element.row(3, line.toArray(Element[]::new)));
        // One HUD row, as above.
        return Element.row(0, Element.column(1, lines));
    }

    /** The rooms and who is in them, without a card around. */
    static Element picture(MapCard model) { return picture(model, new Sheet()); }

    private static Element picture(MapCard model, Sheet sheet) {
        if (model == null || model.grid.rooms().isEmpty()) return Element.EMPTY;
        sheet.lay(model);
        var layers = new ArrayList<Element>();
        layers.add(sheet.rooms);
        model.people(layers, sheet);
        Element map = new Element.Stack(layers, Anchor.TOP_LEFT);
        if (model.options.ownArrow && model.me != null && !model.arrow.isEmpty()) {
            map = Pointers.you(map, sheet.width, sheet.height, model.at(model.me.x(), model.layout.x()),
                    model.at(model.me.y(), model.layout.y()), Pointers.degrees(model.arrow));
        }
        // Keep all grid lines in one HUD row when a look folds vertical flows.
        return Element.row(0, map);
    }

    private boolean visible(MapRoom room) {
        return room != null && (room.discovered() || options.unopened);
    }

    private static Element bar(int w, int h, ColorRef color) {
        return color == MapPalette.EMPTY ? new Element.Spacer(w, h) : new Element.Bar(1, w, h, color, color);
    }

    /** From a pixel of the Magical Map to ours: rooms scale, the gaps between them stay. */
    private float at(double pixel, int origin) {
        double from = pixel - origin;
        int square = (int) Math.floor(from / layout.pitch());
        double in = from - square * layout.pitch();
        return (float) (square * (options.cell + GAP)
                + (in < layout.size() ? in / layout.size() * options.cell : options.cell + in - layout.size()));
    }

    private void people(List<Element> layers, Sheet sheet) {
        int width = sheet.width, height = sheet.height;
        int size = Math.max(4, Math.round(options.cell * .5f)) + 2;
        if (options.players) {
            for (var mate : marks.spots()) {
                String who = mate.cls() == null ? mate.name() : mate.cls().letter + " " + mate.name();
                var face = sheet.faces.get(who);
                if (face == null) sheet.faces.put(who, face = face(mate, size));
                layers.add(put(face, at(mate.x(), layout.x()) - size / 2f, at(mate.y(), layout.y()) - size / 2f,
                        width - size, height - size));
            }
        }
        if (!options.players || !options.teamNames) return;
        for (var mate : marks.spots()) {
            if (mate.name().isEmpty()) continue;
            // Ink of the game's font is at most six wide.
            float wide = mate.name().length() * 6 * NAME + 2, tall = 9 * NAME + 1;
            float under = at(mate.y(), layout.y()) + size / 2f;
            if (under + tall > height) under -= size + tall;
            var name = new Element.Box(Ui.flat(Span.of(mate.name(), tint(mate.cls()))).withScale(NAME),
                    BoxStyle.NONE.withBackground(ColorRef.argb(0xB0080C14)).withPadding(Insets.symmetric(1, .5f)));
            layers.add(put(name, at(mate.x(), layout.x()) - wide / 2, under, width - wide, height - tall));
        }
    }

    static ColorRef tint(DungeonClass cls) {
        return cls == null ? Tone.NEUTRAL.text() : ColorRef.rgb(cls.tint & 0xffffff);
    }

    private static Element put(Element what, float x, float y, float maxX, float maxY) {
        return new Element.Box(what, BoxStyle.NONE.withPadding(
                new Insets(Math.max(0, Math.min(x, maxX)), Math.max(0, Math.min(y, maxY)), 0, 0)));
    }

    private static Element middle(int size, Element what) {
        return new Element.Stack(List.of(new Element.Spacer(size, size), what), Anchor.CENTER);
    }

    /** The class letter lies under the face, which needs a skin that the game knows. */
    private Element face(Spot mate, int size) {
        if (mate.name().isEmpty()) return middle(size, Ui.flat(Span.of("•")));
        String letter = mate.cls() == null ? "•" : mate.cls().letter;
        float scale = Math.min(.85f, options.cell / 15f);
        if (!options.heads) return middle(size, Ui.flat(Span.of(letter, Tone.NEUTRAL.text())).withScale(Math.min(1, options.cell / 10f)));
        var frame = new Element.Box(new Element.Spacer(size, size), BoxStyle.NONE.withBackground(tint(mate.cls())).withRadius(1));
        return new Element.Stack(List.of(frame, Ui.flat(Span.of(letter, MapPalette.INK)).withShadow(TextShadow.NONE).withScale(scale),
                new Element.ItemIcon("player:" + mate.name(), size - 2)), Anchor.CENTER);
    }

    private Element line(int y, int columns) {
        int size = options.cell, gap = GAP;
        int height = y % 2 == 0 ? size : gap;
        var row = new ArrayList<Element>();
        ColorRef run = null;
        int length = 0;
        for (int x = 0; x < 2 * columns - 1; x++) {
            int tile = y / 2 * 6 + x / 2;
            int width = x % 2 == 0 ? size : gap;
            var room = grid.tiles().get(tile);
            ColorRef color = MapPalette.EMPTY;
            Element overlay = null;
            if (visible(room)) {
                var fill = options.fill(room.kind());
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
                    else if (edge != null) {
                        var next = grid.tiles().get(tile + (down ? 6 : 1));
                        // With a visited room on both sides it is open, whatever the item still shows.
                        if (edge == Edge.WITHER && room.discovered() && next.discovered()) edge = Edge.NORMAL;
                        if (visible(next)) overlay = bar(down ? 3 : gap, down ? gap : 3,
                                edge == Edge.FAIRY ? options.fill(Kind.FAIRY) : MapPalette.door(edge));
                    }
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
        if (options.symbols && tile == room.first() && !MapPalette.symbol(room.kind()).isEmpty()) {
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
        String word = room.discovered() ? word(tile, room) : "";
        if (spans.isEmpty() && word.isEmpty()) return null;
        float scale = Math.min(0.85f, options.cell / (10f * Math.max(1, spans.size())));
        var symbols = Ui.flat(spans.toArray(Span[]::new)).withScale(scale);
        if (word.isEmpty()) return symbols;
        return Element.column(0, symbols.withScale(Math.min(scale, options.cell / 20f)),
                Ui.flat(Span.of(word)).withScale(options.cell / (float) Math.max(20, word.length() * 7)));
    }

    /** The name on a room's first square and its secrets on the last. A room of one square says what is left to do. */
    private String word(int tile, MapRoom room) {
        var count = options.secrets && room.state() != State.GREEN ? secrets.get(room.first()) : null;
        if (count != null && count.total() > 0 && tile == room.tiles().getLast()) return count.text();
        if (tile != room.first()) return "";
        String label = options.puzzles && room.kind() == Kind.PUZZLE ? room.puzzle() : "";
        for (int part : room.tiles()) if (label.isEmpty()) label = names.getOrDefault(part, "");
        return label.split(" ", 2)[0];
    }
}
