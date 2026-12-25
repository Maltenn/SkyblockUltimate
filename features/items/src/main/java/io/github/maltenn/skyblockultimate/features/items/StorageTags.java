package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The player's own words for items, kept by SkyBlock id as {@code HYPERION=mage weapon,ROD_OF_THE_SEA=fishing set},
 * so a tag is on every copy of the item wherever it lies. Also the list behind {@code /sbu storage tags}.
 */
final class StorageTags implements EditList {
    static final int LIMIT = 200;
    private final Settings settings;
    private final Prices prices;
    /** Id in lower case to words in lower case, as the search asks for them. */
    private Map<String, String> byId = Map.of();

    StorageTags(Settings settings, Prices prices) {
        this.settings = settings;
        this.prices = prices;
        read();
    }

    /** Ids in upper case to their words, in the order they were added. What makes no sense is left out. */
    static Map<String, String> parse(String text) {
        var found = new LinkedHashMap<String, String>();
        for (String part : text.split(",")) {
            int at = part.indexOf('=');
            if (at <= 0 || found.size() >= LIMIT) continue;
            String id = part.substring(0, at).strip().toUpperCase(Locale.ROOT);
            String words = clean(part.substring(at + 1));
            if (id.matches("[A-Z0-9_:;]{1,80}") && !words.isEmpty()) found.put(id, words);
        }
        return found;
    }

    /** Lower case letters and digits with single spaces: nothing the list's own signs could be confused with. */
    static String clean(String words) {
        String text = words.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{Nd}]+", " ").strip();
        return text.length() > 60 ? text.substring(0, 60).strip() : text;
    }

    static String save(Map<String, String> tags) {
        return tags.entrySet().stream().map(entry -> entry.getKey() + "=" + entry.getValue()).collect(Collectors.joining(","));
    }

    void read() {
        var next = new LinkedHashMap<String, String>();
        parse(settings.get(StorageBrowser.TAGS)).forEach((id, words) -> next.put(id.toLowerCase(Locale.ROOT), words));
        byId = next;
    }

    /** @param id in lower case */
    String words(String id) {
        return byId.getOrDefault(id, "");
    }

    /** Sets the words of one item; no words take its tags away. */
    void set(String id, String words) {
        var tags = parse(settings.get(StorageBrowser.TAGS));
        String key = id.toUpperCase(Locale.ROOT);
        String text = clean(words);
        if (text.isEmpty()) tags.remove(key);
        else if (!tags.containsKey(key) && tags.size() >= LIMIT) throw new IllegalArgumentException("At most " + LIMIT + " tagged items");
        else tags.put(key, text);
        settings.set(StorageBrowser.TAGS, save(tags));
        read();
    }

    @Override public String title() { return "Item tags"; }
    @Override public String hint() { return "Give an item words of your own, the search finds it by them."; }

    @Override public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        parse(settings.get(StorageBrowser.TAGS)).forEach((id, words) -> entries.add(new Entry(id, AlertList.name(id, prices),
                words, "", true, 0, id, true, List.of(new Field("words", "Tags", Type.LINE, words, "fishing set")))));
        return entries;
    }

    @Override public void set(String id, String field, String value) {
        if (!field.equals("words") || !parse(settings.get(StorageBrowser.TAGS)).containsKey(id)) return;
        if (clean(value).isEmpty()) throw new IllegalArgumentException("type a word, or delete the entry");
        set(id, value);
    }

    @Override public void remove(String id) { set(id, ""); }

    @Override public List<Field> blank() {
        return List.of(new Field("item", "Item", Type.LINE, "", "Rod of the Sea"), new Field("words", "Tags", Type.LINE, "", "fishing set"));
    }

    @Override public String add(Map<String, String> values) {
        if (values.getOrDefault("item", "").isBlank()) throw new IllegalArgumentException("type the item's name");
        String id = AlertList.item(values.getOrDefault("item", ""), prices);
        if (clean(values.getOrDefault("words", "")).isEmpty()) throw new IllegalArgumentException("type a word to find it by");
        set(id, values.get("words"));
        return id;
    }
}
