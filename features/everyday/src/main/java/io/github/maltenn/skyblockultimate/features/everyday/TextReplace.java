package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Rule;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "everyday.text_replace")
public final class TextReplace implements Feature, ModCommands.Command {
    private static final String HELP = "Try /sbu replace add cat => dog, or change them with /sbu replace edit";
    private TextRewrites store;
    private ListEditor editor;

    @Override
    public void activate(FeatureContext context) {
        store = context.service(TextRewrites.class);
        editor = context.service(ListEditor.class);
        context.own(store.activate());
        context.own(context.service(ModCommands.class).add(context.featureId(), "replace", this));
    }

    @Override
    public List<String> suggest(String typed) {
        return List.of("edit", "add ", "add --anywhere ", "add --case ", "list", "remove ", "on ", "off ", "where ", "test ");
    }

    @Override
    public String run(String input) {
        int split = input.indexOf(' ');
        String action = split < 0 ? input : input.substring(0, split);
        String rest = split < 0 ? "" : input.substring(split + 1).strip();
        var rules = new ArrayList<>(store.rules());
        switch (action) {
            case "edit" -> {
                if (!editor.open(new ReplaceList(store))) throw new IllegalArgumentException("The editor cannot open right now");
                return "";
            }
            case "list" -> { return list(rules, rest); }
            case "test" -> {
                if (rest.isEmpty() || rest.length() > 256) throw new IllegalArgumentException("Add the text to test, up to 256 characters");
                var previews = new java.util.LinkedHashMap<String, Set<Place>>();
                for (Place place : Place.values()) {
                    previews.computeIfAbsent(store.preview(place, rest), ignored -> EnumSet.noneOf(Place.class)).add(place);
                }
                return previews.entrySet().stream().map(e -> names(e.getValue()) + " · " + e.getKey())
                        .collect(Collectors.joining("\n"));
            }
            case "add" -> {
                rules.add(parse(rest));
                store.save(rules);
                return "Added replacement " + rules.size();
            }
            case "remove", "on", "off", "where" -> {
                int space = rest.indexOf(' ');
                if (action.equals("where") != (space >= 0)) throw new IllegalArgumentException(HELP);
                int index = number(space < 0 ? rest : rest.substring(0, space), rules.size()) - 1;
                Rule rule = rules.get(index);
                if (action.equals("remove")) rules.remove(index);
                else {
                    boolean where = action.equals("where");
                    rules.set(index, new Rule(rule.find(), rule.replace(), rule.whole(), rule.matchCase(),
                            where ? places(rest.substring(space + 1)) : rule.places(),
                            where ? rule.enabled() : action.equals("on"), rule.group()));
                }
                store.save(rules);
                return (action.equals("remove") ? "Removed" : "Updated") + " replacement " + (index + 1);
            }
            default -> throw new IllegalArgumentException(HELP);
        }
    }

    private static Rule parse(String text) {
        boolean whole = true;
        boolean matchCase = false;
        while (text.startsWith("--anywhere ") || text.startsWith("--case ")) {
            if (text.startsWith("--case ")) matchCase = true;
            else whole = false;
            text = text.substring(text.indexOf(' ') + 1).stripLeading();
        }
        int arrow = text.indexOf("=>");
        if (arrow < 1) throw new IllegalArgumentException(HELP);
        return new Rule(text.substring(0, arrow).strip(), text.substring(arrow + 2).strip(),
                whole, matchCase, EnumSet.allOf(Place.class), true);
    }

    private static int number(String value, int max) {
        try {
            int n = Integer.parseInt(value);
            if (n > 0 && n <= max) return n;
        } catch (NumberFormatException ignored) {
            // Same hint for missing and out-of-range numbers.
        }
        throw new IllegalArgumentException("Check the number with /sbu replace list");
    }

    static Set<Place> places(String input) {
        var result = EnumSet.noneOf(Place.class);
        for (String word : input.strip().toLowerCase(Locale.ROOT).split("[, ]+")) {
            switch (word) {
                case "all" -> result.addAll(EnumSet.allOf(Place.class));
                case "chat" -> result.add(Place.CHAT);
                case "sidebar" -> result.add(Place.SIDEBAR);
                case "tab" -> result.add(Place.TAB);
                case "tooltip" -> result.add(Place.TOOLTIP);
                case "name_tag", "name-tag", "nametag" -> result.add(Place.NAME_TAG);
                default -> throw new IllegalArgumentException("Use chat, sidebar, tab, tooltip, nametag or all");
            }
        }
        return result;
    }

    static String names(Set<Place> places) {
        return places.size() == Place.values().length ? "all" : places.stream().sorted()
                .map(p -> p.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", "));
    }

    private static String list(List<Rule> rules, String value) {
        if (rules.isEmpty()) return "No replacements yet. " + HELP;
        int pages = Math.ceilDiv(rules.size(), 5);
        int page = value.isEmpty() ? 1 : number(value, pages);
        var out = new StringBuilder("Your replacements, page " + page + " of " + pages);
        for (int i = (page - 1) * 5; i < Math.min(page * 5, rules.size()); i++) {
            Rule rule = rules.get(i);
            out.append('\n').append(i + 1).append(rule.enabled() ? " · " : " · off · ")
                    .append(rule.find()).append(" => ").append(rule.replace()).append(" · ")
                    .append(names(rule.places())).append(rule.whole() ? " · whole words" : " · inside words too")
                    .append(rule.matchCase() ? " · same capitals" : "")
                    .append(rule.group().isEmpty() ? "" : " · " + rule.group());
        }
        return out.toString();
    }
}
