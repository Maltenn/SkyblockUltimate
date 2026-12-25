package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Chat words for the editor ({@code /sbu words edit}). A word goes by its place in the list. */
public final class ChatWordList implements EditList {
    private static final List<Option> SOUNDS = List.of(new Option(ChatWord.SILENT, "No sound"), new Option("ping", "Ping"),
            new Option("bell", "Bell"), new Option("level_up", "Level up"), new Option("rare", "Rare"),
            new Option("warning", "Warning"), new Option("huge", "Huge"), new Option("mob", "Mob"), new Option("coins", "Coins"),
            game("entity.cat.ambient"), game("entity.villager.yes"), game("entity.chicken.egg"), game("entity.item.pickup"),
            game("entity.experience_orb.pickup"), game("block.note_block.pling"), game("block.amethyst_block.chime"),
            game("block.anvil.land"));
    private final Settings settings;
    private final List<String> files;
    private final Consumer<SoundChoice> player;

    /**
     * @param files the player's own sound files
     * @param player lets a sound be heard when it is chosen
     */
    public ChatWordList(Settings settings, List<String> files, Consumer<SoundChoice> player) {
        this.settings = settings;
        this.files = List.copyOf(files);
        this.player = player;
    }

    private static Option game(String id) {
        return new Option(new SoundChoice(SoundChoice.Kind.GAME, id, 1, 1).spec(), SoundRule.name(id));
    }

    /** The usual ones, the player's files, and what the word has now when it is neither. */
    private List<Option> sounds(String now) {
        var all = new ArrayList<>(SOUNDS);
        for (String file : files) {
            try {
                all.add(new Option(new SoundChoice(SoundChoice.Kind.FILE, file, 1, 1).spec(), file));
            } catch (IllegalArgumentException unusable) {
                // A name the mod cannot write down.
            }
        }
        if (all.stream().noneMatch(o -> o.value().equals(now))) {
            all.add(new Option(now, now.startsWith("game:") ? SoundRule.name(now.substring(5)) : now));
        }
        return all;
    }

    @Override public String title() { return "Chat words"; }
    @Override public String hint() { return "Which word do you want to notice?"; }

    private ChatWordBook book() { return ChatWordBook.parse(settings.get(ChatWords.WORDS)); }
    private void save(ChatWordBook book) { settings.set(ChatWords.WORDS, book.save()); }

    @Override public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        for (ChatWord w : book().words()) {
            var fields = new ArrayList<Field>();
            if (!w.own()) fields.add(new Field("text", "Word", Type.LINE, w.text()));
            fields.add(new Field("colour", "Color", Type.COLOR, String.format(Locale.ROOT, "%06X", w.rgb())));
            fields.add(new Field("chats", "Chats", Type.LINE, w.where(), "all, or party, guild"));
            fields.add(Field.onOff("whole", "Whole word", w.whole()));
            fields.add(new Field("sound", "Sound", Type.CHOICE, w.sound(), sounds(w.sound())));
            fields.add(new Field("volume", "Volume", Type.PERCENT, "" + w.volume()));
            fields.add(Field.onOff("on", "In use", w.on()));
            entries.add(new Entry("" + entries.size(), w.name(), w.where().equals("all") ? "All chats" : "In " + w.where(),
                    "", true, 0xFF000000 | w.rgb(), "", w.on(), fields));
        }
        return entries;
    }

    @Override public void set(String id, String field, String value) {
        var book = book();
        int at = Integer.parseInt(id);
        if (at >= book.words().size()) return;
        ChatWord w = book.words().get(at);
        String text = value.strip();
        boolean yes = text.equals("true");
        book.set(at, switch (field) {
            case "text" -> new ChatWord(text, w.rgb(), w.chats(), w.whole(), w.sound(), w.volume(), w.on());
            case "colour" -> new ChatWord(w.text(), text.isEmpty() ? ChatWord.COLOUR
                    : Integer.parseUnsignedInt(text.startsWith("#") ? text.substring(1) : text, 16), w.chats(),
                    w.whole(), w.sound(), w.volume(), w.on());
            case "chats" -> new ChatWord(w.text(), w.rgb(), ChatWord.chats(text), w.whole(), w.sound(), w.volume(), w.on());
            case "whole" -> new ChatWord(w.text(), w.rgb(), w.chats(), yes, w.sound(), w.volume(), w.on());
            case "sound" -> new ChatWord(w.text(), w.rgb(), w.chats(), w.whole(), text, w.volume(), w.on());
            case "volume" -> new ChatWord(w.text(), w.rgb(), w.chats(), w.whole(), w.sound(), Integer.parseInt(text), w.on());
            case "on" -> new ChatWord(w.text(), w.rgb(), w.chats(), w.whole(), w.sound(), w.volume(), yes);
            default -> w;
        });
        save(book);
        if (field.equals("sound") || field.equals("volume")) book.words().get(at).choice().ifPresent(player);
    }

    @Override public void remove(String id) {
        var book = book();
        int at = Integer.parseInt(id);
        if (at >= book.words().size()) return;
        book.words().remove(at);
        save(book);
    }

    @Override public List<Field> blank() {
        return List.of(new Field("text", "Word", Type.LINE, "", "Such as carry, or " + ChatWord.OWN + " for your name"));
    }

    @Override public String add(Map<String, String> values) {
        var book = book();
        book.add(ChatWord.of(values.get("text")));
        save(book);
        return "" + (book.words().size() - 1);
    }
}
