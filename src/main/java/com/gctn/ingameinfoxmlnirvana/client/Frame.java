package com.gctn.ingameinfoxmlnirvana.client;

import com.gctn.ingameinfoxmlnirvana.layout.Context;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class Frame implements Context {
    final Minecraft mc;
    final ClientLevel level;
    final LocalPlayer player;
    final BlockPos pos;
    final BlockPos eyes;
    final Vec3 motion;
    final int skyDarken;
    final DisplayCache cache;
    final List<HudIcon> icons = new ArrayList<>();
    private final Map<String, String> values = new HashMap<>();
    private final TagCatalog tags;
    private List<MobEffectInstance> effects;
    private List<AbstractClientPlayer> nearby;

    Frame(Minecraft mc, TagCatalog tags, DisplayCache cache) {
        this.mc = mc;
        this.tags = tags;
        this.cache = cache;
        level = mc.level;
        player = mc.player;
        pos = player.blockPosition();
        eyes = BlockPos.containing(player.getEyePosition());
        // 客户端的无参 getSkyDarken 只在构造时初始化。按 Level.updateSkyBrightness
        // 计算本刻的日照衰减，避免改变原版或其他模组读到的世界状态。
        float sun = Mth.cos(level.getTimeOfDay(1) * (float) (Math.PI * 2));
        skyDarken = skyDarkening(sun, level.getRainLevel(1), level.getThunderLevel(1));
        motion = player.position().subtract(player.xo, player.yo, player.zo);
    }

    static int skyDarkening(float sun, float rain, float thunder) {
        double daylight = 0.5 + 2.0 * Math.clamp((double) sun, -0.25, 0.25);
        double rainFactor = 1.0 - rain * 5.0f / 16.0;
        double thunderFactor = 1.0 - thunder * 5.0f / 16.0;
        return (int) ((1.0 - daylight * rainFactor * thunderFactor) * 11.0);
    }

    @Override
    public String tag(String name) {
        return values.computeIfAbsent(name, key -> tags.read(key, this));
    }

    @Override
    public String translation(String key) {
        return Language.getInstance().getOrDefault(key);
    }

    @Override
    public String file(String name) {
        return cache.line(name);
    }

    String addIcon(HudIcon icon) {
        // 用本帧内的索引关联图标；重复引用、空物品和条件判断都不会挤乱后面的图标。
        int index = icons.size();
        icons.add(icon);
        return "\u0001" + index + "\u0002";
    }

    String stackIcon(ItemStack stack, boolean large) {
        return stack.isEmpty() ? "" : addIcon(HudIcon.item(stack, large));
    }

    @Override
    public String icon(List<String> args) {
        ResourceLocation id = ResourceLocation.parse(args.getFirst());
        if (args.size() <= 2) {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == Items.AIR) item = BuiltInRegistries.BLOCK.get(id).asItem();
            if (item != Items.AIR) {
                ItemStack stack = new ItemStack(item);
                if (args.size() == 2 && stack.isDamageableItem()) stack.setDamageValue(Integer.parseInt(args.get(1)));
                return stackIcon(stack, false);
            }
        }
        return addIcon(HudIcon.texture(id, args));
    }

    @Override
    public String itemQuantity(String id, int damage) {
        Item item = id.matches("[0-9]{1,9}") ? BuiltInRegistries.ITEM.byId(Integer.parseInt(id))
                : BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        return Integer.toString(count(item, damage));
    }

    int count(Item item, int damage) {
        if (item == Items.AIR || item == null) return 0;
        var inventory = player.getInventory();
        int result = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(item) && (damage < 0 || stack.getDamageValue() == damage)) result += stack.getCount();
        }
        return result;
    }

    MobEffectInstance effect(int index) {
        if (effects == null) effects = List.copyOf(player.getActiveEffects());
        return index >= effects.size() ? null : effects.get(index);
    }

    AbstractClientPlayer nearby(int index) {
        if (nearby == null) {
            nearby = level.players().stream().filter(p -> p != player && !p.isShiftKeyDown())
                    .sorted(Comparator.comparingDouble(p -> p.distanceToSqr(player))).limit(16).toList();
        }
        return index >= nearby.size() ? null : nearby.get(index);
    }

    static String decimal(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    static String speed(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }
}
