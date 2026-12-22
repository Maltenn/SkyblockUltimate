package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Supplier;

final class RoomMarkCommand implements ModCommands.Command {
    private static final List<String> WORDS = List.of("add", "remove", "clear mine", "clear mine all",
            "clear learned", "clear learned all", "clear imported", "clear imported all",
            "copy", "copy all", "import", "import confirm", "import cancel");
    private final RoomMarkBook book;
    private final Supplier<RoomInfo> current;
    private final PlayerPosition player;
    private final ClipboardText clipboard;
    private final InstantSource time;
    private final Runnable save;
    private List<RoomMark> preview;
    private long expires, clearUntil;
    private String clearRequest;

    RoomMarkCommand(RoomMarkBook book, Supplier<RoomInfo> current, PlayerPosition player,
                    ClipboardText clipboard, InstantSource time, Runnable save) {
        this.book = book;
        this.current = current;
        this.player = player;
        this.clipboard = clipboard;
        this.time = time;
        this.save = save;
    }

    @Override public List<String> suggest(String typed) { return WORDS; }

    @Override public String run(String input) {
        if (input.equals("import")) preview = null;
        RoomInfo room = current.get();
        if (room == null) throw new IllegalArgumentException("Room not known yet");
        if (room.frame() == null) throw new IllegalArgumentException("Walk further into the room first");
        var here = book.inRoom(room.name());
        if (input.isEmpty()) return room.name() + ": " + here.stream().filter(m -> !m.learned()).count()
                + " marks, " + here.stream().filter(RoomMark::known).count() + " secrets known";
        if (input.equals("add") || input.startsWith("add ")) {
            Vec3 p = player.target().map(TargetBlock::position).orElseGet(this::feet);
            if (!room.cells().contains(RoomGrid.cell(p))) throw new IllegalArgumentException("Outside this room");
            boolean added = book.place(room.name(), room.frame().toRelative(RoomMark.block(p)), input.substring(3).strip());
            save.run();
            return added ? "Mark added" : "Mark renamed";
        }
        if (!WORDS.contains(input)) throw new IllegalArgumentException("Use add, remove, clear, copy or import");
        if (input.equals("remove")) {
            var target = player.target().map(t -> room.frame().toRelative(RoomMark.block(t.position())));
            var match = here.stream().filter(m -> target.filter(m.position()::equals).isPresent())
                    .min(Comparator.comparing(RoomMark::learned));
            RoomMark remove = match.orElseGet(() -> {
                var feet = feet();
                var byDistance = Comparator.comparingDouble((RoomMark m) ->
                        room.frame().toWorld(m.position()).add(.5, .5, .5).distanceTo(feet));
                return here.stream().filter(m -> room.frame().toWorld(m.position()).add(.5, .5, .5)
                        .distanceTo(feet) <= 3).min(byDistance)
                        .orElseThrow(() -> new IllegalArgumentException("No mark nearby"));
            });
            book.remove(remove);
            save.run();
            return "Removed " + (remove.label().isEmpty() ? remove.kind() : remove.label());
        }
        boolean all = input.endsWith(" all");
        if (input.startsWith("clear ")) {
            if (all && (!input.equals(clearRequest) || time.millis() >= clearUntil)) {
                clearRequest = input;
                clearUntil = time.millis() + 10000;
                return "Repeat /sbu room " + input + " within 10 seconds";
            }
            clearRequest = null;
            String source = input.split(" ")[1];
            int count = book.clear(all ? null : room.name(), source.equals("mine") ? "own" : source);
            if (count > 0) save.run();
            return "Removed " + count + " marks";
        }
        if (input.startsWith("copy")) {
            var selected = all ? book.all() : here;
            var placed = selected.stream().filter(m -> !m.learned()).toList();
            if (!clipboard.write(RoomMarkCode.write(placed))) throw new IllegalArgumentException("Clipboard unavailable");
            return "Copied " + placed.size() + " marks from " + rooms(placed) + " rooms"
                    + (selected.size() == placed.size() ? "" : ". Learned secrets are not included");
        }
        if (input.equals("import")) {
            var read = RoomMarkCode.read(clipboard.read().orElseThrow(() ->
                    new IllegalArgumentException("Clipboard unavailable or too large")).strip());
            int added = book.merge(read.marks(), false);
            preview = read.marks();
            expires = time.millis() + 60000;
            return preview.size() + " marks in " + rooms(preview) + " rooms, " + (preview.size() - added)
                    + " you have, " + read.skipped() + " skipped. /sbu room import confirm";
        }
        var pending = preview;
        preview = null;
        if (pending == null || time.millis() >= expires) throw new IllegalArgumentException("No active import preview");
        if (input.equals("import cancel")) return "Import cancelled";
        int added = book.merge(pending, true);
        if (added > 0) save.run();
        return "Imported " + added + " marks";
    }

    private Vec3 feet() {
        return player.feet().orElseThrow(() -> new IllegalArgumentException("Position unavailable"));
    }

    private static long rooms(List<RoomMark> marks) {
        return marks.stream().map(RoomMark::room).distinct().count();
    }
}
