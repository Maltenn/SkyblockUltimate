package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

/** One server's observations. A null change means no edge for rules or alerts. */
final class BossClock {
    static final String BROOD = "Broodmother";
    static final String PROTECTOR = "Protector";
    static final String DRAGON = "Dragon";
    static final String ARACHNE = "Arachne";

    enum Edge { SPAWNING, SPAWNED, KILLED }
    record Change(String boss, Edge edge, long seconds) {}
    record Window(long earliest, long latest) {}

    // She is back 2.5 minutes after her death since 0.27.2 (docs/game/guides/bestiary.md, and SkyHanni counts the same).
    // How that splits into stages is an estimate, pending full live cycles.
    static final Map<String, Window> WINDOWS = Map.of(
            "slain", new Window(120, 150), "dormant", new Window(90, 120),
            "soon", new Window(60, 90), "awakening", new Window(30, 60),
            "imminent", new Window(0, 30));
    private static final int CALLING = 20;
    private static final int CRYSTAL = 40;
    /** Her ten minutes and a margin, as on her own card. Nothing says for certain that she left. */
    private static final int ARACHNE_STAY = 660;

    private String brood;
    private Instant broodAt;
    private boolean warned;
    private long previousLatest;
    private String protector;
    private Instant protectorAt;
    private String dragon;
    private long eyes;
    private String kind = "";
    private Instant dragonAt;
    private boolean dragonAnnounced;
    private String arachne;
    private Instant arachneAt;
    private boolean arachneConfirmed;

    String broodStage() { return brood; }
    /** Null while it rests: nothing to show yet. */
    String protectorStage() { return "0".equals(protector) ? null : protector; }
    String dragonState() { return dragon; }
    long eyes() { return eyes; }
    String kind() { return kind; }
    String arachneState() { return arachne; }

    private static long elapsed(Instant start, Instant now) {
        return start == null ? 0 : Math.max(0, Duration.between(start, now).getSeconds());
    }

    Window window(Instant now) {
        if (brood == null || "alive".equals(brood)) return null;
        Window bounds = WINDOWS.get(brood);
        long age = elapsed(broodAt, now);
        return new Window(Math.max(0, bounds.earliest - age), Math.max(0, bounds.latest - age));
    }

    Change brood(String word, Instant now, long remind) {
        String stage = word.toLowerCase(Locale.ROOT).replace("!", "");
        if (stage.equals(brood) || (!WINDOWS.containsKey(stage) && !stage.equals("alive"))) return null;
        boolean wasAlive = "alive".equals(brood);
        long age = elapsed(broodAt, now);
        if (wasAlive && stage.equals("imminent") && age <= 10) return null;
        boolean first = brood == null;
        brood = stage;
        broodAt = now;
        if (stage.equals("alive")) {
            warned = false;
            return first ? null : new Change(BROOD, Edge.SPAWNED, 0);
        }
        previousLatest = WINDOWS.get(stage).latest;
        if (stage.equals("slain")) {
            warned = false;
            return first ? null : new Change(BROOD, Edge.KILLED, wasAlive ? age : 0);
        }
        if (!warned && (stage.equals("imminent") || (!first && previousLatest <= remind))) {
            warned = true;
            return new Change(BROOD, Edge.SPAWNING, previousLatest);
        }
        return null;
    }

    Change protector(String word, Instant now) {
        String normalized = word.toLowerCase(Locale.ROOT).replace("!", "");
        String stage = switch (normalized) {
            case "1", "2", "3", "4", "5" -> normalized;
            // The game's own words, in the order ProtectorStage uses: each 1,000 Zealots move it one word on.
            case "resting" -> "0";
            case "dormant" -> "1";
            case "agitated" -> "2";
            case "disturbed" -> "3";
            case "imminent", "awakening" -> "imminent";
            case "alive", "summoned" -> "alive";
            default -> null;
        };
        if (stage == null || stage.equals(protector)) return null;
        String old = protector;
        protector = stage;
        long age = elapsed(protectorAt, now);
        protectorAt = now;
        if (stage.equals("alive")) return old == null ? null : new Change(PROTECTOR, Edge.SPAWNED, 0);
        if (stage.equals("imminent")) return new Change(PROTECTOR, Edge.SPAWNING, 0);
        if ("alive".equals(old) || "imminent".equals(old)
                || (old != null && stage.compareTo(old) < 0)) {
            return new Change(PROTECTOR, Edge.KILLED, "alive".equals(old) ? age : 0);
        }
        return null;
    }

