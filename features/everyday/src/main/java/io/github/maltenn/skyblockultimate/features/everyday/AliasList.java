package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/** The player's short commands, then the ready-made ones, for the editor ({@code /sbu alias edit}). */
public final class AliasList implements EditList {
    private static final String READY = "Ready-made";
    private final Settings settings;
    private final Function<String, Optional<String>> risk;
    private final Predicate<String> declared;

    /**
     * @param risk why a command may not be saved
     * @param declared whether the server has a command of this name, which then wins
     */
    public AliasList(Settings settings, Function<String, Optional<String>> risk, Predicate<String> declared) {
        this.settings = settings;
        this.risk = risk;
        this.declared = declared;
    }

    @Override public String title() { return "Short commands"; }
    @Override public String hint() { return "Type the short one, the long one is sent. {number} or {text} is what you type behind it."; }

    private Map<String, String> own() { return AliasBook.custom(settings.get(WarpAlias.CUSTOM)); }
    private Set<String> off() { return AliasBook.disabled(settings.get(WarpAlias.OFF)); }

    // A name can be changed while the editor is open, so the player's own go by their place.
    private static String id(int index) { return "own " + index; }

    @Override public List<Entry> entries() {
        var own = own();
        var off = off();
        boolean ready = settings.get(WarpAlias.BUILT_IN);
        var entries = new ArrayList<Entry>();
        own.forEach((name, target) -> entries.add(new Entry(id(entries.size()), "/" + name, detail(name, target), !off.contains(name),
                List.of(new Field("name", "Short", Type.LINE, name), new Field("target", "Sends", Type.LINE, target),
                        Field.onOff("on", "In use", !off.contains(name))))));
        AliasDefaults.ROWS.forEach((name, row) -> {
            if (!own.containsKey(name)) entries.add(new Entry(name, "/" + name, detail(name, row.command()), READY, ready, 0, "",
                    !off.contains(name), List.of(Field.onOff("on", "In use", !off.contains(name)))));
        });
        return entries;
    }

    private String detail(String name, String target) {
        return declared.test(name) ? "Rests: the server has its own /" + name : "Sends /" + target;
    }

    @Override public void set(String id, String field, String value) {
        var own = own();
        String name = name(own, id);
        if (name == null) return;
        String text = value.strip();
        switch (field) {
            case "on" -> settings.set(WarpAlias.OFF, AliasCommand.run(settings.get(WarpAlias.CUSTOM), settings.get(WarpAlias.OFF),
                    (text.equals("true") ? "on " : "off ") + name).off());
            case "target" -> {
                own.put(name, target(name, text));
                settings.set(WarpAlias.CUSTOM, AliasCommand.save(own));
            }
            case "name" -> {
                String next = name(text);
                if (next.equals(name)) return;
                if (own.containsKey(next)) throw new IllegalArgumentException("/" + next + " is taken");
                if (next.equals(AliasBook.NUMBER)) AliasBook.checked(next, own.get(name));
                var renamed = new LinkedHashMap<String, String>();
                own.forEach((n, target) -> renamed.put(n.equals(name) ? next : n, target));
                var off = off();
                boolean rests = off.contains(name);
                if (!AliasDefaults.ROWS.containsKey(name)) off.remove(name);
                if (rests) off.add(next);
                else off.remove(next);
                settings.set(WarpAlias.CUSTOM, AliasCommand.save(renamed));
                settings.set(WarpAlias.OFF, String.join(" ", off));
            }
            default -> { }
        }
    }

    /** The name an id stands for, or null. */
    private static String name(Map<String, String> own, String id) {
        if (!id.startsWith("own ")) return AliasDefaults.ROWS.containsKey(id) ? id : null;
        int index = Integer.parseInt(id.substring(4));
        return index < own.size() ? List.copyOf(own.keySet()).get(index) : null;
    }

    private static String name(String typed) {
        String name = (typed.startsWith("/") ? typed.substring(1) : typed).toLowerCase(java.util.Locale.ROOT);
        if (!name.equals(AliasBook.NUMBER) && !name.matches("[a-z][a-z0-9_]{0,23}")) throw new IllegalArgumentException("use 1 to 24 letters, digits or _");
        if (!AliasBook.allowed(name)) throw new IllegalArgumentException("/" + name + " is a command of the game");
        return name;
    }

    private String target(String name, String typed) {
        String target = AliasBook.checked(name, typed);
        risk.apply(target).ifPresent(why -> { throw new IllegalArgumentException("that " + why); });
        return target;
    }

    @Override public boolean removable(String id) { return id.startsWith("own "); }

    @Override public void remove(String id) {
        var own = own();
        String name = removable(id) ? name(own, id) : null;
        if (name == null) return;
        var result = AliasCommand.run(settings.get(WarpAlias.CUSTOM), settings.get(WarpAlias.OFF), "remove " + name);
        settings.set(WarpAlias.CUSTOM, result.custom());
        settings.set(WarpAlias.OFF, result.off());
    }

    @Override public void show(String group, boolean shown) { settings.set(WarpAlias.BUILT_IN, shown); }

    @Override public List<Field> blank() {
        return List.of(new Field("name", "Short", Type.LINE, "", "cry"), new Field("target", "Sends", Type.LINE, "", "warp crypt"));
    }

    @Override public String add(Map<String, String> values) {
        var own = own();
        String name = name(values.get("name").strip());
        if (own.containsKey(name)) throw new IllegalArgumentException("/" + name + " is taken");
        if (own.size() >= AliasBook.LIMIT) throw new IllegalArgumentException("at most " + AliasBook.LIMIT);
        own.put(name, target(name, values.get("target").strip()));
        settings.set(WarpAlias.CUSTOM, AliasCommand.save(own));
        // A ready-made one of this name that was switched off does not switch off the new one.
        var off = off();
        if (off.remove(name)) settings.set(WarpAlias.OFF, String.join(" ", off));
        return id(own.size() - 1);
    }
}
