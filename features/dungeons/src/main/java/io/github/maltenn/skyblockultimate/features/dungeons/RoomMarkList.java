package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** One room's marks for the editor: a heading per pack, then the secrets found here. */
final class RoomMarkList implements EditList {
    private static final String FOUND = "Found", ANY = "any";
    private static final List<Option> SHAPES = List.of(new Option("edges", "Edges"), new Option("box", "Box"),
            new Option("flat", "Flat"), new Option("name", "Name"));
    private static final List<Option> SIZES = List.of(new Option("small", "Small"), new Option("normal", "Normal"),
            new Option("large", "Large"));
    private static final List<Option> KINDS = RoomMark.KINDS.stream().map(k -> new Option(k, RoomMark.kindName(k))).toList();
    private final RoomMarkBook book;
    private final String room;
    private final Runnable save;
    private final BooleanSupplier secrets, live;
    private final Consumer<Boolean> showSecrets;

    /** @param live false once the feature stopped, after which nothing may be changed any more */
    RoomMarkList(RoomMarkBook book, String room, Runnable save, BooleanSupplier secrets,
                 Consumer<Boolean> showSecrets, BooleanSupplier live) {
        this.book = book;
        this.room = room;
        this.save = save;
        this.secrets = secrets;
        this.showSecrets = showSecrets;
        this.live = live;
    }

    private static Option phase(String phase) { return new Option(phase, RoomMark.phaseName(phase)); }

    private static List<Option> choices(Option any, Stream<Option> others) { return Stream.concat(Stream.of(any), others).toList(); }

    @Override public String title() { return room; }
    @Override public String hint() { return "Look at a block and type /sbu room add <name>"; }

    private static String id(RoomMark m) {
        return (m.learned() ? m.kind() : m.waiting() ? "waiting" : "placed") + " " + m.x() + " " + m.y() + " " + m.z();
    }

    @Override public List<Entry> entries() {
        return book.inRoom(room).stream().sorted(Comparator.comparing(RoomMark::learned).thenComparing(RoomMark::pack,
                String.CASE_INSENSITIVE_ORDER).thenComparing(RoomMark::pack)).map(this::entry).toList();
    }

    private Entry entry(RoomMark m) {
        String kind = RoomMark.kindName(m.kind()), at = m.waiting() ? "Shows once you enter the room" : m.x() + " " + m.y() + " " + m.z();
        int argb = m.look().rgb() < 0 ? RoomMarkLook.kindColor(m.kind()) : 0xff000000 | m.look().rgb();
        if (m.learned()) return new Entry(id(m), kind, m.hits() == 1 ? "Found once" : "Found " + m.hits() + " times",
                FOUND, secrets.getAsBoolean(), argb, List.of());
        var packs = new TreeSet<>(book.packs().keySet());
        packs.add(book.current());
        packs.add(m.pack());
        var fields = new ArrayList<>(List.of(
                new Field("label", "Name", Type.TEXT, m.label()),
                new Field("kind", "Kind", Type.CHOICE, m.kind(), KINDS),
                new Field("shape", "Marker", Type.CHOICE, m.look().shape().isEmpty() ? m.warp() ? "flat" : "edges" : m.look().shape(), SHAPES),
                new Field("size", "Size", Type.CHOICE, m.look().size().isEmpty() ? m.warp() ? "small" : "normal" : m.look().size(), SIZES),
                new Field("color", "Color", Type.COLOR, m.look().hex()),
                new Field("pack", "Pack", Type.CHOICE, m.pack(), packs.stream().map(p -> new Option(p, p)).toList())));
        if (BossRoom.is(room)) {
            var phases = BossRoom.phases(room);
            if (!phases.isEmpty()) fields.add(new Field("phase", "Phase", Type.CHOICE, m.phase().isEmpty() ? ANY : m.phase(),
                    choices(new Option(ANY, "Whole fight"), phases.stream().map(RoomMarkList::phase))));
            fields.add(new Field("class", "Class", Type.CHOICE, m.cls().isEmpty() ? ANY : m.cls(),
                    choices(new Option(ANY, "Everyone"), Arrays.stream(DungeonClass.values()).map(c -> new Option(c.id, c.display)))));
        }
        return new Entry(id(m), m.label().isEmpty() ? kind : m.label(), m.limited() ? m.when() + " · " + at : at, m.pack(),
                book.shown(m), argb, fields);
    }

    private Optional<RoomMark> find(String id) {
        return book.inRoom(room).stream().filter(m -> id(m).equals(id)).findFirst();
    }

    @Override public void set(String id, String field, String value) {
        var old = find(id).filter(m -> live.getAsBoolean() && !m.learned()).orElse(null);
        if (old == null) return;
        var look = old.look();
        var next = switch (field) {
            case "label" -> old.labelled(value);
            case "kind" -> old.as(value);
            case "shape" -> old.looking(new RoomMarkLook(look.rgb(), value, look.size()));
            case "size" -> old.looking(new RoomMarkLook(look.rgb(), look.shape(), value));
            case "color" -> old.looking(new RoomMarkLook(RoomMarkLook.color(value), look.shape(), look.size()));
            case "pack" -> old.in(value);
            case "phase" -> old.during(value.equals(ANY) ? "" : value);
            case "class" -> old.by(value.equals(ANY) ? "" : value);
            default -> old;
        };
        if (!next.equals(old) && book.replace(old, next)) save.run();
    }

    @Override public void remove(String id) {
        if (!live.getAsBoolean()) return;
        find(id).ifPresent(m -> {
            book.remove(m);
            save.run();
        });
    }

    @Override public void show(String group, boolean shown) {
        if (!live.getAsBoolean()) return;
        if (group.equals(FOUND) && !book.packs().containsKey(FOUND)) {
            showSecrets.accept(shown);
            return;
        }
        book.show(group, shown);
        save.run();
    }
}
