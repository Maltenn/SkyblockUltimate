package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.core.custom.SlowPattern;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.When;
import io.github.maltenn.skyblockultimate.core.custom.Expression;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** A rule while it is edited. What another start or another choice would need stays until it is chosen again. */
final class RuleDraft {
    /** What starts it. */
    enum Start { CHAT, EVENT, PATTERN }

    /** What happens to the chat line. */
    enum Line { SHOW, HIDE, CHANGE }

    /** The texts a rule can show, in the order of the page. */
    static final List<String> TEXTS = List.of("title", "line", "toast", "chat");
    static final int LONGEST_WAIT = 86_400;
    static final int LONGEST_NAME = 64;

    /** What it was made from, or null for a new one. */
    Rule saved;
    String name;
    boolean enabled = true;
    Start start = Start.CHAT;
    String chat = "";
    String pattern = "";
    String event = "";
    /** Null while it always runs. */
    String condition;
    /** The comparisons being picked, or null while nobody changed the condition here. */
    Conditions picked;
    /** The condition before it was set to always, for when that was a slip. */
    String before;
    Conditions beforePicked;
    /** By {@link #TEXTS}; empty is not used. */
    final Map<String, String> texts = new HashMap<>();
    SoundChoice sound;
    Line line = Line.SHOW;
    String replace = "";
    String wait = "0";
    /** Seconds the texts stay, or empty for the usual time. */
    String stays = "";
    String heading = "";
    String icon = "";
    private String timed;
    private boolean slow;

    RuleDraft(String name) {
        this.name = name;
    }

    RuleDraft(Rule rule) {
        this(rule.name());
        saved = rule;
        enabled = rule.enabled();
        start = rule.when().trigger().isPresent() ? Start.EVENT : rule.when().chatMatches().isPresent() ? Start.PATTERN : Start.CHAT;
        chat = rule.when().chatContains().orElse("");
        pattern = rule.when().chatMatches().map(Pattern::pattern).orElse("");
        event = rule.when().trigger().map(Id::value).orElse("");
        condition = rule.condition().map(Expression::source).orElse(null);
        texts.put("title", source(rule.title()));
        texts.put("line", source(rule.line()));
        texts.put("toast", source(rule.toast()));
        texts.put("chat", source(rule.chat()));
        sound = rule.soundChoice().orElse(null);
        line = rule.hide() ? Line.HIDE : rule.replace().isPresent() ? Line.CHANGE : Line.SHOW;
        replace = source(rule.replace());
        wait = Integer.toString(rule.cooldownSeconds());
        stays = rule.look().seconds() == 0 ? "" : Integer.toString(rule.look().seconds());
        heading = source(rule.look().heading());
        icon = rule.look().icon();
    }

    private static String source(Optional<Template> template) {
        return template.map(Template::source).orElse("");
    }

    /** Whether something shows for a while: big text, small line or card. */
    boolean shows() {
        return List.of("title", "line", "toast").stream().anyMatch(t -> !text(t).isEmpty());
    }

    private Rule.Look look() {
        String seconds = stays(), title = heading();
        return new Rule.Look(seconds.isEmpty() ? 0 : Integer.parseInt(seconds),
                title.isEmpty() ? Optional.empty() : Optional.of(Template.parse(title)), icon());
    }

    private boolean card() {
        return !text("toast").isEmpty();
    }

    private boolean staysWrong() {
        return !stays.isBlank() && (!stays.strip().matches("[0-9]{1,2}") || Integer.parseInt(stays.strip()) > Rule.Look.LONGEST
                || Integer.parseInt(stays.strip()) == 0);
    }

    private boolean iconWrong() {
        return !icon.strip().matches("[A-Za-z0-9_:;.-]{0,64}");
    }

    // A field the page does not show now cannot be put right there, so what is wrong in it is left out.
    private String stays() {
        return !shows() && staysWrong() ? "" : stays.strip();
    }

    private String heading() {
        return !card() && heading.length() > Template.MAX_LENGTH ? "" : heading;
    }

    private String icon() {
        return !card() && iconWrong() ? "" : icon.strip();
    }

