package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import java.util.function.*;

/** Source: SkyHanni CarnivalZombieShootout and Skyblocker ZombieShootout, UNVERIFIED. */
final class ShootoutMarks {
    enum Type {
        LEATHER("leather",30,8,0xffae7147), IRON("iron",50,7,0xffd6dce0),
        GOLD("golden",80,6,0xffffda37), DIAMOND("diamond",120,5,0xff46e7fb);
        final String material;
        final int points, life, color;
        Type(String material, int points, int life, int color) {
            this.material = material;
            this.points = points;
            this.life = life;
            this.color = color;
        }
    }

    static Type type(List<String> slots) {
        for (int i = 0; i < Math.min(2, slots.size()); i++) {
            for (Type t : Type.values()) {
                if (slots.get(i).equals("minecraft:" + t.material + (i == 0 ? "_helmet" : "_chestplate"))) return t;
            }
        }
        return null;
    }

    static final List<Vec3> LAMPS = List.of(new Vec3(-96,76,61), new Vec3(-99,77,62), new Vec3(-102,75,62),
            new Vec3(-106,77,61), new Vec3(-109,75,60), new Vec3(-112,76,58), new Vec3(-115,77,55),
            new Vec3(-117,76,52), new Vec3(-118,76,49), new Vec3(-119,75,45), new Vec3(-119,77,42),
            new Vec3(-118,76,39));
    private final Map<Integer,Long> first = new HashMap<>();
    private final Map<Vec3,Long> lamps = new HashMap<>();
    int earlyExtinctions;
    long nextChange;

    static int tint(long millis, int life) {
        return millis*3 > life*2000L ? 0xff60ed85 : millis*3 > life*1000L ? 0xffffd544 : 0xffff5151;
    }

    List<Shape> shapes(long now, Vec3 feet, List<BodySeen> bodies, IntFunction<List<String>> armor,
                       Function<Vec3,Optional<Boolean>> lit) {
        var out = new ArrayList<Shape>();
        nextChange = Long.MAX_VALUE;
        for (var p : LAMPS) {
            var state = lit.apply(p);
            if (state.isEmpty()) continue;
            if (!state.get()) {
                Long start = lamps.remove(p);
                if (start != null && now-start < 5500) earlyExtinctions++;
                continue;
            }
            long left = 6000 - (now - lamps.computeIfAbsent(p, ignored -> now));
            out.add(new Shape.Outline(new Box(p,p.add(1,1,1)).grow(.01),0xffff4040,false,false));
            if (left > 0) out.add(label(now,p.add(.5,1.2,.5),left,6));
        }
        Set<Integer> present = new HashSet<>();
        for (var body : bodies) {
            if (!"minecraft:zombie".equals(body.type()) || feet.distanceTo(body.position()) > 50) continue;
            Type t = type(armor.apply(body.id()));
            if (t == null) continue;
            present.add(body.id());
            long left = t.life*1000L - (now-first.computeIfAbsent(body.id(), ignored -> now));
            if (left <= 0 || out.size() > 58) continue;
            out.add(new Shape.Outline(body.box(),t.color,false,false));
            out.add(label(now,body.position().add(0,2.2,0),left,t.life));
        }
        first.keySet().retainAll(present);
        return out;
    }

    private Shape label(long now, Vec3 p, long left, int life) {
        nextChange = Math.min(nextChange, now + (left-1)%1000 + 1);
        for (int third = 1; third <= 2; third++) {
            long threshold = life*1000L*third/3;
            if (left > threshold) nextChange = Math.min(nextChange, now + left-threshold);
        }
        return new Shape.Label(p,(left+999)/1000 + "s",tint(left,life),false,false);
    }
}
