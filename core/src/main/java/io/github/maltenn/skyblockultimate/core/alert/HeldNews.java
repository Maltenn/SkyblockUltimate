package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * News that waits for the end of a run or a boss fight. It belongs to the profile and lives through warps, as a run
 * ends with one. Another profile or closing the game drops it: every feature that holds news also shows it on a card
 * or in a menu.
 */
final class HeldNews {
    static final String TITLE = "While you fought";
    /** Six seconds: it is several things at once. */
    static final int TICKS = 120;
    private static final int MOST = 20;
    private static final int NAMED = 3;
    private static final int WIDTH = 80;
    /** Checks, one a second, after a fight: drops and the score come first, and a sidebar can blink. */
    private static final int SETTLE = 3;
    /** The same in a lobby or in Limbo: the way back into SkyBlock can lead through there. */
    private static final int SETTLE_ELSEWHERE = 10;

    record Piece(String feature, String words, boolean sound) {
    }

    private final Kept<Map<String, Piece>> kept = new Kept<>(LinkedHashMap::new);
    private final Values values;
    private final Scheduler scheduler;
    private final Consumer<List<Piece>> tell;
    private Subscription watch;
    private int calm;

    HeldNews(Values values, Scheduler scheduler, Consumer<List<Piece>> tell) {
        this.values = values;
        this.scheduler = scheduler;
        this.tell = tell;
    }

    boolean hold(String feature, String key, String words, boolean sound) {
        if (!InFight.now(values)) return false;
        var pieces = kept.of(values);
        pieces.put(id(feature, key), new Piece(feature, words, sound));
        if (pieces.size() > MOST) pieces.remove(pieces.keySet().iterator().next());
        if (watch == null) {
            calm = 0;
            watch = scheduler.every(20, this::check);
        }
        return true;
    }

    void settled(String feature, String key) {
        if (watch == null) return;
        String id = id(feature, key);
        kept.of(values).keySet().removeIf(other -> other.equals(id) || other.startsWith(id + "/"));
    }

    private static String id(String feature, String key) {
        return feature + " " + key;
    }

    private void check() {
        var pieces = kept.of(values);
        if (!pieces.isEmpty()) {
            if (InFight.now(values)) {
                calm = 0;
                return;
            }
            boolean island = values.get(SkyblockValues.ISLAND).isPresent();
            // Between two islands, or the connection is gone: nobody would read it on the title screen.
            if (!island && values.get(SkyblockValues.LOBBY).isEmpty() && values.get(SkyblockValues.LIMBO).isEmpty()) return;
            if (++calm < (island ? SETTLE : SETTLE_ELSEWHERE)) return;
        }
        watch.close();
        watch = null;
        if (pieces.isEmpty()) return;
        List<Piece> news = List.copyOf(pieces.values());
        pieces.clear();
        tell.accept(news);
    }

    /** As many as fit, and how many more there are. */
    static String words(List<Piece> news) {
        var text = new StringBuilder(news.getFirst().words());
        int shown = 1;
        while (shown < Math.min(NAMED, news.size())
                && text.length() + news.get(shown).words().length() <= WIDTH) {
            text.append(" · ").append(news.get(shown++).words());
        }
        if (shown < news.size()) text.append(" · +").append(news.size() - shown).append(" more");
        return text.toString();
    }
}
