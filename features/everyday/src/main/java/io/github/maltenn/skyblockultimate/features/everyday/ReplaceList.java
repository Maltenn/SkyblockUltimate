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

    @Override public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        for (Rule r : store.rules()) entries.add(new Entry("" + entries.size(), r.find(), "Shows " + r.replace(), r.enabled(), List.of(
                new Field("find", "Find", Type.LINE, r.find()),
                new Field("replace", "Show", Type.LINE, r.replace()),
                new Field("where", "Where", Type.LINE, TextReplace.names(r.places())),
                Field.onOff("whole", "Whole words", r.whole()),
                Field.onOff("case", "Match case", r.matchCase()),
                Field.onOff("on", "In use", r.enabled()))));
        return entries;
    }

    private static Rule rule(String find, String replace, boolean whole, boolean matchCase, java.util.Set<Place> places, boolean on) {
        if (find.length() > 64) throw new IllegalArgumentException("find at most 64 characters");
        if (replace.length() > 128) throw new IllegalArgumentException("show at most 128 characters");
        if (find.isBlank() || replace.isBlank()) throw new IllegalArgumentException("fill in both Find and Show");
        return new Rule(find, replace, whole, matchCase, places, on);
    }

    @Override public void set(String id, String field, String value) {
        var rules = new ArrayList<>(store.rules());
        int at = Integer.parseInt(id);
        if (at >= rules.size()) return;
        Rule r = rules.get(at);
        String text = value.strip();
        boolean yes = text.equals("true");
        rules.set(at, switch (field) {
            case "find" -> rule(text, r.replace(), r.whole(), r.matchCase(), r.places(), r.enabled());
            case "replace" -> rule(r.find(), text, r.whole(), r.matchCase(), r.places(), r.enabled());
            case "where" -> rule(r.find(), r.replace(), r.whole(), r.matchCase(), TextReplace.places(text), r.enabled());
            case "whole" -> rule(r.find(), r.replace(), yes, r.matchCase(), r.places(), r.enabled());
            case "case" -> rule(r.find(), r.replace(), r.whole(), yes, r.places(), r.enabled());
            case "on" -> rule(r.find(), r.replace(), r.whole(), r.matchCase(), r.places(), yes);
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
        rules.add(rule(values.get("find").strip(), values.get("replace").strip(), true, false, EnumSet.allOf(Place.class), true));
        store.save(rules);
        return "" + (rules.size() - 1);
    }

    @Override public String move(String id, int by) {
        var rules = new ArrayList<>(store.rules());
        int at = Integer.parseInt(id);
        rules.add(at + by, rules.remove(at));
        store.save(rules);
        return "" + (at + by);
    }
}
