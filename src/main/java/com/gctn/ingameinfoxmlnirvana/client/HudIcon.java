package com.gctn.ingameinfoxmlnirvana.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;

import java.util.List;

record HudIcon(int width, Drawer drawer) {
    @FunctionalInterface
    interface Drawer {
        void draw(GuiGraphics graphics, int x, int y, boolean decorations);
    }

    static HudIcon item(ItemStack stack, boolean large) {
        ItemStack copy = stack.copy();
        return new HudIcon(large ? 16 : 8, (graphics, x, y, decorations) -> {
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(x, large ? y - 4 : y, 0);
                if (!large) graphics.pose().scale(0.5f, 0.5f, 1);
                graphics.renderItem(copy, 0, 0);
                if (decorations) graphics.renderItemDecorations(Minecraft.getInstance().font, copy, 0, 0);
            } finally {
                graphics.pose().popPose();
            }
        });
    }

    static HudIcon effect(Holder<MobEffect> effect, boolean large) {
        int size = large ? 18 : 9;
        return new HudIcon(size, (graphics, x, y, decorations) -> {
            var sprite = Minecraft.getInstance().getMobEffectTextures().get(effect);
            RenderSystem.enableBlend();
            graphics.blit(x, y - (large ? 5 : 1), 0, size, size, sprite);
            RenderSystem.disableBlend();
        });
    }

    static HudIcon face(PlayerSkin skin) {
        return new HudIcon(8, (graphics, x, y, decorations) -> PlayerFaceRenderer.draw(graphics, skin, x, y, 8));
    }

    static HudIcon ping(int latency) {
        String key = latency < 0 ? "unknown" : latency < 150 ? "5" : latency < 300 ? "4"
                : latency < 600 ? "3" : latency < 1000 ? "2" : "1";
        var sprite = ResourceLocation.withDefaultNamespace("icon/ping_" + key);
        return new HudIcon(10, (graphics, x, y, decorations) -> graphics.blitSprite(sprite, x, y, 10, 8));
    }

    static HudIcon texture(ResourceLocation resource, List<String> args) {
        // 5 个参数指定显示矩形，7 个指定纹理采样区域，11 个同时指定两者。
        boolean display = args.size() == 5 || args.size() == 11;
        boolean crop = args.size() == 7 || args.size() == 11;
        int dx = display ? Integer.parseInt(args.get(1)) : 0;
        int dy = display ? Integer.parseInt(args.get(2)) : 0;
        int width = display ? size(args.get(3)) : 8;
        int height = display ? size(args.get(4)) : 8;
        int start = display ? 5 : 1;
        int u = crop ? Integer.parseInt(args.get(start)) : 0;
        int v = crop ? Integer.parseInt(args.get(start + 1)) : 0;
        int w = crop ? size(args.get(start + 2)) : 8;
        int h = crop ? size(args.get(start + 3)) : 8;
        int tw = crop ? size(args.get(start + 4)) : 8;
        int th = crop ? size(args.get(start + 5)) : 8;
        return new HudIcon(width, (graphics, x, y, decorations) -> {
            RenderSystem.enableBlend();
            graphics.blit(resource, x + dx, y + dy, width, height, u, v, w, h, tw, th);
            RenderSystem.disableBlend();
        });
    }

    private static int size(String raw) {
        int result = Integer.parseInt(raw);
        if (result < 1 || result > 16384) throw new IllegalArgumentException("Invalid icon size: " + raw);
        return result;
    }
}
