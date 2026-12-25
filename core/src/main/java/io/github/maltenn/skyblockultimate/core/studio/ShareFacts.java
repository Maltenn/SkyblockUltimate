package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.custom.Expression;
import io.github.maltenn.skyblockultimate.core.custom.SlowPattern;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** What a widget or a rule from a code is and does, in words a player reads before adding it. Nothing is left out. */
final class ShareFacts {
    /** @param warn whether the player should look twice */
    record Fact(String label, String text, boolean warn) {
        Fact {
            // A color could make a word unreadable here.
            text = text.replace('§', '&');
        }
    }

    /** Lines of every kind. A rule that hides most of them hides the chat. */
    private static final List<String> ORDINARY = List.of("[MVP+] Alex: hello there", "Party > [VIP] Alex: ready", "From [MVP+] Alex: hi",
            "Guild > Alex: good evening", "You have joined the party!", "RARE DROP! Enchanted Book (+15% Magic Find)",
            "Your Kill Combo has expired! You reached a 5 Kill Combo!", "Warping you to your SkyBlock island...");

    private ShareFacts() {
    }

    static List<Fact> of(CustomWidget widget, Names names) {
        var facts = new ArrayList<Fact>();
        widget.showIf().ifPresent(e -> facts.add(new Fact("Only when", condition(e, List.of(), names), false)));
        // The preview makes a tall card small, so its lines can be read here too.
        for (int i = 0; widget.lines().size() > 4 && i < widget.lines().size(); i++) {
            facts.add(new Fact("Line " + (i + 1), text(widget.lines().get(i), List.of(), names), false));
        }
        var used = new LinkedHashSet<String>();
        widget.lines().forEach(l -> used.addAll(l.names()));
        widget.showIf().ifPresent(e -> used.addAll(e.names()));
        unknown(facts, used, List.of(), names);
        return List.copyOf(facts);
    }

    static List<Fact> of(Rule rule, Names names) {
        var draft = new RuleDraft(rule);
        var fields = draft.fields(names);
        var facts = new ArrayList<Fact>();
        rule.when().trigger().ifPresent(t -> {
            var event = names.event(t.value());
            facts.add(new Fact("When", event.map(Names.Entry::name).orElse(t.value() + ", which this mod does not know"), event.isEmpty()));
        });
        rule.when().chatContains().ifPresent(t -> facts.add(new Fact("When", "A chat line has \"" + t + "\"", false)));
        rule.when().chatMatches().ifPresent(p -> facts.add(new Fact("When", "A chat line fits the pattern " + p.pattern(), false)));
        rule.condition().ifPresent(e -> facts.add(new Fact("Only when", condition(e, fields, names), false)));
        // First what it takes away.
        if (rule.hide()) facts.add(new Fact("Hides", most(rule) ? "Almost all of your chat" : "This chat line. You will not see it", true));
        rule.replace().ifPresent(t -> facts.add(new Fact("Changes", (most(rule) ? "Almost all of your chat to: " : "This chat line to: ")
                + text(t, fields, names), true)));
        rule.title().ifPresent(t -> facts.add(new Fact("Big message", text(t, fields, names), false)));
        rule.line().ifPresent(t -> facts.add(new Fact("Small line", text(t, fields, names), false)));
        rule.toast().ifPresent(t -> facts.add(new Fact("Small notice", text(t, fields, names), false)));
        rule.look().heading().ifPresent(t -> facts.add(new Fact("Notice title", text(t, fields, names), false)));
        if (!rule.look().icon().isEmpty()) facts.add(new Fact("Picture", rule.look().icon(), false));
        if (rule.look().seconds() > 0) facts.add(new Fact("Stays", rule.look().seconds() + " seconds", false));
        rule.chat().ifPresent(t -> facts.add(new Fact("Chat message", text(t, fields, names), false)));
        rule.soundChoice().ifPresent(s -> facts.add(new Fact("Sound", s.kind() == SoundChoice.Kind.FILE
                ? s.name() + ", a sound file of your own with that name" : StudioPage.words(s), false)));
        if (rule.cooldownSeconds() > 0) facts.add(new Fact("Wait", rule.cooldownSeconds() + " seconds between two runs", false));
        var used = new LinkedHashSet<String>();
        for (var text : List.of(rule.title(), rule.line(), rule.toast(), rule.look().heading(), rule.chat(), rule.replace())) text.ifPresent(t -> used.addAll(t.names()));
        rule.condition().ifPresent(e -> used.addAll(e.names()));
        // What an event we do not know brings is not known either, and that is said above.
        if (rule.when().trigger().filter(t -> names.event(t.value()).isEmpty()).isEmpty()) unknown(facts, used, fields, names);
        return List.copyOf(facts);
    }

