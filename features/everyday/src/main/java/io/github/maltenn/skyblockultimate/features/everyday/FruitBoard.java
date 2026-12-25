package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** Source: SkyHanni CarnivalFruitDigging.kt, UNVERIFIED geometry, counts and scoring. */
final class FruitBoard {
    enum Fruit {
        Bomb(0,10), Rum(0,5), Mango(300,10), Apple(100,8), Watermelon(100,4),
        Pomegranate(200,4), Coconut(200,3), Cherry(200,2), Durian(800,2), Dragonfruit(1200,1);

        final int points, count;
        Fruit(int points, int count) { this.points = points; this.count = count; }
        boolean edible() { return points > 0; }
    }

    static final int[][] NEAR = new int[49][];
    static {
        for (int i = 0; i < 49; i++) {
            int[] near = new int[8];
            int n = 0;
            for (int j = 0; j < 49; j++) {
                if (i != j && Math.abs(i%7-j%7) <= 1 && Math.abs(i/7-j/7) <= 1) near[n++] = j;
            }
            NEAR[i] = Arrays.copyOf(near, n);
        }
    }

    final Fruit[] cells = new Fruit[49];
    final boolean[] dug = new boolean[49], empty = new boolean[49];
    record Clue(int cell, int bombs, Fruit best, int[] neighbors) {}
    final List<Clue> clues = new ArrayList<>();
    int last = -1, digs, revision;

    static int index(Vec3 p) {
        return CarnivalGame.FRUIT.contains(p) ? (int)Math.floor(p.x())+112+7*((int)Math.floor(p.z())-19) : -1;
    }

    void change(BlockChanged event) {
        int i = index(event.position());
        if (i < 0 || event.position().y() != 72 || !"minecraft:sand".equals(event.from()) || empty[i]) return;
        if ("minecraft:sandstone".equals(event.to()) && digs < 15) {
            last = i;
            digs++;
            dug[i] = true;
        } else if (!"minecraft:sandstone_stairs".equals(event.to())) return;
        empty[i] = true;
        revision++;
    }

    void clue(int bombs, Fruit best) {
        if (last < 0) return;
        clues.add(new Clue(last, bombs, best, Arrays.stream(NEAR[last]).filter(i -> !empty[i]).toArray()));
        revision++;
    }

    void reveal(Vec3 position, String text) {
        int i = index(position);
        if (i < 0 || cells[i] != null) return;
        var m = CarnivalPatterns.FRUIT.compiled().matcher(text);
        if (!m.matches()) return;
        for (var fruit : Fruit.values()) if (fruit.name().equals(m.group("name"))) {
            cells[i] = fruit;
            revision++;
            return;
        }
    }

    int count(Fruit fruit, boolean dugOnly) {
        int n = 0;
        for (int i = 0; i < 49; i++) if (cells[i] == fruit && (!dugOnly || dug[i])) n++;
        return n;
    }

    int unique() {
        int n = 0;
        for (var f : Fruit.values()) if (f.edible() && count(f,true) > 0) n++;
        return n;
    }

    Fruit previous() { return last < 0 ? null : cells[last]; }
    double multiplier() { return previous() == Fruit.Pomegranate ? 1.5 : previous() == Fruit.Durian ? .5 : 1; }

    double points(Fruit fruit) {
        int extra = switch (fruit) {
            case Apple -> count(fruit,true)*100;
            case Cherry -> count(fruit,true)*300;
            default -> 0;
        };
        return (fruit.points + extra)*multiplier();
    }

    List<Shape> shapes(FruitSolver.Result result, boolean labels) {
        var shapes = new ArrayList<Shape>();
        for (int i = 0; i < 49; i++) {
            var box = Box.block(i%7-112,72,i/7+19);
            String text = "";
            if (result != null && i == result.pick()) {
                shapes.add(new Shape.Outline(box.grow(.01),0x6600ccff,true,false));
                text = "Use " + result.mode() + " · " + Math.round(result.bombs()[i]*100) + "% bomb";
            }
            if (labels) {
                if (cells[i] != null) text = cells[i].name();
                else if (!empty[i] && result != null && result.likely()[i] != null) text += " ~" + result.likely()[i];
                for (var clue : clues) if (clue.cell == i) {
                    text += " " + (clue.bombs >= 0 ? clue.bombs + " bombs" : clue.best == null ? "no fruit" : clue.best);
                }
            }
            if (!text.isEmpty()) shapes.add(new Shape.Label(box.center().add(0,.65,0),text.strip(),-1,false,false));
        }
        return shapes;
    }
}
