package com.gctn.ingameinfoxmlnirvana.client;

import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.net.InetSocketAddress;

final class ClientTags {
    private ClientTags() {}

    static void register(TagCatalog catalog) {
        formatting(catalog.group("formatting"));
        mouse(catalog.group("mouseover"));
        Runtime runtime = Runtime.getRuntime();
        var misc = catalog.group("misc");
        misc.add("memmax", f -> runtime.maxMemory());
        misc.add("memtotal", f -> runtime.totalMemory());
        misc.add("memfree", f -> runtime.freeMemory());
        misc.add("memused", f -> runtime.totalMemory() - runtime.freeMemory());
        misc.add("fps", f -> f.mc.getFps());
        misc.add("resourcepack", f -> f.mc.getResourcePackRepository().getSelectedIds().stream()
                .filter(name -> name.startsWith("file/")).map(name -> name.substring(5)).findFirst().orElse("vanilla"));
        misc.add("entitiesrendered", f -> f.mc.levelRenderer.renderedEntities);
        misc.add("entitiestotal", f -> f.level.getEntityCount());
        misc.add("loadedchunks", f -> f.level.getChunkSource().getLoadedChunksCount());
        misc.add("server", f -> {
            int port = serverPort(f);
            String host = serverName(f);
            if (port == -1 || port == 25565) return host;
            return (host.contains(":") ? "[" + host + "]" : host) + ":" + port;
        });
        misc.add("servername", ClientTags::serverName);
        misc.add("serverip", f -> {
            var remote = f.player.connection.getConnection().getRemoteAddress();
            if (remote instanceof InetSocketAddress address) {
                return address.isUnresolved() ? address.getHostString() : address.getAddress().getHostAddress();
            }
            return "127.0.0.1";
        });
        misc.add("serverport", ClientTags::serverPort);
        misc.add("ping", ClientTags::ping);
        misc.add("pingicon", f -> f.addIcon(HudIcon.ping(ping(f))));

        var nearby = catalog.group("nearbyplayer");
        nearby.indexed("nearbyplayername", 16, (f, i) -> f.nearby(i) == null ? "" : f.nearby(i).getDisplayName().getString());
        nearby.indexed("nearbyplayerdistance", 16, (f, i) -> f.nearby(i) == null ? "-1" : Frame.decimal(f.nearby(i).distanceTo(f.player)));
        nearby.indexed("nearbyplayericon", 16, (f, i) -> f.nearby(i) == null ? "" : f.addIcon(HudIcon.face(f.nearby(i).getSkin())));
    }

    private static String serverName(Frame f) {
        var data = f.mc.getCurrentServer();
        return data == null ? "localhost" : ServerAddress.parseString(data.ip).getHost();
    }

    private static int serverPort(Frame f) {
        var remote = f.player.connection.getConnection().getRemoteAddress();
        return remote instanceof InetSocketAddress address ? address.getPort() : -1;
    }

    private static int ping(Frame f) {
        PlayerInfo player = f.player.connection.getPlayerInfo(f.player.getUUID());
        return player == null ? -1 : player.getLatency();
    }

    private static void formatting(TagCatalog.Group g) {
        g.add("black", f -> "§0");
        g.add("darkblue", f -> "§1", "navy");
        g.add("darkgreen", f -> "§2");
        g.add("darkaqua", f -> "§3", "darkcyan", "turquoise");
        g.add("darkred", f -> "§4");
        g.add("darkpurple", f -> "§5", "purple", "violet");
        g.add("gold", f -> "§6", "orange");
        g.add("gray", f -> "§7", "grey", "lightgray", "lightgrey");
        g.add("darkgrey", f -> "§8", "darkgray", "charcoal");
        g.add("blue", f -> "§9", "lightblue", "indigo");
        g.add("green", f -> "§a", "brightgreen", "lightgreen", "lime");
        g.add("aqua", f -> "§b", "cyan", "celeste", "diamond");
        g.add("red", f -> "§c", "lightred", "salmon");
        g.add("lightpurple", f -> "§d", "magenta", "pink");
        g.add("yellow", f -> "§e");
        g.add("white", f -> "§f");
        g.add("obfuscated", f -> "§k", "random");
        g.add("bold", f -> "§l", "b");
        g.add("strikethrough", f -> "§m", "strike", "s");
        g.add("underline", f -> "§n", "u");
        g.add("italic", f -> "§o", "italics", "i");
        g.add("reset", f -> "§r", "r");
    }

    private static BlockPos target(Frame f) {
        if (f.mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return hit.getBlockPos();
        }
        return null;
    }

    private static void mouse(TagCatalog.Group g) {
        g.add("mouseovername", f -> {
            if (f.mc.hitResult instanceof EntityHitResult hit) return hit.getEntity().getDisplayName().getString();
            BlockPos pos = target(f);
            if (pos == null) return "";
            BlockState state = f.level.getBlockState(pos);
            var stack = state.getCloneItemStack(f.mc.hitResult, f.level, pos, f.player);
            return stack.isEmpty() ? state.getBlock().getName().getString() : stack.getHoverName().getString();
        });
        g.add("mouseoveruniquename", f -> {
            if (f.mc.hitResult instanceof EntityHitResult hit) return BuiltInRegistries.ENTITY_TYPE.getKey(hit.getEntity().getType());
            BlockPos pos = target(f);
            return pos == null ? "" : BuiltInRegistries.BLOCK.getKey(f.level.getBlockState(pos).getBlock());
        });
        g.add("mouseoverid", f -> {
            if (f.mc.hitResult instanceof EntityHitResult hit) return hit.getEntity().getId();
            BlockPos pos = target(f);
            return pos == null ? 0 : BuiltInRegistries.BLOCK.getId(f.level.getBlockState(pos).getBlock());
        });
        g.add("mouseovermetadata", f -> {
            BlockPos pos = target(f);
            if (pos == null) return 0;
            // 扁平化后没有旧版 metadata，返回该方块自身状态表中的序号。
            BlockState state = f.level.getBlockState(pos);
            return state.getBlock().getStateDefinition().getPossibleStates().indexOf(state);
        });
        g.add("mouseoverpowerweak", f -> power(f, false));
        g.add("mouseoverpowerstrong", f -> power(f, true));
        g.add("mouseoverpowerinput", f -> target(f) == null ? -1 : f.level.getBestNeighborSignal(target(f)));
    }

    private static int power(Frame f, boolean direct) {
        BlockPos target = target(f);
        if (target == null) return -1;
        int max = 0;
        for (Direction side : Direction.values()) {
            BlockPos pos = direct ? target : target.relative(side);
            BlockState state = f.level.getBlockState(pos);
            int power = direct ? state.getDirectSignal(f.level, pos, side) : state.getSignal(f.level, pos, side);
            max = Math.max(max, power);
            if (max == 15) break;
        }
        return max;
    }
}
