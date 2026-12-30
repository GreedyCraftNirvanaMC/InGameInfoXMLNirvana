package com.gctn.ingameinfoxmlnirvana.client;

import com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.WorldgenRandom;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.OptionalLong;

final class WorldTags {
    private static final DateTimeFormatter CLOCK_24 = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter CLOCK_12 = DateTimeFormatter.ofPattern("hh:mm a");

    private WorldTags() {}

    static void register(TagCatalog catalog) {
        time(catalog.group("time"));
        var g = catalog.group("world");
        g.add("worldname", f -> {
            var server = f.mc.getSingleplayerServer();
            if (server != null) return server.getWorldData().getLevelName();
            return f.mc.getCurrentServer() == null ? "?" : f.mc.getCurrentServer().name;
        });
        g.add("worldsize", f -> f.cache.worldSize(f.mc.getSingleplayerServer()));
        g.add("worldsizemb", f -> {
            long size = f.cache.worldSize(f.mc.getSingleplayerServer());
            return size < 0 ? "-1" : String.format(Locale.ROOT, "%.1f", size / 1048576.0);
        });
        g.add("seed", f -> seed(f).orElse(0L));
        g.add("difficulty", f -> f.level.getDifficulty().getDisplayName().getString());
        g.add("difficultyid", f -> f.level.getDifficulty().getId());
        g.add("localdifficulty", f -> Frame.decimal(f.cache.localData(f).difficulty()));
        g.add("dimension", f -> f.level.dimension().location().getPath());
        g.add("dimensionid", f -> {
            var key = f.level.dimension();
            if (key.equals(Level.OVERWORLD)) return "0";
            if (key.equals(Level.NETHER)) return "-1";
            if (key.equals(Level.END)) return "1";
            return key.location().toString();
        });
        g.add("biome", f -> f.level.getBiome(f.pos).unwrapKey().map(key -> biomeName(key.location())).orElse("?"));
        g.add("biomeid", f -> f.level.registryAccess().registryOrThrow(Registries.BIOME).getId(biome(f)));
        g.add("daytime", f -> f.skyDarken < 4);
        g.add("moonphase", f -> f.level.getMoonPhase());
        g.add("raining", f -> f.level.isRaining() && biome(f).getPrecipitationAt(f.pos) == Biome.Precipitation.RAIN);
        g.add("thundering", f -> f.level.isThundering() && biome(f).getPrecipitationAt(f.pos) == Biome.Precipitation.RAIN);
        g.add("snowing", f -> f.level.isRaining() && biome(f).getPrecipitationAt(f.pos) == Biome.Precipitation.SNOW);
        g.add("nextweatherchange", WorldTags::weather, "nextrain");
        g.add("slimechunk", WorldTags::slimeChunk);
        g.add("slimes", f -> slimeChunk(f) || f.level.getBiome(f.pos).is(BiomeTags.ALLOWS_SURFACE_SLIME_SPAWNS)
                && f.pos.getY() > 50 && f.pos.getY() < 70);
        g.add("hardcore", f -> f.level.getLevelData().isHardcore());
        g.add("temperature", f -> String.format(Locale.ROOT, "%.0f", biome(f).getBaseTemperature() * 100));
        g.add("localtemperature", f -> Frame.decimal(biome(f).getHeightAdjustedTemperature(f.pos) * 100));
        g.add("humidity", f -> String.format(Locale.ROOT, "%.0f", biome(f).getModifiedClimateSettings().downfall() * 100));
    }

    private static Biome biome(Frame f) {
        return f.level.getBiome(f.pos).value();
    }

    private static String biomeName(ResourceLocation id) {
        String key = id.toLanguageKey("biome");
        return I18n.exists(key) ? I18n.get(key) : id.toString();
    }

    private static OptionalLong seed(Frame f) {
        var server = f.mc.getSingleplayerServer();
        return server == null ? InGameInfoXMLNirvana.remoteSeed() : OptionalLong.of(server.getWorldData().worldGenOptions().seed());
    }

    private static boolean slimeChunk(Frame f) {
        OptionalLong seed = seed(f);
        return seed.isPresent() && WorldgenRandom.seedSlimeChunk(f.pos.getX() >> 4, f.pos.getZ() >> 4,
                seed.getAsLong(), 987234911L).nextInt(10) == 0;
    }

    private static String weather(Frame f) {
        int ticks = f.cache.localData(f).weatherTicks();
        if (ticks < 0) return "?";
        float seconds = ticks / 20f;
        if (seconds < 60) return String.format(Locale.ROOT, "%.1fs", seconds);
        if (seconds < 3600) return String.format(Locale.ROOT, "%.1fm", seconds / 60);
        return String.format(Locale.ROOT, "%.1fh", seconds / 3600);
    }

    private static void time(TagCatalog.Group g) {
        g.add("day", f -> f.level.getDayTime() / 24000);
        g.add("mctimeh", f -> String.format(Locale.ROOT, "%02d", hour(f)));
        g.add("mctimem", f -> String.format(Locale.ROOT, "%02d", minute(f)));
        g.add("mctime24", f -> String.format(Locale.ROOT, "%02d:%02d", hour(f), minute(f)), "mctime");
        g.add("mctime12", f -> {
            long hour = hour(f);
            return String.format(Locale.ROOT, "%02d:%02d %s", hour % 12 == 0 ? 12 : hour % 12,
                    minute(f), hour >= 12 ? "PM" : "AM");
        });
        g.add("rltime24", f -> LocalTime.now().format(CLOCK_24), "rltime");
        g.add("rltime12", f -> LocalTime.now().format(CLOCK_12));
    }

    private static long hour(Frame f) {
        return (f.level.getDayTime() / 1000 + 6) % 24;
    }

    private static long minute(Frame f) {
        return f.level.getDayTime() % 1000 * 60 / 1000;
    }
}
