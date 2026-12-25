package io.github.maltenn.skyblockultimate.features.dungeons;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.*;

final class RoomMarkCode {
    private static final String PREFIX = "SBU-DR1:";
    /**
     * Adds kind, pack, colour, shape and size to each line, and phase and class to a boss mark that has one. Only written
     * when a mark needs it. An older version skips the boss marks and takes the rest.
     */
    private static final String STYLED = "SBU-DR2:";
    private static final int LIMIT = 256 * 1024;
    record Preview(List<RoomMark> marks, int skipped) {}

    static String write(List<RoomMark> marks) {
        boolean plain = marks.stream().allMatch(RoomMark::plain);
        String rows = marks.stream().filter(m -> !m.learned()).map(m -> m.room() + "|" + m.x()
                + "|" + m.y() + "|" + m.z() + "|" + m.label() + (plain ? "" : "|" + m.kind() + "|" + m.pack() + "|"
                + m.look().hex() + "|" + m.look().shape() + "|" + m.look().size()
                + (m.limited() ? "|" + m.phase() + "|" + m.cls() : ""))).collect(Collectors.joining("\n"));
        return pack(plain ? PREFIX : STYLED, rows);
    }

    static String pack(String prefix, String rows) {
        var bytes = new ByteArrayOutputStream();
        try (var stream = new DeflaterOutputStream(bytes)) {
            stream.write(rows.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String code = prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        if (code.length() > 65536) throw new IllegalArgumentException("Code too long. Copy one room");
        return code;
    }

    static Preview read(String code) {
        boolean styled = code.startsWith(STYLED);
        if (!styled && !code.startsWith(PREFIX)) throw new IllegalArgumentException("Not a room mark code");
        String rows = unpack(PREFIX, code);
        var marks = new ArrayList<RoomMark>();
        String[] lines = rows.isEmpty() ? new String[0] : rows.split("\n", RoomMarkBook.MAX + 1);
        if (lines.length > RoomMarkBook.MAX) throw new IllegalArgumentException("More than 600 marks");
        for (var line : lines) {
            String[] f = line.split("\\|", 13);
            if (f.length != (styled ? 10 : 5) && !(styled && f.length == 12) || !RoomMarkBook.known(f[0])) continue;
            try {
                marks.add(new RoomMark(f[0], styled ? f[5] : "mark", Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        Integer.parseInt(f[3]), f[4], 0, "imported",
                        styled ? new RoomMarkLook(RoomMarkLook.color(f[7]), f[8], f[9]) : RoomMarkLook.PLAIN,
                        styled ? f[6] : RoomMark.IMPORTED, f.length == 12 ? f[10] : "", f.length == 12 ? f[11] : ""));
            } catch (IllegalArgumentException damaged) {
                // Count this row in skipped.
            }
        }
        return new Preview(List.copyOf(marks), lines.length - marks.size());
    }

    /** Another player's text: bounded, and damaged text gives one clear message. */
    static String unpack(String prefix, String code) {
        if (code.length() > 65536) throw new IllegalArgumentException("Room code too long");
        try (var inflater = new Inflater()) {
            var bytes = new ByteArrayInputStream(Base64.getUrlDecoder().decode(code.substring(prefix.length())));
            try (var input = new InflaterInputStream(bytes, inflater)) {
                byte[] raw = input.readNBytes(LIMIT + 1);
                if (raw.length > LIMIT || !inflater.finished() || inflater.getRemaining() != 0 || bytes.available() != 0)
                    throw new IOException();
                return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw)).toString();
            }
        } catch (IOException | IllegalArgumentException damaged) {
            throw new IllegalArgumentException("Damaged or oversized room code");
        }
    }
}
