package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SavedKits;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The kits of one profile and the text they are saved as: a line for each kit, then one for each of its items. */
final class KitBook {
    static final int KITS = 30, ITEMS = 80, NAME = 24;

    private final List<Kit> kits = new ArrayList<>();

    List<Kit> kits() { return List.copyOf(kits); }

    SavedKits names() { return new SavedKits(kits.stream().map(Kit::name).toList()); }

    Optional<Kit> find(String words) {
        return names().named(words).flatMap(this::get);
    }

    /** By its whole name. */
    Optional<Kit> get(String name) {
        return kits.stream().filter(kit -> kit.name().equalsIgnoreCase(name)).findFirst();
    }

    /** In place of the one with that name, else at the end. */
    void put(Kit kit) {
        for (int i = 0; i < kits.size(); i++) {
            if (!kits.get(i).name().equalsIgnoreCase(kit.name())) continue;
            kits.set(i, kit);
            return;
        }
        if (kits.size() >= KITS) throw new IllegalArgumentException("At most " + KITS + " kits. Delete one: /sbu kit delete <name>");
        kits.add(kit);
    }

    void remove(Kit kit) { kits.remove(kit); }

    void rename(Kit kit, String name) {
        if (get(name).filter(other -> other != kit).isPresent()) throw new IllegalArgumentException("There is a kit called " + name);
        kits.set(kits.indexOf(kit), new Kit(name, kit.savedMillis(), kit.items()));
    }

    /** Letters, digits and a few signs, without a word the command knows at the front. */
    static String name(String typed) {
        String name = typed.replaceAll("[^\\p{L}\\p{Nd}' _+-]", " ").replaceAll("\\s+", " ").strip();
        if (name.length() > NAME) name = name.substring(0, NAME).strip();
        if (name.isEmpty()) throw new IllegalArgumentException("Give the kit a name: /sbu kit save fishing");
        if (Kits.VERBS.contains(name.split(" ")[0].toLowerCase(java.util.Locale.ROOT))) {
            throw new IllegalArgumentException("A kit's name can't begin with \"" + name.split(" ")[0] + "\"");
        }
        return name;
    }

    private static String safe(String text) { return text.replaceAll("[\\t\\r\\n]", " "); }

    String save() {
        var out = new StringBuilder();
        for (var kit : kits) {
            line(out, "k", kit.name(), Long.toString(kit.savedMillis()));
            for (var item : kit.items()) {
                line(out, "i", item.id(), item.key(), item.name(), item.icon(), item.print().orElse(""),
                        Long.toString(item.count()), (item.out() ? "o" : "") + (item.any() ? "a" : ""));
            }
        }
        return out.toString();
    }

    private static void line(StringBuilder out, String... fields) {
        for (int i = 0; i < fields.length; i++) out.append(i == 0 ? "" : "\t").append(safe(fields[i]));
        out.append('\n');
    }

    /** A damaged line is left out, a kit without its first line too. */
    static KitBook load(String text) {
        var book = new KitBook();
        String name = null;
        long saved = 0;
        var items = new ArrayList<Kit.Item>();
        for (String line : (text + "\nk").split("\n")) {
            String[] f = line.split("\t", -1);
            if (f[0].equals("k")) {
                if (name != null && !name.isBlank() && book.kits.size() < KITS && book.get(name).isEmpty()) {
                    book.kits.add(new Kit(name, saved, items));
                }
                items.clear();
                name = f.length == 3 ? f[1] : null;
                saved = f.length == 3 ? SavedNumbers.whole(f[2]).orElse(0L) : 0;
            } else if (f[0].equals("i") && f.length == 8 && !f[1].isBlank() && items.size() < ITEMS) {
                SavedNumbers.whole(f[6]).filter(count -> count > 0).ifPresent(count -> items.add(new Kit.Item(f[1], f[2], f[3],
                        f[4], Optional.of(f[5]).filter(print -> !print.isEmpty()), count, f[7].contains("o"), f[7].contains("a"))));
            }
        }
        return book;
    }
}
