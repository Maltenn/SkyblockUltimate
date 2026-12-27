package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.PlayerProfile;
import java.util.*;

final class PlayerTagBook {
    record Entry(String name, String uuid, String note, String colour) {
        Entry {
            checkName(name);
            if (!uuid.isEmpty() && !UUID.fromString(uuid).toString().equals(uuid)) {
                throw new IllegalArgumentException("the player id is damaged");
            }
            note = note.strip();
            if (note.length() > 24 || note.contains("§") || note.contains("\n") || note.contains("\r")) {
                throw new IllegalArgumentException("A note has at most 24 characters, on one line and without color codes");
            }
            colour = PlayerTagColours.check(colour);
        }

        int rgb() {
            return PlayerTagColours.rgb(colour);
        }

        String label() {
            return name + ": " + (note.isEmpty() ? "no note" : note) + " (" + colour.replace('_', ' ') + ")";
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, Entry> ids = new HashMap<>();
    private final Map<String, Entry> names = new HashMap<>();
    private final List<String> problems = new ArrayList<>();
    private final List<String> unread = new ArrayList<>();

    static void checkName(String name) {
        boolean valid = !name.isEmpty() && name.length() <= 16;
        for (int i = 0; valid && i < name.length(); i++) {
            char c = name.charAt(i);
            valid = c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_';
        }
        if (!valid) throw new IllegalArgumentException("That is not a player name. Example: /sbu tag Steve carry");
    }

    // Put free text last so literal delimiters in a note need no escaping.
    static PlayerTagBook parse(String saved) {
        var book = new PlayerTagBook();
        int line = 0;
        for (String row : saved.split("\n")) {
            line++;
            if (row.isBlank()) continue;
            try {
                String[] parts = row.split("\\|", 4);
                if (parts.length != 4) throw new IllegalArgumentException("a part is missing");
                var entry = new Entry(parts[0], parts[1], parts[3], parts[2]);
                if (book.ids.containsKey(entry.uuid()) || entry.uuid().isEmpty() && book.byName(entry.name()) != null) {
                    book.problems.add("Line " + line + " of the saved tags is left out: this player is in the list twice");
                    continue;
                }
                book.replace(null, entry);
            } catch (IllegalArgumentException e) {
                book.problems.add("Line " + line + " of the saved tags is left out: " + e.getMessage());
                book.unread.add(row);
            }
        }
        return book;
    }

    String save() {
        var saved = new StringJoiner("\n");
        for (Entry e : entries) saved.add(e.name() + "|" + e.uuid() + "|" + e.colour() + "|" + e.note());
        return saved.toString();
    }

    /** For the settings: with the lines that could not be read, so a typing mistake never costs the player a note. */
    String saveAll() {
        var saved = new StringJoiner("\n");
        if (!entries.isEmpty()) saved.add(save());
        for (String row : unread) saved.add(row);
        return saved.toString();
    }

    List<String> problems() { return List.copyOf(problems); }
    List<Entry> entries() { return List.copyOf(entries); }
    int size() { return entries.size(); }

    /** What to say about each player, by lower-case name. */
    Map<String, String> byName() {
        var notes = new HashMap<String, String>();
        names.forEach((name, entry) -> notes.put(name, entry.note().isEmpty() ? "Your tag" : entry.note()));
        return notes;
    }

    Entry byUuid(String uuid) { return ids.get(uuid); }

    // Commands and tab rows can address a learned player by their last known name.
    Entry named(String name) { return names.get(name.toLowerCase(Locale.ROOT)); }

    Entry byName(String name) {
        Entry entry = named(name);
        return entry != null && entry.uuid().isEmpty() ? entry : null;
    }

    Entry match(String uuid, String name) {
        Entry known = byUuid(uuid);
        return known != null ? known : byName(name);
    }

    boolean learn(PlayerProfile profile) {
        Entry old = match(profile.uuid(), profile.name());
        if (old == null || old.uuid().equals(profile.uuid()) && old.name().equals(profile.name())) return false;
        replace(old, new Entry(profile.name(), profile.uuid(), old.note(), old.colour()));
        return true;
    }

    void replace(Entry old, Entry next) {
        if (old == null) {
            if (size() >= 100) throw new IllegalArgumentException("100 players have a tag, and that is the most. Remove one in /sbu tag edit");
            entries.add(next);
        } else {
            if (next == null) entries.remove(old);
            else entries.set(entries.indexOf(old), next);
            ids.remove(old.uuid());
            names.remove(old.name().toLowerCase(Locale.ROOT), old);
        }
        if (next != null) {
            if (!next.uuid().isEmpty()) ids.put(next.uuid(), next);
            names.put(next.name().toLowerCase(Locale.ROOT), next);
        }
    }
}