    boolean chatRule() {
        return start != Start.EVENT;
    }

    String text(String action) {
        return texts.getOrDefault(action, "");
    }

    /** Why it cannot be saved as it is, in one short line, or empty. */
    String problem(List<Rule> others) {
        if (name.isBlank()) return "Give it a name";
        if (name.length() > LONGEST_NAME) return "The name is too long";
        boolean named = saved == null || !name.equals(saved.name());
        if (named && others.stream().anyMatch(r -> (saved == null || !r.name().equals(saved.name())) && r.name().equals(name.strip()))) {
            return "Another rule has that name";
        }
        String wrong = whenProblem();
        if (!wrong.isEmpty()) return wrong;
        if (condition != null) {
            if (picked != null && !picked.problem().isEmpty()) return picked.problem();
            try {
                Expression.parse(condition);
            } catch (IllegalArgumentException e) {
                return "Only when: " + e.getMessage();
            }
        }
        if (chatRule() && line == Line.CHANGE && replace.isBlank()
                && (saved == null || !saved.replace().map(Template::source).equals(Optional.of(replace)))) {
            return "Write the new chat text";
        }
        if (TEXTS.stream().anyMatch(t -> text(t).length() > Template.MAX_LENGTH)
                || chatRule() && line == Line.CHANGE && replace.length() > Template.MAX_LENGTH) {
            return "A text is too long";
        }
        if (TEXTS.stream().allMatch(t -> template(t).isEmpty()) && sound == null && !(chatRule() && line != Line.SHOW)) {
            return "Pick something for it to do";
        }
        if (!wait.strip().matches("[0-9]{1,5}") || Integer.parseInt(wait.strip()) > LONGEST_WAIT) {
            return "Wait is 0 to " + LONGEST_WAIT + " seconds";
        }
        if (heading().length() > Template.MAX_LENGTH) return "A text is too long";
        if (shows() && staysWrong()) {
            return "Stays is 1 to " + Rule.Look.LONGEST + " seconds";
        }
        if (card() && iconWrong()) return "The picture is one item id, such as hopper";
        return "";
    }

    private String whenProblem() {
        return switch (start) {
            case CHAT -> chat.isBlank() ? "Write the chat text to look for" : "";
            case EVENT -> event.isEmpty() ? "Pick the event" : "";
            case PATTERN -> {
                if (pattern.isEmpty() && (saved == null || saved.when().chatMatches().filter(p -> p.pattern().isEmpty()).isEmpty())) yield "Write the pattern";
                if (pattern.length() > 300) yield "The pattern is too long";
                try {
                    yield slow(Pattern.compile(pattern)) ? "This pattern is too slow. Use fewer .* and + in it" : "";
                } catch (PatternSyntaxException e) {
                    yield "Pattern: " + e.getDescription();
                }
            }
        };
    }

    /** Asked for on every drawing, so the answer is kept. */
    private boolean slow(Pattern compiled) {
        if (!pattern.equals(timed)) {
            timed = pattern;
            slow = SlowPattern.is(compiled);
        }
        return slow;
    }

    Rule build() {
        When when = switch (start) {
            case CHAT -> When.chatContains(chat);
            case EVENT -> When.trigger(event);
            case PATTERN -> When.chatMatches(pattern);
        };
        boolean lines = chatRule();
        return new Rule(saved != null && name.equals(saved.name()) ? name : name.strip(), enabled, when,
                Optional.ofNullable(condition).map(Expression::parse), template("title"), template("chat"),
                Optional.ofNullable(sound).flatMap(SoundChoice::cue), Integer.parseInt(wait.strip()), lines && line == Line.HIDE,
                lines && line == Line.CHANGE ? Optional.of(Template.parse(replace)) : Optional.empty(), template("line"),
                template("toast"), Optional.ofNullable(sound), look());
    }

    private Optional<Template> template(String action) {
        if (!text(action).isEmpty()) return Optional.of(Template.parse(text(action)));
        // Written by hand as an empty text: it stays while nobody fills it.
        if (saved == null) return Optional.empty();
        Optional<Template> before = switch (action) {
            case "title" -> saved.title();
            case "line" -> saved.line();
            case "toast" -> saved.toast();
            default -> saved.chat();
        };
        return before.filter(t -> t.source().isEmpty());
    }

