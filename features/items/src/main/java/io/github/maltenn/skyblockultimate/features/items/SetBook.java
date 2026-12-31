package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** One profile. A page locates a set but never determines its number. */
final class SetBook {
    enum Kind { ARMOR, EQUIPMENT, LOADOUTS }
    enum State { EQUIPPED, READY, EMPTY, LOCKED, UNUSED }
    private static final List<Integer> ICON_SLOTS = List.of(14, 15, 16, 23, 24, 25, 32, 33, 34, 41, 42, 43);
    record SetInfo(int number, State state, String label, Optional<String> iconId, int page) {
        SetInfo {
            label = shorten(label);
        }

        SetInfo withState(State next) {
            return new SetInfo(number, next, label, iconId, page);
        }
    }
    record Change(Kind kind, OptionalInt previousEquipped, OptionalInt nowEquipped) {
        boolean changed() {
            return previousEquipped.isPresent() && nowEquipped.isPresent() && !previousEquipped.equals(nowEquipped);
        }
    }

    private static final class Sets {
        final Map<Integer, SetInfo> entries = new TreeMap<>();
        final Set<Integer> favourites = new TreeSet<>();
        int pages;
    }

    private final Map<Kind, Sets> kinds = new EnumMap<>(Kind.class);
    // Keep the pet separately because a long helmet can truncate it in the display label.
    private final Map<Integer, String> pets = new TreeMap<>();
    // A confirmation before profile identification must not erase details from the saved book.
    private final Set<Integer> numberOnly = new TreeSet<>();
    private boolean modified;

    boolean modified() {
        return modified;
    }

    SetBook() {
        for (Kind kind : Kind.values()) kinds.put(kind, new Sets());
    }

    Map<Integer, SetInfo> known(Kind kind) {
        return Collections.unmodifiableMap(kinds.get(kind).entries);
    }

    OptionalInt equipped(Kind kind) {
        return known(kind).values().stream().filter(info -> info.state() == State.EQUIPPED)
                .mapToInt(SetInfo::number).findFirst();
    }

    OptionalInt pageOf(Kind kind, int number) {
        var info = known(kind).get(number);
        return info == null ? OptionalInt.empty() : OptionalInt.of(info.page());
    }

    int pages(Kind kind) {
        return kinds.get(kind).pages;
    }

    Optional<String> pet(int number) {
        return Optional.ofNullable(pets.get(number));
    }

    boolean favourite(Kind kind, int number) {
        return kinds.get(kind).favourites.contains(number);
    }

    void favourites(Kind kind, String input) {
        var numbers = kinds.get(kind).favourites;
        numbers.clear();
        for (String token : input.split(",")) {
            int number = positive(token.strip());
            if (number > 0) numbers.add(number);
        }
    }

