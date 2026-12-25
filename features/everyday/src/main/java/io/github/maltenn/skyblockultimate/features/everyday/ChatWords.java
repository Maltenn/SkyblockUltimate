package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Inline;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.ListEditor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The player's words in what other people write: coloured, and heard once. Reads the message only, so a
 * word never lights up inside a sender's name, a rank or a server line, and never in the player's own lines.
 */
@RegisterFeature(id = "everyday.chat_words", enabledByDefault = false)
public final class ChatWords implements Feature, ModCommands.Command {
    private static final String KEY = "everyday.chat_words.";
    /** Starts with the player's own name, so the switch alone does something. */
    public static final Setting<String> WORDS = Setting.text(KEY + "words", ChatWord.OWN).main();
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber(KEY + "cooldown", 10, 0, 300);
    public static final Setting<Boolean> SOUND = Setting.toggle(KEY + "sound", true);
    /** Fields: {@code word}, {@code sender}, {@code channel}, {@code message}. */
    public static final Id SEEN = Id.of("chat.word_seen");

    private record Found(ChatParts.Parts parts, ChatParts.Part body, List<ChatWordBook.Hit> hits) {}

    private Settings settings;
    private ListEditor editor;
    private Values values;
    private Party party;
    private Alerts alerts;
    private SoundLibrary library;
    private ChatWordBook book;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        editor = context.service(ListEditor.class);
        values = context.service(Values.class);
        party = context.service(Party.class);
        book = ChatWordBook.parse(settings.get(WORDS));
        var display = context.service(ChatDisplay.class);
        library = context.service(SoundLibrary.class);
        alerts = context.service(Alerts.class);
        var triggers = context.service(Triggers.class);
        var clock = context.service(InstantSource.class);
        var heard = new HashMap<String, Long>();

        context.own(settings.onChange(WORDS, saved -> {
            book = ChatWordBook.parse(saved);
            display.invalidate();
        }));
        context.own(display.add(context.featureId(), this::highlight));
        context.own(context.service(ChatFilter.class).onShown(context.featureId(), line -> {
            var found = find(line).orElse(null);
            if (found == null) return;
            long now = clock.millis();
            ChatWord ring = null;
            for (var hit : found.hits) {
                ChatWord word = hit.word();
                Long last = heard.get(word.text());
                if (last != null && now - last < settings.get(COOLDOWN) * 1000) continue;
                heard.put(word.text(), now);
                if (ring == null && !word.sound().equals(ChatWord.SILENT)) ring = word;
                var name = found.parts.find(ChatParts.Kind.NAME);
                triggers.fire(SEEN, Map.of("word", word.name(), "sender", line.substring(name.start(), name.end()),
                        "channel", found.parts.channel(), "message", line.substring(found.body.start(), found.body.end())));
            }
            // One line makes one sound, however many words are in it.
            if (ring != null && settings.get(SOUND)) {
                ring.choice().ifPresent(alerts::play);
            }
        }));
        context.own(context.service(ModCommands.class).add(context.featureId(), "words", this));
    }

    private Decision highlight(ChatDisplay.Line line) {
        var found = find(line.beforeLayout()).orElse(null);
        if (found == null) return Decision.KEEP;
        // Chat format keeps the message at the end of the line, whatever it does before it.
        String message = line.beforeLayout().substring(found.body.start(), found.body.end());
        if (!line.text().endsWith(message)) return Decision.KEEP;
        int base = line.text().length() - message.length();
        var runs = new ArrayList<Inline>();
        for (var hit : found.hits) runs.add(Inline.color(base + hit.start(), base + hit.end(), hit.word().rgb()));
        return Decision.inline(runs);
    }

    /** The words in what somebody else wrote. */
    private Optional<Found> find(String line) {
        if (book.words().isEmpty()) return Optional.empty();
        var parts = ChatParts.split(line, Islands.id(values.get(SkyblockValues.ISLAND).orElse(""))).orElse(null);
        if (parts == null || parts.channel().equals("private") && line.startsWith("To ")) return Optional.empty();
        var name = parts.find(ChatParts.Kind.NAME);
        var body = parts.find(ChatParts.Kind.MESSAGE);
        if (name == null || body == null) return Optional.empty();
        String own = party.localName().orElse("");
        if (line.substring(name.start(), name.end()).equalsIgnoreCase(own)) return Optional.empty();
        var hits = book.find(line.substring(body.start(), body.end()), parts.channel(), own);
        return hits.isEmpty() ? Optional.empty() : Optional.of(new Found(parts, body, hits));
    }

    @Override
    public List<String> suggest(String typed) {
        return List.of("edit", "add ", "remove ", "sound ", "list");
    }

    @Override
    public String run(String input) {
        String text = input.strip();
        int space = text.indexOf(' ');
        String action = (space < 0 ? text : text.substring(0, space)).toLowerCase(Locale.ROOT);
        String word = space < 0 ? "" : text.substring(space + 1).strip();
        var next = ChatWordBook.parse(settings.get(WORDS));
        switch (action) {
            case "edit" -> {
                if (!editor.open(new ChatWordList(settings, library.files(), alerts::play))) throw new IllegalArgumentException("The editor cannot open here");
                return "";
            }
            case "add" -> {
                var added = ChatWord.of(word);
                next.add(added);
                settings.set(WORDS, next.save());
                return "You will notice " + added.name();
            }
            case "remove" -> {
                if (!next.words().removeIf(w -> w.text().equalsIgnoreCase(word) || w.name().equalsIgnoreCase(word))) {
                    throw new IllegalArgumentException("No word \"" + word + "\". See /sbu words list");
                }
                settings.set(WORDS, next.save());
                return "Removed " + word;
            }
            case "sound" -> {
                String[] parts = word.split("\\s+(?=[^\"]*$)", 2);
                if (parts.length < 2) throw new IllegalArgumentException(
                        "Say the sound, then the word: /sbu words sound game:entity.cat.ambient carry");
                for (int i = 0; i < next.words().size(); i++) {
                    ChatWord w = next.words().get(i);
                    if (!w.text().equalsIgnoreCase(parts[1]) && !w.name().equalsIgnoreCase(parts[1])) continue;
                    var changed = new ChatWord(w.text(), w.rgb(), w.chats(), w.whole(), parts[0], w.volume(), w.on());
                    next.set(i, changed);
                    settings.set(WORDS, next.save());
                    changed.choice().ifPresent(alerts::play);
                    return w.name() + " now plays " + changed.sound();
                }
                throw new IllegalArgumentException("No word \"" + parts[1] + "\". See /sbu words list");
            }
            case "list" -> {
                if (next.words().isEmpty()) return "No words. Add one: /sbu words add carry";
                var out = new StringBuilder("Chat words");
                for (ChatWord w : next.words()) {
                    out.append('\n').append(w.name()).append(" · ").append(w.where()).append(w.on() ? "" : " · off");
                }
                return out.toString();
            }
            default -> throw new IllegalArgumentException("Add a word with /sbu words add carry, or see /sbu words list");
        }
    }
}