    boolean changed() {
        if (saved == null) return true;
        var was = new RuleDraft(saved);
        return !name.equals(was.name) && !name.strip().equals(was.name) || enabled != was.enabled || start != was.start
                || !what().equals(was.what()) || !Objects.equals(condition, was.condition)
                || TEXTS.stream().anyMatch(t -> !text(t).equals(was.text(t))) || !Objects.equals(sound, was.sound)
                || chatRule() && (line != was.line || line == Line.CHANGE && !replace.equals(was.replace))
                || !stays().equals(was.stays) || !heading().equals(was.heading) || !icon().equals(was.icon)
                || !wait.strip().replaceFirst("^0+(?=.)", "").equals(was.wait);
    }

    /** What it starts on now. */
    private String what() {
        return switch (start) {
            case CHAT -> chat;
            case EVENT -> event;
            case PATTERN -> pattern;
        };
    }

    /** Somebody else changed the rule meanwhile: takes over what was not edited here. */
    void rebase(Rule now) {
        var was = new RuleDraft(saved);
        var is = new RuleDraft(now);
        name = mine(name, was.name, is.name);
        enabled = mine(enabled, was.enabled, is.enabled);
        if (start == was.start && what().equals(was.what())) {
            start = is.start;
            chat = is.chat;
            pattern = is.pattern;
            event = is.event;
        }
        condition = mine(condition, was.condition, is.condition);
        for (String text : TEXTS) texts.put(text, mine(text(text), was.text(text), is.text(text)));
        sound = mine(sound, was.sound, is.sound);
        if (line == was.line && replace.equals(was.replace)) {
            line = is.line;
            replace = is.replace;
        }
        wait = mine(wait, was.wait, is.wait);
        stays = mine(stays, was.stays, is.stays);
        heading = mine(heading, was.heading, is.heading);
        icon = mine(icon, was.icon, is.icon);
        saved = now;
    }

    private static <T> T mine(T mine, T was, T is) {
        return Objects.equals(mine, was) ? is : mine;
    }

    /** The names a text of this rule can use besides the values: the event's, or the parts of the pattern. */
    List<String> fields(Names names) {
        if (start == Start.EVENT) return names.event(event).map(Names.Entry::fields).orElse(List.of());
        var out = new ArrayList<>(List.of("message"));
        if (start == Start.PATTERN) {
            try {
                var compiled = Pattern.compile(pattern);
                var named = compiled.namedGroups();
                named.entrySet().stream().sorted(Map.Entry.comparingByValue()).forEach(e -> out.add(e.getKey()));
                int groups = compiled.matcher("").groupCount();
                for (int i = 1; i <= groups; i++) if (!named.containsValue(i)) out.add(Integer.toString(i));
            } catch (PatternSyntaxException notYet) {
                // Said beside the field.
            }
        }
        return out;
    }

    /** A value in one of the texts that neither this start nor the mod has, or empty. */
    String unknown(Names values) {
        // What an event we do not know brings is not known either.
        if (start == Start.EVENT && !event.isEmpty() && values.event(event).isEmpty()) return "";
        var known = fields(values);
        for (String action : TEXTS) {
            for (String name : Template.parse(text(action)).names()) {
                if (!known.contains(name) && values.value(name).isEmpty()) return name;
            }
        }
        for (String name : Template.parse(heading()).names()) {
            if (!known.contains(name) && values.value(name).isEmpty()) return name;
        }
        return "";
    }

    /** Something for each field, to show what the rule does without waiting for it. */
    Map<String, Object> example(Names names, Map<String, Object> last) {
        var out = new HashMap<String, Object>();
        for (String field : fields(names)) out.put(field, Samples.field(field));
        if (start == Start.CHAT) out.put("message", chat.strip());
        if (start == Start.PATTERN) out.put("message", "Example line");
        out.putAll(last);
        return out;
    }
}
