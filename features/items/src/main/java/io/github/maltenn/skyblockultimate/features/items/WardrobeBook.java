package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.features.items.SetBook.Kind;
import io.github.maltenn.skyblockultimate.features.items.SetBook.State;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;

/** One profile. Only the currently observed columns can receive item details. */
final class WardrobeBook {
    // SkyHanni AbstractWardrobeApi and live Armor Sets, 2026-12-17. Navigation starts at 45.
    static final int WIDTH = 9, SELECTORS = 36, NAV = 45;
    private static final int SAVE_LIMIT = 54;
    private final Map<Kind, TreeMap<Integer, StoredSet>> sets = new EnumMap<>(Kind.class);
    private final Map<Integer, Integer> columns = new HashMap<>();
    /** When each page was last read. A page saved by an earlier version has no time. */
    private final Map<Kind, TreeMap<Integer, Long>> seen = new EnumMap<>(Kind.class);

    /** Saved among the stats: an older version reads past it, and a book from one has no colors until the next look. */
    private static final String COLOR = "#color";

    /** @param color as {@link PieceColor} writes it */
    record Piece(String skyblockId, Optional<String> uuid, String name, Optional<Rarity> rarity,
                 OptionalDouble value, Map<String, Double> stats, int color) {
        Piece(String skyblockId, Optional<String> uuid, String name, Optional<Rarity> rarity, OptionalDouble value,
                Map<String, Double> stats) {
            this(skyblockId, uuid, name, rarity, value, stats, PieceColor.NONE);
        }

        static final Piece EMPTY = new Piece("", Optional.empty(), "", Optional.empty(), OptionalDouble.empty(), Map.of());
        boolean empty() { return skyblockId.isEmpty(); }
    }

    record StoredSet(int number, int page, State state, List<Piece> pieces) {
        String label() {
            return pieces.stream().filter(p -> !p.empty()).map(Piece::name).findFirst().map(SetBook::shorten).orElse("");
        }

        boolean usable() {
            return state != State.LOCKED && pieces.stream().anyMatch(p -> !p.empty());
        }

        double total() {
            return pieces.stream().mapToDouble(p -> p.value().orElse(0)).sum();
        }

        boolean complete() {
            return pieces.stream().allMatch(p -> p.value().isPresent());
        }
    }

    Collection<StoredSet> known(Kind kind) {
        return sets.computeIfAbsent(kind, ignored -> new TreeMap<>()).values();
    }

    StoredSet column(Kind kind, int column) {
        Integer number = columns.get(column);
        return number == null ? null : sets.get(kind).get(number);
    }

    Optional<StoredSet> equipped(Kind kind) {
        return known(kind).stream().filter(s -> s.state() == State.EQUIPPED).findFirst();
    }

    private void put(Kind kind, StoredSet set) {
        var entries = sets.computeIfAbsent(kind, ignored -> new TreeMap<>());
        if (set.state() == State.EQUIPPED) {
            entries.replaceAll((n, old) -> old.state() == State.EQUIPPED && n != set.number()
                    ? new StoredSet(n, old.page(), State.READY, old.pieces()) : old);
        }
        entries.put(set.number(), set);
    }

    void merge(WardrobeBook pending) {
        pending.sets.forEach((kind, entries) -> entries.values().forEach(set -> put(kind, set)));
        columns.putAll(pending.columns);
        pending.seen.forEach((kind, pages) -> pages.forEach((page, millis) -> seen(kind, page, millis)));
    }

    void seen(Kind kind, int page, long millis) {
        seen.computeIfAbsent(kind, ignored -> new TreeMap<>()).put(page, millis);
    }

    /** Epoch milliseconds, -1 when nobody noted it. */
    long seenMillis(Kind kind, int page) {
        return seen.getOrDefault(kind, new TreeMap<>()).getOrDefault(page, -1L);
    }

    String saveSeen() {
        var out = new StringBuilder();
        seen.forEach((kind, pages) -> pages.forEach((page, millis) ->
                out.append(kind).append(',').append(page).append(',').append(millis).append(';')));
        return out.toString();
    }

    void loadSeen(String text) {
        for (String row : text.split(";")) {
            String[] fields = row.split(",");
            if (fields.length != 3) continue;
            try {
                seen(Kind.valueOf(fields[0]), Integer.parseInt(fields[1]), Long.parseLong(fields[2]));
            } catch (IllegalArgumentException damaged) {
                // Its age stays unknown.
            }
        }
    }

