package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.*;

/** Source: SkyHanni CarnivalFruitDigging and Skyblocker CatchAFish / ZombieShootout, UNVERIFIED bounds. */
enum CarnivalGame {
    FRUIT("Fruit Digging", "minecraft:sand", CarnivalPatterns.FRUIT_START, -112,72,19,-106,76,25),
    FISH("Catch a Fish", "minecraft:cod", null, -87,65,25,-69,84,52),
    SHOOT("Zombie Shootout", "minecraft:arrow", CarnivalPatterns.SHOOTOUT_START, -102,70,43,-100,75,45);

    final String title;
    final String item;
    final TextPattern start;
    final Box box;

    CarnivalGame(String title, String item, TextPattern start, int x,int y,int z,int a,int b,int c) {
        this.title = title;
        this.item = item;
        this.start = start;
        box = new Box(new Vec3(x,y,z), new Vec3(a+1,b+1,c+1));
    }

    boolean contains(Vec3 p) {
        return p.x() >= box.min().x() && p.y() >= box.min().y() && p.z() >= box.min().z()
                && p.x() < box.max().x() && p.y() < box.max().y() && p.z() < box.max().z();
    }

    static CarnivalGame named(String title) {
        for (var game : values()) if (game.title.equals(title)) return game;
        return null;
    }
}
