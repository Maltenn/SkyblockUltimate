package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

record PickobulusModel(String mode, String area, boolean tunnels, boolean unrestricted) {
    // Skyblocker's throw and blast assumptions, pending a recording.
    static final double RAISE = .53625;
    static final int REACH = 20, LOW = 3, HIGH = 2;

    record Material(String name, int count) {}
    /** @param powder Mithril Powder without any perk or event, from Skyblocker's figures per block */
    record Estimate(long blocks, List<Material> materials, Long pity, long powder, List<Vec3> positions) {}

    static PickobulusModel at(String island, String area) {
        String mode = switch (Islands.id(island)) {
            case "gold_mine" -> "mining_1";
            case "deep_caverns" -> "mining_2";
            case "dwarven_mines" -> "mining_3";
            case "glacite_mineshafts" -> "mineshaft";
            default -> Islands.id(island);
        };
        return new PickobulusModel(mode, area,
                mode.equals("mining_3") && MiningPatterns.GLACITE.compiled().matcher(area).matches(),
                mode.equals("mineshaft") || mode.equals("crystal_hollows"));
    }

    private BlockTable.Row row(String id) {
        if (tunnels) {
            id = switch (id) {
                case "minecraft:infested_cobblestone" -> "minecraft:clay";
                case "minecraft:infested_stone", "minecraft:light_gray_carpet" -> "minecraft:stone";
                default -> id;
            };
        }
        return BlockTable.lookup(id, mode, area).orElse(null);
    }

    private static boolean breakable(String id) {
        return switch (id) {
            case "minecraft:air", "minecraft:cave_air", "minecraft:void_air", "minecraft:bedrock" -> false;
            default -> true;
        };
    }

    Estimate estimate(BlockCube cube, Map<String, Integer> weights) {
        var names = new HashMap<String, Integer>();
        var positions = new ArrayList<Vec3>();
        long pity = 0; // Blocks from a blast count half (docs/game/mining.md, SkyHanni).
        long powder = 0;
        for (var block : cube.visible()) {
            String id = block.block();
            if (!breakable(id)) continue;
            var row = row(id);
            if (row == null && !unrestricted) continue;
            positions.add(block.position());
            String name = row == null ? "Other" : row.name();
            names.merge(name, 1, Integer::sum);
            if (row != null) {
                powder += switch (row.name()) {
                    case "Gray Mithril" -> 1;
                    case "Green Mithril" -> 3;
                    case "Blue Mithril" -> 5;
                    default -> 0;
                };
            }
            if (tunnels && row != null) {
                pity += switch (row.category()) {
                    case MITHRIL -> weights.getOrDefault("Mithril", 0);
                    case GEMSTONE -> PityModel.gemWeight(weights, row.gem().orElseThrow());
                    default -> weights.getOrDefault(name, 0);
                };
            }
        }
        var materials = names.entrySet().stream().map(e -> new Material(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(Material::count).reversed().thenComparing(Material::name))
                .limit(3).toList();
        return new Estimate(positions.size(), materials, tunnels ? Math.ceilDiv(pity, 2) : null, powder, List.copyOf(positions));
    }
}
