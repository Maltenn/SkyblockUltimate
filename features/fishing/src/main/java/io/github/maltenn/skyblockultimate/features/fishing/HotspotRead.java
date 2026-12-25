package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class HotspotRead {
    record Bonus(String stat, String name, String amount) {
        static final Bonus UNKNOWN = new Bonus("unknown", "Hotspot", "");

        String label() {
            return amount.isEmpty() ? name : name + " +" + amount;
        }

        String card(boolean sinker) {
            if (!sinker || amount.isEmpty()) return label();
            return name + " +" + new BigDecimal(amount).multiply(BigDecimal.TWO).stripTrailingZeros()
                    .toPlainString() + " (Sinker)";
        }
    }

    static Bonus parse(String line) {
        var match = HotspotPatterns.BONUS.compiled().matcher(line);
        if (match.matches()) {
            String n = match.group("amount");
            return switch (match.group("stat")) {
                case "Fishing Speed" -> new Bonus("fishing_speed", "Fishing Speed", n);
                case "Sea Creature Chance" -> new Bonus("sea_creature_chance", "Sea Creature Chance", n);
                case "Double Hook Chance" -> new Bonus("double_hook", "Double Hook", n);
                case "Treasure Chance" -> new Bonus("treasure", "Treasure", n);
                case "Trophy Chance", "Trophy Fish Chance" -> new Bonus("trophy", "Trophy", n);
                default -> Bonus.UNKNOWN;
            };
        }
        var shard = HotspotPatterns.SHARD.compiled().matcher(line);
        return shard.matches() ? new Bonus("shard", shard.group("shard") + " Shard", "") : Bonus.UNKNOWN;
    }

    static final class Spot {
        final int id;
        HotspotRing ring = new HotspotRing();
        Vec3 position;
        Bonus bonus = Bonus.UNKNOWN;
        boolean pendingSpawn;
        boolean fresh = true;
        private boolean present;
        private long missing = -1;
        private boolean near;
        private NameTag paired;

        Spot(NameTag tag, boolean spawn) {
            id = tag.id();
            position = tag.position();
            pendingSpawn = spawn;
        }

        double edge(Vec3 bobber, int cap) {
            if (Math.abs(bobber.y() - ring.surface(position.y() - 1)) > 3) return Double.POSITIVE_INFINITY;
            return HotspotRing.horizontal(position, bobber) - (ring.radius() > 0 ? ring.radius() : cap);
        }

        void pair(List<NameTag> candidates) {
            double best = Double.POSITIVE_INFINITY;
            for (var line : candidates) {
                Vec3 p = line.position();
                double dy = position.y() - p.y();
                boolean aligned = Math.abs(p.x() - position.x()) <= .15 && Math.abs(p.z() - position.z()) <= .15
                        && dy >= 0 && dy <= 1.2;
                double distance = position.distanceTo(p);
                if (!aligned && distance > 1) continue;
                double score = distance + (aligned ? 0 : 2) + (line.id() == id + 1 ? 0 : 4);
                if (score >= best) continue;
                Bonus value = paired != null && paired.id() == line.id() && paired.text().equals(line.text())
                        ? bonus : parse(line.text());
                if (value == Bonus.UNKNOWN) continue;
                best = score;
                paired = line;
                bonus = value;
            }
        }
    }

    final List<Spot> live = new ArrayList<>();
    final List<Spot> gone = new ArrayList<>();
    private final Set<Integer> known = new HashSet<>();
    private final Set<Integer> announcedGone = new HashSet<>();
    private final List<NameTag> candidates = new ArrayList<>();
    private boolean baseline = true;
    /** The pink this server draws its rings with, -1 while only other dust came. */
    private int dust = -1;

    boolean goneOnce(Spot spot) {
        return gone.contains(spot) && announcedGone.add(spot.id);
    }

    boolean update(List<NameTag> tags, Vec3 player, long now) {
        gone.clear();
        candidates.clear();
        for (var spot : live) {
            spot.present = false;
            spot.fresh = false;
        }
        for (var tag : tags) {
            String text = tag.text().strip();
            if (!text.equals("HOTSPOT")) {
                if (text.startsWith("+") || text.startsWith("Chance of ")) candidates.add(tag);
                continue;
            }
            Spot current = null;
            for (var spot : live) if (spot.id == tag.id()) current = spot;
            if (current == null) {
                if (!HotspotPatterns.TAG.compiled().matcher(tag.text()).matches()) continue;
                boolean first = known.add(tag.id());
                current = new Spot(tag, first && !baseline && player.distanceTo(tag.position()) <= 32);
                current.fresh = first;
                live.add(current);
            }
            current.position = tag.position();
            current.present = true;
            current.missing = -1;
        }
        for (int i = live.size() - 1; i >= 0; i--) {
            Spot spot = live.get(i);
            if (spot.present) {
                spot.pair(candidates);
            } else {
                if (spot.missing < 0) {
                    spot.missing = now;
                    spot.near = player.distanceTo(spot.position) <= 40;
                }
                if (now - spot.missing >= 1000) {
                    live.remove(i);
                    if (spot.near && player.distanceTo(spot.position) <= 40) gone.add(spot);
                }
            }
        }
        boolean initial = baseline;
        baseline = false;
        return initial;
    }

    /** RGB of the rings' own dust, -1 while unknown. */
    int dust() { return dust; }

    /**
     * Pink dust is the ring's. Another colour is somebody's pet or armor, but counts for as long as no pink came:
     * should the server change the colour, the rings are still read.
     */
    void particle(Vec3 p, int cap, int color) {
        if (HotspotRing.pink(color)) {
            if (dust < 0) {
                dust = color;
                for (var spot : live) spot.ring = new HotspotRing();
            }
        } else if (dust >= 0 && color >= 0) return;
        particle(p, cap);
    }

    void particle(Vec3 p, int cap) {
        Spot closest = null;
        double best = cap + .5;
        for (int i = 0; i < live.size(); i++) {
            Spot spot = live.get(i);
            double distance = HotspotRing.horizontal(p, spot.position);
            if (distance <= best) {
                closest = spot;
                best = distance;
            }
        }
        if (closest != null) closest.ring.vote(best, p.y(), cap);
    }
}