    private static void unknown(List<Fact> facts, java.util.Collection<String> used, List<String> fields, Names names) {
        var not = used.stream().filter(id -> !fields.contains(id) && names.value(id).isEmpty()).toList();
        if (!not.isEmpty()) facts.add(new Fact("Unknown", String.join(", ", not) + ". Shows as \"-\"", true));
    }

    private static String named(String id, List<String> fields, Names names) {
        if (fields.contains(id)) return Names.field(id).name();
        return names.value(id).map(Names.Entry::full).orElse(id);
    }

    private static String text(Template text, List<String> fields, Names names) {
        String out = text.render(id -> "[" + named(id, fields, names) + "]");
        return out.isBlank() ? "Empty" : out;
    }

    private static String condition(Expression condition, List<String> fields, Names names) {
        return Condition.read(condition.source(), id -> fields.contains(id) ? Samples.fieldKind(id) : names.value(id).map(Names.Entry::kind).orElse(Names.Kind.TEXT))
                .map(c -> named(c.value(), fields, names) + " " + Condition.words(c.op()) + " " + switch (c.kind()) {
                    case YESNO -> c.to().equals("false") ? "No" : "Yes";
                    case TIME -> Template.format(Double.valueOf(c.source().substring(c.source().lastIndexOf(' ') + 1)), "time");
                    case NUMBER -> Template.format(Double.valueOf(c.source().substring(c.source().lastIndexOf(' ') + 1)), "comma");
                    case TEXT -> "\"" + c.to() + "\"";
                }).orElse(condition.source());
    }

    /** Whether it starts on nearly every line. A condition may still hold it back, but the player should know. */
    private static boolean most(Rule rule) {
        long hits = ORDINARY.stream().filter(line -> rule.when().chatContains().map(t -> line.toLowerCase(Locale.ROOT).contains(t.toLowerCase(Locale.ROOT)))
                .or(() -> rule.when().chatMatches().map(p -> SlowPattern.finds(p, line))).orElse(false)).count();
        return hits * 2 > ORDINARY.size();
    }

    /** Whether the player has one that does the same already, whatever it is called. */
    static Optional<String> twin(CustomWidget widget, List<CustomWidget> mine) {
        return mine.stream().filter(w -> sources(w).equals(sources(widget))).map(CustomWidget::title).findFirst();
    }

    static Optional<String> twin(Rule rule, List<Rule> mine) {
        return mine.stream().filter(r -> same(r).equals(same(rule))).map(Rule::name).findFirst();
    }

    private static List<String> sources(CustomWidget w) {
        var all = new ArrayList<>(w.lines().stream().map(Template::source).toList());
        all.add(w.showIf().map(Expression::source).orElse(""));
        return all;
    }

    private static String same(Rule rule) {
        return new Rule("x", true, rule.when(), rule.condition(), rule.title(), rule.chat(), rule.sound(), rule.cooldownSeconds(),
                rule.hide(), rule.replace(), rule.line(), rule.toast(), rule.soundChoice(), rule.look()).describe() + rule.cooldownSeconds();
    }
}
