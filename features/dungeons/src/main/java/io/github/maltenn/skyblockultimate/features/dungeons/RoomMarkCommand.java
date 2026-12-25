package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class RoomMarkCommand implements ModCommands.Command {
    private static final List<String> WORDS = List.of("add", "warp", "set", "edit", "remove", "pack", "clear mine", "clear mine all",
            "clear learned", "clear learned all", "clear imported", "clear imported all",
            "copy", "copy all", "import", "import confirm", "import cancel", "route", "route copy", "route copy all", "route import",
            "route import confirm", "route import cancel", "route remove", "route remove all");
    private static final List<String> PACK_WORDS = List.of("use", "move", "on", "off", "copy", "remove");
    private static final List<String> LOOKS = Stream.of(RoomMarkLook.COLORS.keySet().stream(), RoomMarkLook.SHAPES.stream(),
            RoomMarkLook.SIZES.stream(), Stream.of("note", RoomMark.WARP, "chest", "essence", "lever", "item", "bat", "plain"))
            .flatMap(s -> s).toList();
    /** For marks in a boss room, next to its phases and the classes. */
    private static final String ALWAYS = "always", EVERYONE = "everyone";
    private static final double WARP_REACH = 48;
    private final RoomMarkBook book;
    private final Supplier<RoomInfo> current;
    private final Supplier<BossRoom.Place> boss;
    private final Predicate<RoomMark> now;
    private final PlayerPosition player;
    private final ClipboardText clipboard;
    private final InstantSource time;
    private final Runnable save;
    private final ListEditor editor;
    private final Function<String, EditList> list;
    private final RoomRoutes routes;
    private List<RoomMark> preview;
    private long expires, repeatUntil;
    private String repeat;

    /** @param now whether a mark belongs to this moment of a boss fight, true in every other room */
    RoomMarkCommand(RoomMarkBook book, Supplier<RoomInfo> current, Supplier<BossRoom.Place> boss, Predicate<RoomMark> now, PlayerPosition player, ClipboardText clipboard,
                    InstantSource time, Runnable save, ListEditor editor, Function<String, EditList> list, RoomRoutes routes) {
        this.book = book;
        this.current = current;
        this.boss = boss;
        this.now = now;
        this.player = player;
        this.clipboard = clipboard;
        this.time = time;
        this.save = save;
        this.editor = editor;
        this.list = list;
        this.routes = routes;
    }

    @Override public List<String> suggest(String typed) {
        String lower = typed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("set ")) {
            String before = typed.substring(0, typed.lastIndexOf(' ') + 1);
            var used = List.of(before.strip().toLowerCase(Locale.ROOT).split(" "));
            return Stream.concat(LOOKS.stream(), limits().stream()).filter(w -> !used.contains(w)).map(w -> before + w).toList();
        }
        if (lower.startsWith("pack ")) return PACK_WORDS.stream().flatMap(w -> Stream.concat(Stream.of("pack " + w),
                book.packs().keySet().stream().map(p -> "pack " + w + " " + p))).toList();
        if (lower.startsWith("edit ")) return book.all().stream().map(m -> "edit " + m.room()).distinct().sorted().toList();
        return WORDS;
    }

    private List<String> limits() {
        var place = boss.get();
        if (place == null) return List.of();
        var words = new ArrayList<>(BossRoom.phases(place.room()));
        for (var cls : DungeonClass.values()) words.add(cls.id);
        words.addAll(List.of(ALWAYS, EVERYONE));
        return words;
    }

    @Override public String run(String input) {
        if (input.equals("import")) preview = null;
        String word = input.split(" ", 2)[0], rest = input.substring(word.length()).strip();
        switch (word) {
            case "pack" -> {
                return pack(rest);
            }
            case "route" -> {
                return routes.run(rest);
            }
            case "edit" -> {
                return edit(rest);
            }
            case "import" -> {
                return imported(rest);
            }
            case "" -> {
                var room = room();
                var here = book.inRoom(room.name());
                if (boss.get() != null) return room.name() + ": " + here.size() + " marks, " + here.stream().filter(now).count() + " for you now";
                return room.name() + ": " + here.stream().filter(m -> !m.learned()).count()
                        + " marks, " + here.stream().filter(RoomMark::known).count() + " secrets known";
            }
            case "add", "warp" -> {
                return add(rest, word.equals("warp") ? RoomMark.WARP : "mark");
            }
            case "set" -> {
                return set(rest);
            }
            default -> { }
        }
        if (!WORDS.contains(input)) throw new IllegalArgumentException("Use add, warp, set, edit, remove, pack, clear, copy, import or route");
        if (word.equals("remove")) {
            var mark = nearest(m -> true, "No mark nearby");
            book.remove(mark);
            save.run();
            return "Removed " + name(mark);
        }
        boolean all = input.endsWith(" all");
        String where = all ? null : room().name();
        if (word.equals("copy")) {
            var selected = all ? book.all() : book.inRoom(where);
            var placed = selected.stream().filter(m -> !m.learned()).toList();
            return copy(placed) + (selected.size() == placed.size() ? "" : ". Learned secrets are not included");
        }
        if (all && again(input)) return "Repeat /sbu room " + input + " within 10 seconds";
        String source = input.split(" ")[1];
        int count = book.clear(where, source.equals("mine") ? "own" : source);
        if (count > 0) save.run();
        return count == 0 ? "Nothing to remove" : "Removed " + count + (count == 1 ? " mark" : " marks");
    }

    /** True the first time, so that a second, equal command is needed. */
    private boolean again(String input) {
        if (input.equals(repeat) && time.millis() < repeatUntil) {
            repeat = null;
            return false;
        }
        repeat = input;
        repeatUntil = time.millis() + 10000;
        return true;
    }

    private RoomInfo room() {
        RoomInfo room = current.get();
        if (room == null) throw new IllegalArgumentException("This room is not known yet. Walk further into it, with Dungeon room name on");
        if (room.frame() == null) throw new IllegalArgumentException("Walk further into the room first");
        return room;
    }

    private String add(String label, String kind) {
        var room = room();
        Vec3 p = kind.equals(RoomMark.WARP) ? landing() : player.target().map(TargetBlock::position).orElseGet(this::feet);
        var place = boss.get();
        if (place == null && !room.cells().contains(RoomGrid.cell(p))) throw new IllegalArgumentException("That spot is outside this room");
        Vec3 block = room.frame().toRelative(RoomMark.block(p));
        for (var m : book.inRoom(room.name())) if (m.position().equals(block) && !now.test(m))
            throw new IllegalArgumentException("A mark for " + m.when() + " is on this block. See /sbu room edit");
        String phase = place == null ? "" : place.phase();
        boolean added = book.place(room.name(), block, label, kind, phase);
        save.run();
        String what = kind.equals(RoomMark.WARP) ? "Warp spot" : "Mark";
        return what + (added ? " added" : label.isEmpty() ? " is here already" : " renamed")
                + (added && !phase.isEmpty() ? " for " + RoomMark.phaseName(phase) : "")
                + (added && !book.current().equals(RoomMark.MINE) ? " to " + book.current() : "");
    }

    /** The block looked at from afar, or the one underfoot. */
    private Vec3 landing() {
        var hit = player.aim(WARP_REACH);
        var look = player.look();
        if (hit.isEmpty() || look.isEmpty()) return feet().add(0, -1, 0);
        // The hit lies on a face, so a hair further along the view is inside the block.
        double yaw = Math.toRadians(look.get().yaw()), pitch = Math.toRadians(look.get().pitch());
        return hit.get().add(-Math.sin(yaw) * Math.cos(pitch) * .01, -Math.sin(pitch) * .01, Math.cos(yaw) * Math.cos(pitch) * .01);
    }

    private String set(String words) {
        if (words.isEmpty()) throw new IllegalArgumentException("Say how, for example /sbu room set red box large");
        var mark = nearest(m -> !m.learned(), "No mark of yours nearby");
        var next = mark;
        for (String word : words.toLowerCase(Locale.ROOT).split("\\s+")) {
            var look = next.look();
            String kind = word.equals("note") ? "mark" : word;
            if (word.equals("plain")) next = next.looking(RoomMarkLook.PLAIN);
            else if (limits().contains(word)) next = switch (word) {
                case ALWAYS -> next.during("");
                case EVERYONE -> next.by("");
                default -> BossRoom.phases(mark.room()).contains(word) ? next.during(word) : next.by(word);
            };
            else if (RoomMark.KINDS.contains(kind)) next = next.as(kind);
            else if (RoomMarkLook.SHAPES.contains(word)) next = next.looking(new RoomMarkLook(look.rgb(), word, look.size()));
            else if (RoomMarkLook.SIZES.contains(word)) next = next.looking(new RoomMarkLook(look.rgb(), look.shape(), word));
            else next = next.looking(new RoomMarkLook(Optional.ofNullable(RoomMarkLook.COLORS.get(word))
                        .orElseGet(() -> hex(word)), look.shape(), look.size()));
        }
        book.replace(mark, next);
        save.run();
        return "Changed " + name(next);
    }

    private static int hex(String word) {
        try {
            return RoomMarkLook.color(word);
        } catch (IllegalArgumentException unknown) {
            throw new IllegalArgumentException("No look called \"" + word + "\". Use a color, shape, size or kind, for example red box large");
        }
    }

    private String edit(String name) {
        String room = name.isEmpty() ? room().name() : Stream.concat(RoomMarkBook.ROOMS.stream(), BossRoom.names().stream()).filter(name::equalsIgnoreCase).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No room called " + name));
        if (!editor.open(list.apply(room))) throw new IllegalArgumentException("The editor cannot open here");
        return "";
    }

    private String pack(String input) {
        String word = input.split(" ", 2)[0], name = input.substring(word.length()).strip();
        var packs = book.packs();
        if (word.isEmpty()) return packs.isEmpty() ? "No packs yet. New marks go to " + book.current()
                : packs.entrySet().stream().map(e -> e.getKey() + " " + e.getValue() + (book.on(e.getKey()) ? "" : " (off)"))
                .collect(Collectors.joining(", ")) + ". New marks go to " + book.current();
        if (!PACK_WORDS.contains(word)) throw new IllegalArgumentException("Use pack use, move, on, off, copy or remove, then a name");
        if (name.isEmpty()) throw new IllegalArgumentException("Say which pack, for example /sbu room pack " + word + " Bosses");
        if (word.equals("use")) {
            String pack = book.use(name);
            save.run();
            return "New marks go to " + pack;
        }
        if (word.equals("move")) {
            var mark = nearest(m -> !m.learned(), "No mark of yours nearby");
            var next = mark.in(book.pack(name).orElse(name));
            book.replace(mark, next);
            save.run();
            return name(next) + " is in " + next.pack() + " now" + (book.on(next.pack()) ? "" : ", which is off");
        }
        String pack = book.pack(name).orElseThrow(() -> new IllegalArgumentException("No pack called " + name));
        if (word.equals("copy")) return copy(book.inPack(pack));
        if (word.equals("remove")) {
            if (again("pack remove " + pack)) return "Repeat /sbu room pack remove " + pack + " within 10 seconds";
            int count = book.removePack(pack);
            save.run();
            return "Removed " + pack + " with " + count + " marks";
        }
        book.show(pack, word.equals("on"));
        save.run();
        return pack + " is " + word;
    }

    private String copy(List<RoomMark> placed) {
        if (placed.isEmpty()) return "No marks to copy. Add one with /sbu room add <name>";
        if (!clipboard.write(RoomMarkCode.write(placed))) throw new IllegalArgumentException("Cannot write to the clipboard");
        return "Copied " + placed.size() + " marks from " + rooms(placed) + " rooms";
    }

    private String imported(String word) {
        if (word.isEmpty()) {
            var read = RoomMarkCode.read(clipboard.read().orElseThrow(() ->
                    new IllegalArgumentException("Cannot read the clipboard, or the text is too long")).strip());
            int added = book.merge(read.marks(), false);
            preview = read.marks();
            expires = time.millis() + 60000;
            var packs = preview.stream().map(RoomMark::pack).distinct().toList();
            return (packs.isEmpty() || packs.equals(List.of(RoomMark.IMPORTED)) ? "" : String.join(", ", packs) + ": ")
                    + preview.size() + " marks in " + rooms(preview) + " rooms, " + (preview.size() - added)
                    + " you have, " + read.skipped() + " skipped. /sbu room import confirm";
        }
        if (!word.equals("confirm") && !word.equals("cancel")) throw new IllegalArgumentException("Use import, import confirm or import cancel");
        var pending = preview;
        preview = null;
        if (pending == null || time.millis() >= expires) throw new IllegalArgumentException("Nothing to import. Copy the marks, then type /sbu room import");
        if (word.equals("cancel")) return "Import canceled";
        int added = book.merge(pending, true);
        if (added > 0) save.run();
        return "Imported " + added + " marks";
    }

    /** The mark at the crosshair, or the closest within three blocks. */
    private RoomMark nearest(Predicate<RoomMark> wanted, String none) {
        var room = room();
        var here = book.inRoom(room.name()).stream().filter(wanted).filter(book::shown).filter(now).toList();
        var target = player.target().map(t -> room.frame().toRelative(RoomMark.block(t.position())));
        var match = here.stream().filter(m -> target.filter(m.position()::equals).isPresent())
                .min(Comparator.comparing(RoomMark::learned));
        if (match.isPresent()) return match.get();
        var feet = feet();
        var byDistance = Comparator.comparingDouble((RoomMark m) -> distance(room, m, feet));
        return here.stream().filter(m -> distance(room, m, feet) <= 3).min(byDistance)
                .orElseThrow(() -> new IllegalArgumentException(none));
    }

    private static double distance(RoomInfo room, RoomMark m, Vec3 feet) {
        return room.frame().toWorld(m.position()).add(.5, .5, .5).distanceTo(feet);
    }

    private static String name(RoomMark m) {
        return m.label().isEmpty() ? m.kind() : m.label();
    }

    private Vec3 feet() {
        return player.feet().orElseThrow(() -> new IllegalArgumentException("Cannot tell where you stand. Try again in a moment"));
    }

    private static long rooms(List<RoomMark> marks) {
        return marks.stream().map(RoomMark::room).distinct().count();
    }
}
