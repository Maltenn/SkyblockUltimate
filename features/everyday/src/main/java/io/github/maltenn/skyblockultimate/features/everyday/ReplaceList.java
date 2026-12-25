package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextRewrites;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Rule;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/** The player's text replacements for the editor ({@code /sbu replace edit}). A rule goes by its place in the list. */
final class ReplaceList implements EditList {
    private final TextRewrites store;

    ReplaceList(TextRewrites store) { this.store = store; }

    @Override public String title() { return "Text replacements"; }
    @Override public String hint() { return "Changes what you see, never what you send."; }
    @Override public boolean ordered() { return true; }

    /** Places in the store, those of one group together, groups as they first come and rules without one first. */
    private List<Integer> order() {
        var rules = store.rules();
        var groups = new ArrayList<String>(List.of(""));
        for (Rule r : rules) if (!groups.contains(r.group())) groups.add(r.group());
        var order = new ArrayList<Integer>();
        for (String group : groups) {
            for (int i = 0; i < rules.size(); i++) if (rules.get(i).group().equals(group)) order.add(i);
        }
        return order;
    }

    @Override public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        var rules = store.rules();
        for (int at : order()) {
            Rule r = rules.get(at);
            boolean shown = r.group().isEmpty() || rules.stream().anyMatch(x -> x.group().equals(r.group()) && x.enabled());
            entries.add(new Entry("" + at, r.find(), "Shows " + r.replace(), r.group(), shown, 0, "", r.enabled(), List.of(
                    new Field("find", "Find", Type.LINE, r.find()),
                    new Field("replace", "Show", Type.LINE, r.replace()),
                    new Field("where", "Where", Type.LINE, TextReplace.names(r.places())),
                    new Field("group", "Group", Type.LINE, r.group(), "Such as Items"),
                    Field.onOff("whole", "Whole words", r.whole()),
                    Field.onOff("case", "Match case", r.matchCase()),
                    Field.onOff("on", "In use", r.enabled()))));
        }
        return entries;
    }

    /** The heading's switch turns every rule under it on or off. */
    @Override public void show(String group, boolean shown) {
        store.save(store.rules().stream().map(r -> r.group().equals(group)
                ? new Rule(r.find(), r.replace(), r.whole(), r.matchCase(), r.places(), shown, group) : r).toList());
    }

    private static Rule rule(String find, String replace, boolean whole, boolean matchCase, java.util.Set<Place> places, boolean on, String group) {
        if (find.length() > 64) throw new IllegalArgumentException("find at most 64 characters");
        if (replace.length() > 128) throw new IllegalArgumentException("show at most 128 characters");
        if (find.isBlank() || replace.isBlank()) throw new IllegalArgumentException("fill in both Find and Show");
        if (group.length() > 24) throw new IllegalArgumentException("group at most 24 characters");
        return new Rule(find, replace, whole, matchCase, places, on, group);
    }

    @Override public void set(String id, String field, String value) {
        var rules = new ArrayList<>(store.rules());
        int at = Integer.parseInt(id);
        if (at >= rules.size()) return;
        Rule r = rules.get(at);
        String text = value.strip();
        boolean yes = text.equals("true");
        rules.set(at, switch (field) {
            case "find" -> rule(text, r.replace(), r.whole(), r.matchCase(), r.places(), r.enabled(), r.group());
            case "replace" -> rule(r.find(), text, r.whole(), r.matchCase(), r.places(), r.enabled(), r.group());
            case "where" -> rule(r.find(), r.replace(), r.whole(), r.matchCase(), TextReplace.places(text), r.enabled(), r.group());
            case "whole" -> rule(r.find(), r.replace(), yes, r.matchCase(), r.places(), r.enabled(), r.group());
            case "case" -> rule(r.find(), r.replace(), r.whole(), yes, r.places(), r.enabled(), r.group());
            case "on" -> rule(r.find(), r.replace(), r.whole(), r.matchCase(), r.places(), yes, r.group());
            case "group" -> rule(r.find(), r.replace(), r.whole(), r.matchCase(), r.places(), r.enabled(), text);
            default -> r;
        });
        store.save(rules);
    }

    @Override public void remove(String id) {
        var rules = new ArrayList<>(store.rules());
        int at = Integer.parseInt(id);
        if (at >= rules.size()) return;
        rules.remove(at);
        store.save(rules);
    }

    @Override public List<Field> blank() {
        return List.of(new Field("find", "Find", Type.LINE, "", "Superior Dragon"), new Field("replace", "Show", Type.LINE, "", "&6SUP"));
    }

    @Override public String add(Map<String, String> values) {
        var rules = new ArrayList<>(store.rules());
        rules.add(rule(values.get("find").strip(), values.get("replace").strip(), true, false, EnumSet.allOf(Place.class), true, ""));
        store.save(rules);
        return "" + (rules.size() - 1);
    }

    @Override public String move(String id, int by) {
        var rules = new ArrayList<>(store.rules());
        var order = order();
        int to = order.indexOf(Integer.parseInt(id)) + by;
        if (to < 0 || to >= order.size()) return id;
        int from = Integer.parseInt(id);
        int at = order.get(to);
        if (!rules.get(at).group().equals(rules.get(from).group())) return id;
        java.util.Collections.swap(rules, from, at);
        store.save(rules);
        return "" + at;
    }
}