    void read(Kind kind, Menu menu, MenuContents contents, int page, Function<SkyblockItem, OptionalDouble> valuer) {
        columns.clear();
        for (int col = 0; col < WIDTH; col++) {
            var selector = menu.item(SELECTORS + col).orElse(null);
            if (selector == null) continue;
            var info = SetBook.parse(kind, menu, selector, page);
            if (info == null) continue;
            columns.put(col, info.number());
            List<Piece> pieces = new ArrayList<>();
            for (int slot = col; slot < SELECTORS; slot += WIDTH) {
                var item = menu.item(slot).orElse(null);
                if (item == null || item.skyblockId().isEmpty() || item.itemId().endsWith("_pane")
                        || info.state() == State.LOCKED || info.state() == State.EMPTY) {
                    pieces.add(Piece.EMPTY);
                } else {
                    pieces.add(new Piece(item.skyblockId().orElseThrow(), Optional.empty(), item.name(),
                            Optional.empty(), OptionalDouble.empty(), WardrobeStats.parse(item.lore())));
                }
            }
            State state = info.state() == State.READY && pieces.stream().allMatch(Piece::empty)
                    ? State.EMPTY : info.state();
            put(kind, new StoredSet(info.number(), page, state, List.copyOf(pieces)));
        }
        if (!contents.items().isEmpty()) enrich(kind, menu, contents, valuer);
    }

    // MenuChanged has plain slots. Only MenuPanels supplies the parallel list with UUIDs and upgrades.
    void enrich(Kind kind, Menu menu, MenuContents contents, Function<SkyblockItem, OptionalDouble> valuer) {
        var items = contents.items().iterator();
        Map<Integer, SkyblockItem> paired = new HashMap<>();
        for (var slot : menu.items()) {
            if (slot.skyblockId().isEmpty() || !items.hasNext()) continue;
            var item = items.next();
            if (slot.skyblockId().get().equals(item.id())) paired.put(slot.slot(), item);
        }
        for (int col : columns.keySet()) {
            var set = column(kind, col);
            List<Piece> pieces = new ArrayList<>();
            for (var piece : set.pieces()) {
                var item = paired.get(col + WIDTH * pieces.size());
                if (piece.empty()) pieces.add(piece);
                else pieces.add(new Piece(piece.skyblockId(), item == null ? Optional.empty() : item.uuid(),
                        piece.name(), item == null ? Optional.empty() : item.rarity(),
                        item == null ? OptionalDouble.empty() : valuer.apply(item), piece.stats(),
                        item == null ? PieceColor.NONE : PieceColor.of(item)));
            }
            put(kind, new StoredSet(set.number(), set.page(), set.state(), List.copyOf(pieces)));
        }
    }

    private static String escape(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }

    String save() {
        var out = new StringBuilder("w1;");
        int count = 0;
        for (var kind : sets.keySet()) {
            for (var set : known(kind)) {
                if (++count > SAVE_LIMIT) return out.toString();
                out.append(kind).append(',').append(set.number()).append(',').append(set.page()).append(',').append(set.state());
                for (var piece : set.pieces()) {
                    out.append('|');
                    if (piece.empty()) continue;
                    out.append(escape(piece.skyblockId())).append(',').append(escape(piece.uuid().orElse("")))
                            .append(',').append(escape(piece.name())).append(',').append(piece.rarity().map(Enum::name).orElse(""))
                            .append(',').append(piece.value().isPresent() ? piece.value().getAsDouble() : "");
                    if (piece.color() != PieceColor.NONE) out.append(',').append(escape(COLOR)).append(',').append((double) piece.color());
                    new TreeMap<>(piece.stats()).forEach((key, value) -> out.append(',').append(escape(key)).append(',').append(value));
                }
                out.append(';');
            }
        }
        return out.toString();
    }

    static WardrobeBook load(String input) {
        var book = new WardrobeBook();
        if (!input.startsWith("w1;")) return book;
        String[] rows = input.substring(3).split(";", SAVE_LIMIT + 1);
        for (int index = 0; index < Math.min(rows.length, SAVE_LIMIT); index++) {
            String row = rows[index];
            String[] parts = row.split("[|]", -1);
            if (parts.length != 5) continue;
            try {
                String[] fields = parts[0].split(",");
                Kind kind = Kind.valueOf(fields[0]);
                int number = Integer.parseInt(fields[1]), page = Integer.parseInt(fields[2]);
                if (kind == Kind.LOADOUTS || number <= 0 || page <= 0) continue;
                List<Piece> pieces = new ArrayList<>();
                for (int i = 1; i <= 4; i++) pieces.add(piece(parts[i]));
                book.put(kind, new StoredSet(number, page, State.valueOf(fields[3]), List.copyOf(pieces)));
            } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
                // A damaged row must not discard other pages.
            }
        }
        return book;
    }

    private static Piece piece(String encoded) {
        if (encoded.isEmpty()) return Piece.EMPTY;
        String[] fields = encoded.split(",", -1);
        Map<String, Double> stats = new TreeMap<>();
        for (int i = 5; i < fields.length; i += 2) stats.put(decode(fields[i]), Double.parseDouble(fields[i + 1]));
        Double color = stats.remove(COLOR);
        return new Piece(decode(fields[0]), Optional.of(decode(fields[1])).filter(s -> !s.isEmpty()), decode(fields[2]),
                fields[3].isEmpty() ? Optional.empty() : Optional.of(Rarity.valueOf(fields[3])),
                fields[4].isEmpty() ? OptionalDouble.empty() : OptionalDouble.of(Double.parseDouble(fields[4])), Map.copyOf(stats),
                color == null ? PieceColor.NONE : color.intValue());
    }
}
