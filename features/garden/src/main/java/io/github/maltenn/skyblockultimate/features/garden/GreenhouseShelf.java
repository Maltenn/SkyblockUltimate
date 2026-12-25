package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.*;
import java.util.stream.Collectors;

/** The layouts the player saved, for every profile, and the list for {@code /sbu greenhouse edit}. */
final class GreenhouseShelf implements EditList {
    private static final int MOST = 50;
    private static final int NAME = 24;
    private final Settings settings;
    private final Setting<String> saved;

    GreenhouseShelf(Settings settings, Setting<String> saved) {
        this.settings = settings;
        this.saved = saved;
    }

    /** Name to layout, in the player's order. Entries that cannot be read are left out. */
    Map<String, GreenhousePlan> all() {
        var all = new LinkedHashMap<String, GreenhousePlan>();
        for (String entry : settings.get(saved).split(";")) {
            int split = entry.indexOf('=');
            if (split < 1 || all.size() >= MOST) continue;
            String name = clean(entry.substring(0, split));
            if (!name.isEmpty()) GreenhousePlan.load(entry.substring(split + 1)).ifPresent(plan -> all.putIfAbsent(name, plan));
        }
        return all;
    }

    private List<Map.Entry<String, GreenhousePlan>> list() {
        return new ArrayList<>(all().entrySet());
    }

    private void write(Collection<Map.Entry<String, GreenhousePlan>> all) {
        settings.set(saved, all.stream().map(e -> e.getKey() + "=" + e.getValue().save()).collect(Collectors.joining(";")));
    }

    private static String clean(String name) {
        String clean = name.replaceAll("[^\\p{L}\\p{N} _'+.-]", "").strip();
        return clean.length() > NAME ? clean.substring(0, NAME).strip() : clean;
    }

    /** A name to save under. */
    static String name(String typed) {
        String name = clean(typed);
        if (name.isEmpty()) throw new IllegalArgumentException("Give it a name of letters or digits");
        return name;
    }

    /** The saved name that is meant, whatever its capitals. */
    Optional<String> find(String typed) {
        return all().keySet().stream().filter(typed.strip()::equalsIgnoreCase).findFirst();
    }

    /** Returns the name it is saved under. The same name again replaces the layout. */
    String save(String typed, GreenhousePlan plan) {
        String fresh = name(typed);
        String name = find(fresh).orElse(fresh);
        var all = all();
        if (!all.containsKey(name) && all.size() >= MOST) {
            throw new IllegalArgumentException("At most " + MOST + " layouts. Delete one first");
        }
        all.put(name, plan);
        write(all.entrySet());
        return name;
    }

    /** What a layout is for: its mutation, and how much there is to plant. */
    static String summary(GreenhousePlan plan) {
        int plants = plan.plants().values().stream().mapToInt(i -> i).sum();
        String crops = plants + (plants == 1 ? " crop" : " crops");
        var mutations = plan.mutations();
        if (mutations.isEmpty()) return crops;
        var first = mutations.entrySet().iterator().next();
        return crops + " for " + first.getValue() + " " + first.getKey().name()
                + (mutations.size() > 1 ? " and " + (mutations.size() - 1) + " more" : "");
    }

    @Override public String title() { return "Greenhouse layouts"; }
    @Override public String hint() { return "Copy a layout's link, then /sbu greenhouse paste <name>."; }
    @Override public boolean ordered() { return true; }

    @Override public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        all().forEach((name, plan) -> entries.add(new Entry("" + entries.size(), name, summary(plan), true,
                List.of(new Field("name", "Name", Type.LINE, name)))));
        return entries;
    }

    @Override public void set(String id, String field, String value) {
        var all = list();
        int at = Integer.parseInt(id);
        if (at >= all.size() || !field.equals("name")) return;
        String name = name(value);
        for (int i = 0; i < all.size(); i++) {
            if (i != at && all.get(i).getKey().equalsIgnoreCase(name)) throw new IllegalArgumentException("That name is taken");
        }
        all.set(at, Map.entry(name, all.get(at).getValue()));
        write(all);
    }

    @Override public void remove(String id) {
        var all = list();
        int at = Integer.parseInt(id);
        if (at >= all.size()) return;
        all.remove(at);
        write(all);
    }

    @Override public String move(String id, int by) {
        var all = list();
        int at = Integer.parseInt(id);
        if (at >= all.size() || at + by < 0 || at + by >= all.size()) return id;
        all.add(at + by, all.remove(at));
        write(all);
        return "" + (at + by);
    }
}
