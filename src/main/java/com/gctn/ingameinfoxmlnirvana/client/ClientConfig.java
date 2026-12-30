package com.gctn.ingameinfoxmlnirvana.client;

import com.gctn.ingameinfoxmlnirvana.layout.Alignment;
import com.gctn.ingameinfoxmlnirvana.layout.LayoutFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.EnumMap;
import java.util.Map;

import static com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana.ID;

final class ClientConfig {
    private static final String PREFIX = ID + ".config.";
    final ModConfigSpec.ConfigValue<String> filename;
    final ModConfigSpec.BooleanValue replaceDebug;
    final ModConfigSpec.BooleanValue showInChat;
    final ModConfigSpec.BooleanValue showOnPlayerList;
    final ModConfigSpec.BooleanValue showOverlayPotions;
    final ModConfigSpec.BooleanValue showOverlayItemIcons;
    final ModConfigSpec.DoubleValue scale;
    final ModConfigSpec.IntValue fileInterval;
    final ModConfigSpec spec;
    private final Map<Alignment, ModConfigSpec.ConfigValue<String>> offsets = new EnumMap<>(Alignment.class);

    ClientConfig() {
        var builder = new ModConfigSpec.Builder();
        builder.translation(PREFIX + "category.general").push("general");
        filename = builder.comment("Layout relative to config, or default for the bundled layout.")
                .translation(PREFIX + "filename").define("filename", LayoutFiles.DEFAULT_NAME);
        replaceDebug = builder.comment("Show the HUD instead of the F3 screen, only while F3 is active.")
                .translation(PREFIX + "replaceDebug").define("replaceDebug", false);
        showInChat = builder.translation(PREFIX + "showInChat").define("showInChat", true);
        showOnPlayerList = builder.translation(PREFIX + "showOnPlayerList").define("showOnPlayerList", true);
        showOverlayPotions = builder.translation(PREFIX + "showOverlayPotions").define("showOverlayPotions", true);
        showOverlayItemIcons = builder.translation(PREFIX + "showOverlayItemIcons").define("showOverlayItemIcons", true);
        scale = builder.translation(PREFIX + "scale").defineInRange("scale", 1.0, 0.25, 4.0);
        fileInterval = builder.comment("Seconds between file tag updates.")
                .translation(PREFIX + "fileInterval").defineInRange("fileInterval", 5, 1, 60);
        builder.pop();
        builder.comment("Offsets in scaled pixels, X followed by Y.")
                .translation(PREFIX + "category.alignment").push("alignment");
        for (Alignment anchor : Alignment.values()) {
            offsets.put(anchor, builder.translation(PREFIX + anchor.key()).define(anchor.key(), anchor.defaults.toString(),
                    value -> value instanceof String text && text.matches("-?[0-9]{1,6} +-?[0-9]{1,6}")));
        }
        builder.pop();
        spec = builder.build();
    }

    Alignment.Offset offset(Alignment anchor) {
        return Alignment.Offset.parse(offsets.get(anchor).get());
    }
}
