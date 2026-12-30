package com.gctn.ingameinfoxmlnirvana.client;

import com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana.ID;
import static com.gctn.ingameinfoxmlnirvana.InGameInfoXMLNirvana.LOGGER;

@Mod(value = ID, dist = Dist.CLIENT)
public final class InGameInfoClient {
    private final KeyMapping toggle = new KeyMapping(ID + ".key.toggle", InputConstants.UNKNOWN.getValue(), ID + ".key.category");
    private final ClientConfig config = new ClientConfig();
    private final HudOverlay hud = new HudOverlay(config);
    private final ModContainer container;
    private Supplier<Screen> pendingScreen;

    public InGameInfoClient(IEventBus bus, ModContainer container) {
        this.container = container;
        container.registerConfig(ModConfig.Type.CLIENT, config.spec);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener(this::registerLayers);
        bus.addListener(this::registerKeys);
        bus.addListener(this::registerReload);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::beforeLayer);
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(this::logout);
        LOGGER.info("Registered {} HUD tag definitions", hud.tags.entries().size());
    }

    private void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.DEBUG_OVERLAY, ResourceLocation.fromNamespaceAndPath(ID, "hud"),
                (graphics, delta) -> hud.draw(graphics));
    }

    private void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(toggle);
    }

    private void registerReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> hud.invalidate());
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (toggle.consumeClick()) {
            if (mc.screen == null && mc.player != null) hud.enabled = !hud.enabled;
        }
        // 发送命令后聊天界面会自行关闭，下一刻再打开标签列表或设置界面。
        if (pendingScreen != null && mc.screen == null && mc.player != null) {
            mc.setScreen(pendingScreen.get());
            pendingScreen = null;
        }
        hud.tick(mc);
    }

    private void beforeLayer(RenderGuiLayerEvent.Pre event) {
        if (!hud.enabled || !config.spec.isLoaded()) return;
        if ((event.getName().equals(VanillaGuiLayers.DEBUG_OVERLAY) && config.replaceDebug.get())
                || (event.getName().equals(VanillaGuiLayers.EFFECTS) && !config.showOverlayPotions.get())) {
            event.setCanceled(true);
        }
    }

    private void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        hud.unload();
        pendingScreen = null;
        InGameInfoXMLNirvana.disconnect();
    }

    private void commands(RegisterClientCommandsEvent event) {
        var command = Commands.literal("igi").executes(ctx -> message("usage"))
                .then(Commands.literal("enable").executes(ctx -> enable(true)))
                .then(Commands.literal("disable").executes(ctx -> enable(false)))
                .then(Commands.literal("reload").executes(ctx -> file("reload", config.filename.get())))
                .then(Commands.literal("taglist").executes(ctx -> open(() -> new TagScreen(hud.tags))))
                .then(Commands.literal("config").executes(ctx -> open(() -> new ConfigurationScreen(container, null))));
        for (String mode : List.of("load", "save")) {
            command.then(Commands.literal(mode).then(Commands.argument("filename", StringArgumentType.greedyString())
                    .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(suggestions(mode), builder))
                    .executes(ctx -> file(mode, StringArgumentType.getString(ctx, "filename").strip()))));
        }
        event.getDispatcher().register(command);
    }

    private List<String> suggestions(String mode) {
        if (mode.equals("save")) return List.of("InGameInfo.xml", "InGameInfo.json", "InGameInfo.txt");
        List<String> names = new ArrayList<>();
        names.add("default");
        try {
            names.addAll(hud.files.names());
        } catch (IOException e) {
            LOGGER.warn("Cannot list HUD layouts", e);
        }
        return names;
    }

    private int open(Supplier<Screen> screen) {
        pendingScreen = screen;
        return 1;
    }

    private int enable(boolean enabled) {
        hud.enabled = enabled;
        return message(enabled ? "enable" : "disable");
    }

    private int file(String mode, String name) {
        message(mode, name);
        try {
            if (mode.equals("save")) {
                hud.save(name);
            } else {
                hud.load(name);
                if (mode.equals("load")) {
                    config.filename.set(name);
                    config.spec.save();
                }
            }
            return message("success");
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Cannot {} HUD layout {}: {}", mode, name, e.getMessage());
            message("failure", e.getMessage());
            return 0;
        }
    }

    private int message(String key, Object... args) {
        Minecraft.getInstance().gui.getChat().addMessage(Component.translatable("commands." + ID + "." + key, args));
        return 1;
    }
}