    Change eyes(long count) {
        if (count < 0 || count > 8 || "alive".equals(dragon)
                || ("spawning".equals(dragon) && count < 8)) return null;
        boolean fresh = !"spawning".equals(dragon);
        eyes = count;
        dragon = count == 8 ? "spawning" : "waiting";
        return count == 8 && fresh ? new Change(DRAGON, Edge.SPAWNING, 0) : null;
    }

    Change dragonSpawn(String type, Instant now, boolean fromTab) {
        if (!type.isEmpty() && !dragonAnnounced) kind = type;
        if (!"alive".equals(dragon)) dragonAt = now;
        dragon = "alive";
        eyes = 8;
        // The tab can arrive first or already show an ongoing fight when joining.
        if (fromTab || dragonAnnounced) return null;
        dragonAnnounced = true;
        return new Change(DRAGON, Edge.SPAWNED, 0);
    }

    Change dragonDown(Instant now) {
        if ("down".equals(dragon)) return null;
        dragon = "down";
        eyes = 0;
        kind = "";
        long age = elapsed(dragonAt, now);
        dragonAt = null;
        dragonAnnounced = false;
        return new Change(DRAGON, Edge.KILLED, age);
    }

    Change summon(boolean crystal, Instant now) {
        // Nobody can summon her while she is here, so a finished summon also ends a fight whose end went unseen.
        if ("summoning".equals(arachne)) return null;
        int seconds = crystal ? CRYSTAL : CALLING;
        arachne = "summoning";
        arachneAt = now.plusSeconds(seconds);
        arachneConfirmed = false;
        return new Change(ARACHNE, Edge.SPAWNING, seconds);
    }

    Long arachneSeconds(Instant now) {
        return "summoning".equals(arachne) ? elapsed(now, arachneAt) : null;
    }

    Change arachneSpawn(Instant now) {
        // Arachne talks through the whole fight, so a player who arrives mid-fight still sees it as alive.
        if (arachneConfirmed || "down".equals(arachne)) return null;
        arachneConfirmed = true;
        arachne = "alive";
        arachneAt = now;
        return new Change(ARACHNE, Edge.SPAWNED, 0);
    }

    Change arachneDown(Instant now) {
        if ("down".equals(arachne)) return null;
        long age = arachneAt == null ? 0 : elapsed(arachneAt, now);
        arachne = "down";
        arachneAt = now;
        arachneConfirmed = false;
        return new Change(ARACHNE, Edge.KILLED, age);
    }

    /** She left without a defeat. */
    Change arachneGone() {
        arachne = null;
        arachneAt = null;
        arachneConfirmed = false;
        return null;
    }

    Change tick(Instant now, long remind) {
        if ("summoning".equals(arachne) && !now.isBefore(arachneAt)) {
            arachne = "alive"; // Estimate only. Wait for boss chat before announcing a spawn.
        } else if ("down".equals(arachne) && elapsed(arachneAt, now) >= 60) {
            arachne = null;
        } else if ("alive".equals(arachne) && elapsed(arachneAt, now) >= ARACHNE_STAY) {
            arachneGone();
        }
        Window remaining = window(now);
        if (remaining != null) {
            boolean crossed = previousLatest > remind && remaining.latest <= remind;
            previousLatest = remaining.latest;
            if (!warned && crossed) {
                warned = true;
                return new Change(BROOD, Edge.SPAWNING, remaining.latest);
            }
        }
        return null;
    }

    String next(Instant now) {
        Window remaining = window(now);
        Long summon = arachneSeconds(now);
        if (summon != null && (remaining == null || summon <= remaining.latest)) return ARACHNE;
        if (remaining != null) return BROOD;
        // Kill and eye progress have no time unit. Prefer a final signal, then fraction complete.
        if ("spawning".equals(dragon)) return DRAGON;
        if ("imminent".equals(protector)) return PROTECTOR;
        boolean progressing = "waiting".equals(dragon) && eyes > 0;
        if (protectorStage() != null && !"alive".equals(protector)
                && (!progressing || Integer.parseInt(protector) * 8 >= eyes * 5)) return PROTECTOR;
        return progressing ? DRAGON : null;
    }
}