    private static int positive(String text) {
        try {
            return Math.max(0, Integer.parseInt(text));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    static int page(Menu menu) {
        return Math.max(1, positive(menu.titleDetail().orElse("").split("/", 2)[0]));
    }

    static int pages(Menu menu) {
        String[] detail = menu.titleDetail().orElse("").split("/", 2);
        int total = detail.length == 2 ? positive(detail[1]) : 0;
        return total >= page(menu) && total <= 99 ? total : 0;
    }

    Change read(Kind kind, Menu menu) {
        modified = false;
        var before = equipped(kind);
        var sets = kinds.get(kind);
        int page = page(menu);
        int total = pages(menu);
        for (MenuItem item : menu.items()) {
            SetInfo info = parse(kind, menu, item, page);
            if (info == null) continue;
            if (total > 0 && sets.pages != total) {
                sets.pages = total;
                modified = true;
            }
            if (kind == Kind.LOADOUTS) numberOnly.remove(info.number());
            put(kind, info, kind == Kind.LOADOUTS ? petName(item) : "");
        }
        return new Change(kind, before, equipped(kind));
    }

    /** Apply readings that arrived before the profile ID, preserving unseen pages on disk. */
    void merge(SetBook pending) {
        for (Kind kind : Kind.values()) {
            if (pending.pages(kind) > 0) kinds.get(kind).pages = pending.pages(kind);
            for (var info : pending.known(kind).values()) {
                if (kind == Kind.LOADOUTS && pending.numberOnly.contains(info.number())) {
                    if (info.state() == State.EQUIPPED) equipLoadout(info.number());
                    else if (!known(kind).containsKey(info.number())) put(kind, info, "");
                } else {
                    put(kind, info, pending.pet(info.number()).orElse(""));
                }
            }
        }
    }

    boolean lastLoadout(int number) {
        var info = kinds.get(Kind.LOADOUTS).entries.get(number);
        return info != null && info.state() == State.EQUIPPED;
    }

    Change equipLoadout(int number) {
        modified = false;
        var before = equipped(Kind.LOADOUTS);
        var info = known(Kind.LOADOUTS).get(number);
        if (info == null || info.state() == State.LOCKED || info.state() == State.UNUSED) {
            // Chat can arrive before the first menu. Only the number is evidence about its contents.
            numberOnly.add(number);
            info = new SetInfo(number, State.EQUIPPED, "", Optional.empty(), (number - 1) / ICON_SLOTS.size() + 1);
        }
        put(Kind.LOADOUTS, info.withState(State.EQUIPPED), numberOnly.contains(number) ? "" : pet(number).orElse(""));
        return new Change(Kind.LOADOUTS, before, OptionalInt.of(number));
    }

    private void put(Kind kind, SetInfo info, String pet) {
        var entries = kinds.get(kind).entries;
        if (kind == Kind.LOADOUTS && info.state() == State.READY && lastLoadout(info.number())) {
            info = info.withState(State.EQUIPPED);
        }
        if (info.equals(entries.get(info.number()))
                && (kind != Kind.LOADOUTS || pet(info.number()).orElse("").equals(shorten(pet)))) return;
        modified = true;
        if (info.state() == State.EQUIPPED) {
            entries.replaceAll((n, old) -> old.state() == State.EQUIPPED ? old.withState(State.READY) : old);
        }
        entries.put(info.number(), info);
        if (kind == Kind.LOADOUTS) {
            if (pet.isEmpty()) pets.remove(info.number());
            else pets.put(info.number(), shorten(pet));
        }
    }

    static SetInfo parse(Kind kind, Menu menu, MenuItem item, int page) {
        return parse(kind, menu, item, page, true);
    }

    /** @param full false for the number and state alone: a slot mark needs no more, and is asked for every slot */
    static SetInfo parse(Kind kind, Menu menu, MenuItem item, int page, boolean full) {
        if (kind == Kind.LOADOUTS) {
            String name = item.name().strip();
            var match = LoadoutPatterns.LOCKED.compiled().matcher(name);
            State state;
            int number;
            if (match.matches()) {
                state = State.LOCKED;
                number = positive(match.group("number"));
            } else {
                match = LoadoutPatterns.ICON.compiled().matcher(name);
                boolean hinted = has(item, LoadoutPatterns.EQUIP) || has(item, LoadoutPatterns.EDIT)
                        || has(item, LoadoutPatterns.UNUSED);
                if (match.matches()) {
                    number = positive(match.group("number"));
                } else {
                    // A renamed loadout shows its own name ("Rename Loadout" in the edit menu). SkyHanni, Skyblocker
                    // and Odin locate icons by slot (14-16, 23-25, 32-34, 41-43, twelve a page), so do the same.
                    int index = ICON_SLOTS.indexOf(item.slot());
                    if (index < 0 || !hinted) return null;
                    number = (page - 1) * ICON_SLOTS.size() + index + 1;
                }
                // SkyHanni LoadoutApi fallback only. In 0.28 even the last equipped icon offers equip.
                if (has(item, LoadoutPatterns.UNUSED)) state = State.UNUSED;
                else if (!has(item, LoadoutPatterns.EQUIP) && hinted) state = State.EQUIPPED;
                else state = State.READY;
            }
            if (!full) return new SetInfo(number, state, "", Optional.empty(), page);
            String helmet = field(item, "Helmet");
            String pet = petName(item);
            String label = helmet.isEmpty() ? pet : pet.isEmpty() ? helmet : helmet + " · " + pet;
            return new SetInfo(number, state, label, item.skyblockId(), page);
        }

        var match = LoadoutPatterns.SELECTOR.compiled().matcher(item.name().strip());
        if (!match.matches()) return null;
        State state = switch (match.group("state").strip()) {
            case "Equipped" -> State.EQUIPPED;
            case "Ready" -> State.READY;
            case "Empty" -> State.EMPTY;
            case "Locked" -> State.LOCKED;
            // Only "Equipped" is seen in a reference; the others follow the button dye like SkyHanni and
            // Skyblocker (lime equipped, gray ready, red locked).
            default -> switch (item.itemId()) {
                case "minecraft:lime_dye" -> State.EQUIPPED;
                case "minecraft:red_dye" -> State.LOCKED;
                case "minecraft:gray_dye" -> State.READY;
                default -> pane(item) ? State.EMPTY : State.READY;
            };
        };
        int number = positive(match.group("number"));
        if (full && (state == State.READY || state == State.EQUIPPED)) {
            for (int offset = 36; offset > 0; offset -= 9) {
                var piece = menu.item(item.slot() - offset).filter(i -> !pane(i) && !i.name().isBlank());
                if (piece.isPresent()) {
                    return new SetInfo(number, state, piece.get().name(), piece.get().skyblockId(), page);
                }
            }
        }
        return new SetInfo(number, state, "", Optional.empty(), page);
    }

    private static boolean pane(MenuItem item) {
        return item.itemId().endsWith("_pane");
    }

    private static boolean has(MenuItem item, TextPattern pattern) {
        var matcher = pattern.compiled().matcher("");
        for (String line : item.lore()) {
            if (matcher.reset(line.strip()).matches()) return true;
        }
        return false;
    }

    private static String field(MenuItem item, String key) {
        for (String line : item.lore()) {
            // The field is part of the line, so most lines need no pattern.
            if (!line.contains(key)) continue;
            var label = ItemPatterns.LABEL.compiled().matcher(line.strip());
            if (!label.matches() || !key.equals(label.group("field"))) continue;
            String value = label.group("value").strip();
            return value.equals("None") || value.equals("Empty") ? "" : value;
        }
        return "";
    }

    private static String petName(MenuItem item) {
        String pet = field(item, "Pet");
        var match = WikiTitles.PET.compiled().matcher(pet);
        return match.matches() ? match.group("pet") : pet;
    }

    /** Room for a whole piece with its reforge, stars and pet: the panel leaves the stars out and wraps the rest. */
    private static final int LABEL = 64;

    static String shorten(String text) {
        return text.codePointCount(0, text.length()) <= LABEL ? text : text.substring(0, text.offsetByCodePoints(0, LABEL - 1)) + "…";
    }

    // v1;KIND,pages,favourite:favourite;number,state,page,label,icon,pet;... (text is URL-escaped).
    String save() {
        StringBuilder out = new StringBuilder("v1");
        for (Kind kind : Kind.values()) {
            var sets = kinds.get(kind);
            out.append(';').append(kind).append(',').append(sets.pages).append(',')
                    .append(sets.favourites.stream().map(String::valueOf).collect(Collectors.joining(":")));
            for (var info : sets.entries.values()) {
                out.append(';').append(info.number()).append(',').append(info.state()).append(',').append(info.page())
                        .append(',').append(encode(info.label())).append(',').append(encode(info.iconId().orElse("")))
                        .append(',').append(kind == Kind.LOADOUTS ? encode(pet(info.number()).orElse("")) : "");
            }
        }
        return out.toString();
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static String decode(String text) {
        return URLDecoder.decode(text, StandardCharsets.UTF_8);
    }

    static SetBook load(String text) {
        SetBook book = new SetBook();
        if (text == null || !text.startsWith("v1;")) return book;
        Kind kind = null;
        int headers = 0;
        try {
            for (String row : text.substring(3).split(";", -1)) {
                String[] parts = row.split(",", -1);
                if (parts.length == 3) {
                    kind = Kind.valueOf(parts[0]);
                    if (kind.ordinal() != headers++) return new SetBook();
                    int pages = Integer.parseInt(parts[1]);
                    if (pages < 0 || pages > 99) return new SetBook();
                    book.kinds.get(kind).pages = pages;
                    book.favourites(kind, parts[2].replace(':', ','));
                } else if (parts.length == 6 && kind != null) {
                    int number = positive(parts[0]);
                    int page = positive(parts[2]);
                    if (number == 0 || page == 0) return new SetBook();
                    book.put(kind, new SetInfo(number, State.valueOf(parts[1]), decode(parts[3]),
                            Optional.of(decode(parts[4])).filter(s -> !s.isEmpty()), page), decode(parts[5]));
                } else return new SetBook();
            }
            book.modified = false;
            return headers == Kind.values().length ? book : new SetBook();
        } catch (IllegalArgumentException ignored) {
            return new SetBook();
        }
    }
}
