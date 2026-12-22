package io.github.maltenn.skyblockultimate.features.dungeons;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.*;

final class RoomMarkCode {
    private static final String PREFIX = "SBU-DR1:";
    private static final int LIMIT = 256 * 1024;
    record Preview(List<RoomMark> marks, int skipped) {}

    static String write(List<RoomMark> marks) {
        String rows = marks.stream().filter(m -> !m.learned()).map(m -> m.room() + "|" + m.x()
                + "|" + m.y() + "|" + m.z() + "|" + m.label()).collect(Collectors.joining("\n"));
        var bytes = new ByteArrayOutputStream();
        try (var stream = new DeflaterOutputStream(bytes)) {
            stream.write(rows.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String code = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        if (code.length() > 65536) throw new IllegalArgumentException("Code too long. Copy one room");
        return code;
    }

    static Preview read(String code) {
        if (!code.startsWith(PREFIX)) throw new IllegalArgumentException("Not a room mark code");
        if (code.length() > 65536) throw new IllegalArgumentException("Room mark code too long");
        String rows;
        try (var inflater = new Inflater()) {
            var bytes = new ByteArrayInputStream(Base64.getUrlDecoder().decode(code.substring(PREFIX.length())));
            try (var input = new InflaterInputStream(bytes, inflater)) {
                byte[] raw = input.readNBytes(LIMIT + 1);
                if (raw.length > LIMIT || !inflater.finished() || inflater.getRemaining() != 0 || bytes.available() != 0)
                    throw new IOException();
                rows = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw)).toString();
            }
        } catch (IOException | IllegalArgumentException damaged) {
            throw new IllegalArgumentException("Damaged or oversized room mark code");
        }
        var marks = new ArrayList<RoomMark>();
        String[] lines = rows.isEmpty() ? new String[0] : rows.split("\n", RoomMarkBook.MAX + 1);
        if (lines.length > RoomMarkBook.MAX) throw new IllegalArgumentException("More than 600 marks");
        for (var line : lines) {
            String[] f = line.split("\\|", 6);
            if (f.length != 5 || !RoomMarkBook.ROOMS.contains(f[0])) continue;
            try {
                marks.add(new RoomMark(f[0], "mark", Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        Integer.parseInt(f[3]), f[4], 0, "imported"));
            } catch (IllegalArgumentException damaged) {
                // Count this row in skipped.
            }
        }
        return new Preview(List.copyOf(marks), lines.length - marks.size());
    }
}
