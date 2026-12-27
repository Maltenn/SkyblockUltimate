package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.features.everyday.HeardSounds.Heard;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Consumer;

/**
 * The sounds the player turned down, then the ones just heard, for the editor ({@code /sbu mute}). What was heard is
 * read once, on opening, so nothing moves under the mouse while the game goes on playing.
 */
public final class MuteList implements EditList {
    private static final class Row {
        private final String key;
        private final Heard heard;
        private SoundRule rule;

        private Row(String key, SoundRule rule, Heard heard) {
            this.key = key;
            this.rule = rule;
            this.heard = heard;
        }

        private boolean quiet() { return rule.percent() < 100; }
    }

    private final Settings settings;
    private final long opened;
    private final Consumer<SoundChoice> player;
    private final List<Row> rows = new ArrayList<>();
    private int next;

    /** Only what is turned down, as the settings screen opens it. */
    public MuteList(Settings settings, Consumer<SoundChoice> player) {
        this(settings, List.of(), 0, player);
    }

    /** @param player plays a sound at the level just chosen, so the player hears what is left of it */
    MuteList(Settings settings, List<Heard> heard, long now, Consumer<SoundChoice> player) {
        this.player = player;
        this.settings = settings;
        this.opened = now;
        for (var rule : SoundRule.parse(settings.get(MuteSounds.RULES))) {
            row(rule, heard.stream().filter(h -> h.id().equals(rule.id())).findFirst().orElse(null));
        }
        for (var sound : heard) {
            // One pitch or one island turned down leaves the rest of the sound to choose from.
            if (rows.stream().noneMatch(r -> r.quiet() && r.rule.id().equals(sound.id())
                    && r.rule.pitch().isEmpty() && r.rule.island().isEmpty())) {
                row(new SoundRule(sound.id(), OptionalDouble.empty(), "", 100), sound);
            }
        }
    }

    private Row row(SoundRule rule, Heard heard) {
        var row = new Row("sound " + next++, rule, heard);
        rows.add(row);
        return row;
    }

    @Override public String title() { return "Sounds"; }
    @Override public String hint() { return "Use /sbu mute right after you hear it. The mod's own sounds: /sbu recent"; }

    @Override public List<Entry> entries() {
        return rows.stream().map(row -> new Entry(row.key, SoundRule.name(row.rule.id()), detail(row), true, fields(row))).toList();
    }

    private String detail(Row row) {
        var parts = new ArrayList<String>();
        if (row.quiet()) parts.add(SoundRule.loudness(row.rule.percent()));
        if (row.heard != null) {
            long seconds = Math.max(0, opened - row.heard.at()) / 1000;
            parts.add((seconds < 60 ? seconds + " s" : seconds / 60 + " min") + " ago");
            if (row.heard.count() > 1) parts.add(row.heard.count() + " times");
        }
        return String.join(" · ", parts);
    }

    private static List<Field> fields(Row row) {
        var fields = new ArrayList<Field>();
        fields.add(new Field("level", "Volume", Type.CHOICE, Integer.toString(row.rule.percent()),
                SoundRule.LEVELS.stream().map(p -> new Option(Integer.toString(p), SoundRule.loudness(p))).toList()));
        var pitches = new ArrayList<Option>();
        pitches.add(new Option("", "Every"));
        if (row.heard != null) row.heard.pitches().forEach(p -> pitch(pitches, p));
        row.rule.pitch().ifPresent(p -> pitch(pitches, p));
        if (pitches.size() > 1) {
            var chosen = row.rule.pitch();
            fields.add(new Field("pitch", "Pitch", Type.CHOICE,
                    chosen.isEmpty() ? "" : Double.toString(chosen.getAsDouble()), pitches));
        }
        var places = new ArrayList<Option>();
        places.add(new Option("", "Everywhere"));
        if (row.heard != null) place(places, row.heard.island());
        place(places, row.rule.island());
        if (places.size() > 1) fields.add(new Field("island", "Where", Type.CHOICE, row.rule.island(), places));
        return fields;
    }

    private static void pitch(List<Option> options, double pitch) {
        String value = Double.toString(pitch);
        if (options.stream().noneMatch(o -> o.value().equals(value))) {
            options.add(new Option(value, String.format(Locale.ROOT, "%.2f", pitch)));
        }
    }

    private static void place(List<Option> options, String island) {
        if (options.stream().noneMatch(o -> o.value().equals(island))) options.add(new Option(island, SoundRule.words(island)));
    }

    private Row find(String id) {
        return rows.stream().filter(r -> r.key.equals(id)).findFirst().orElse(null);
    }

    @Override public void set(String id, String field, String value) {
        var row = find(id);
        if (row == null) return;
        var old = row.rule;
        var changed = switch (field) {
            case "level" -> new SoundRule(old.id(), old.pitch(), old.island(), Integer.parseInt(value));
            case "pitch" -> new SoundRule(old.id(), value.isEmpty() ? OptionalDouble.empty()
                    : OptionalDouble.of(Double.parseDouble(value)), old.island(), old.percent());
            case "island" -> new SoundRule(old.id(), old.pitch(), value, old.percent());
            default -> old;
        };
        if (changed.percent() < 100 && !row.quiet()) room();
        row.rule = changed;
        save();
        // Our own sounds pass every rule, so the new level is set here.
        if (field.equals("island") || changed.percent() == 0) return;
        double pitch = changed.pitch().orElse(row.heard == null || row.heard.pitches().isEmpty() ? 1
                : row.heard.pitches().iterator().next());
        player.accept(new SoundChoice(SoundChoice.Kind.GAME, changed.id(), changed.percent() / 100.0, pitch));
    }

    private void room() {
        if (rows.stream().filter(Row::quiet).count() >= SoundRule.MOST) {
            throw new IllegalArgumentException("at most " + SoundRule.MOST + " sounds");
        }
    }

    private void save() {
        settings.set(MuteSounds.RULES, SoundRule.save(rows.stream().map(r -> r.rule).toList()));
    }

    @Override public boolean removable(String id) {
        var row = find(id);
        return row != null && row.quiet();
    }

    @Override public void remove(String id) {
        if (!removable(id)) return;
        rows.remove(find(id));
        save();
    }

    @Override public List<Field> blank() {
        return List.of(new Field("sound", "Sound", Type.LINE, "", "entity.bat.ambient"));
    }

    @Override public String add(Map<String, String> values) {
        String sound = SoundRule.sound(values.get("sound"));
        room();
        var row = row(new SoundRule(sound, OptionalDouble.empty(), "", 0), null);
        save();
        return row.key;
    }
}
