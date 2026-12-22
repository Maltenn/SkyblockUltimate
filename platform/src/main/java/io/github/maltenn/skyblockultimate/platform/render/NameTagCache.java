package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Fixed-size open addressing avoids boxing an entity id in every frame. */
final class NameTagCache<T> {
    interface Codec<T> {
        boolean matches(T original, String plain);
        Tag flatten(int id, T original);
        T build(List<Span> spans);
    }

    private record Entry<T>(int id, Object name, T original, String plain, T result) {}

    private final Codec<T> codec;
    private final Function<Tag, Optional<Edit>> edit;
    private final PlayerRewriter players;
    private final Entry<?>[] slots = new Entry<?>[2048];
    private WeakReference<Object> world = new WeakReference<>(null);
    private long version;
    private int size;

    NameTagCache(Codec<T> codec, Function<Tag, Optional<Edit>> edit) {
        this.codec = codec;
        this.edit = edit;
        players = null;
    }

    NameTagCache(PlayerRewriter players, Codec<T> codec) {
        this.codec = codec;
        this.players = players;
        edit = null;
    }

    T lookup(Object level, long revision, int id, T name, T original) {
        return lookup(level, revision, id, name, original, null);
    }

    @SuppressWarnings("unchecked")
    T lookup(Object level, long revision, int id, Object name, T original, String profile) {
        if (version != revision || !world.refersTo(level)) {
            clear();
            version = revision;
            world = new WeakReference<>(level);
        }
        int index = id & (slots.length - 1);
        while (slots[index] != null && slots[index].id != id) {
            index = (index + 1) & (slots.length - 1);
        }
        Entry<T> old = (Entry<T>) slots[index];
        // Vanilla wraps the same custom name in a fresh display component.
        if (old != null && old.name == name && old.original.equals(original)
                && codec.matches(original, old.plain)) {
            return old.result == old.original ? original : old.result;
        }
        Tag tag = codec.flatten(id, original);
        Edit change = (players == null ? edit.apply(tag)
                : players.rewrite(new PlayerTag(id, profile, name.toString(), tag.plain(), tag.spans()))).orElse(null);
        T result = change == null ? original : change.hidden() ? null : codec.build(change.spans());
        if (old == null) {
            if (size == 1024) {
                clear();
                index = id & (slots.length - 1);
            }
            size++;
        }
        slots[index] = new Entry<>(id, name, original, tag.plain(), result);
        return result;
    }

    private void clear() {
        java.util.Arrays.fill(slots, null);
        size = 0;
    }
}
