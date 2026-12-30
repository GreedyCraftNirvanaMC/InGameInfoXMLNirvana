package com.gctn.ingameinfoxmlnirvana.client;

import com.gctn.ingameinfoxmlnirvana.layout.LayoutFiles;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana.LOGGER;

final class DisplayCache {
    private final LayoutFiles files;
    private final Map<String, String> lines = new HashMap<>();
    private long nextRead;
    private long nextScan;
    private long size = -1;
    private CompletableFuture<Long> scan;
    private CompletableFuture<LocalData> pending;
    private LocalData local;
    private long nextSample;

    DisplayCache(LayoutFiles files) {
        this.files = files;
    }

    void update(int interval) {
        long now = Util.getMillis();
        if (now >= nextRead) {
            lines.clear();
            nextRead = now + interval * 1000L;
        }
    }

    String line(String name) {
        if (lines.size() >= 64 && !lines.containsKey(name)) return "";
        return lines.computeIfAbsent(name, key -> {
            try {
                return files.firstLine(key);
            } catch (IOException | IllegalArgumentException e) {
                LOGGER.warn("Could not read the first line of {}: {}", key, e.getMessage());
                return "";
            }
        });
    }

    record LocalData(float difficulty, float exhaustion, int weatherTicks) {}

    LocalData localData(Frame frame) {
        var server = frame.mc.getSingleplayerServer();
        if (server != null) {
            // 区块居住时间、食物消耗和天气计时器并不完整同步给客户端。
            // 必须在集成服务端的线程查询，客户端只读取已完成的快照，不能阻塞等候。
            if (pending != null && pending.isDone()) {
                local = pending.join();
                pending = null;
            }
            long now = Util.getMillis();
            if (pending == null && now >= nextSample) {
                nextSample = now + 250;
                var id = frame.player.getUUID();
                pending = server.submit(() -> {
                    var player = server.getPlayerList().getPlayer(id);
                    if (player == null) return null;
                    var weather = server.getWorldData().overworldData();
                    int ticks = weather.getClearWeatherTime() > 0 ? weather.getClearWeatherTime() : weather.getRainTime();
                    float difficulty = player.serverLevel().getCurrentDifficultyAt(player.blockPosition()).getEffectiveDifficulty();
                    return new LocalData(difficulty, player.getFoodData().getExhaustionLevel(), ticks);
                }).exceptionally(error -> {
                    LOGGER.warn("Could not sample the integrated server", error);
                    return null;
                });
            }
            if (local != null) return local;
        }
        return new LocalData(frame.level.getCurrentDifficultyAt(frame.pos).getEffectiveDifficulty(),
                frame.player.getFoodData().getExhaustionLevel(), -1);
    }

    long worldSize(MinecraftServer server) {
        if (server == null) return -1;
        // 大存档可能包含上万份区块文件，只在布局实际引用时异步统计，每分钟至多一次。
        if (scan != null && scan.isDone()) {
            size = scan.join();
            scan = null;
        }
        long now = Util.getMillis();
        if (now >= nextScan && scan == null) {
            Path directory = server.getWorldPath(LevelResource.ROOT);
            nextScan = now + 60_000;
            scan = CompletableFuture.supplyAsync(() -> measure(directory), Util.ioPool()).exceptionally(error -> {
                LOGGER.warn("Cannot measure world size", error);
                return -1L;
            });
        }
        return size;
    }

    private static long measure(Path directory) {
        class Counter extends SimpleFileVisitor<Path> {
            long total;

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attr) {
                if (attr.isRegularFile()) total += attr.size();
                return FileVisitResult.CONTINUE;
            }
        }
        Counter counter = new Counter();
        try {
            Files.walkFileTree(directory, counter);
            return counter.total;
        } catch (IOException e) {
            LOGGER.warn("Cannot measure world size", e);
            return -1;
        }
    }
}
