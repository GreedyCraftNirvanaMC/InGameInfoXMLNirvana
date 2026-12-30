package com.gctn.ingameinfoxmlnirvana.client;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.LightLayer;

import java.util.Locale;
import java.util.function.Function;

import static com.gctn.ingameinfoxmlnirvana.client.Frame.decimal;
import static com.gctn.ingameinfoxmlnirvana.client.Frame.speed;

final class PlayerTags {
    private static final String[] COMPASS = {"South", "South West", "West", "North West", "North", "North East", "East", "South East"};
    private static final String[] SHORT = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
    private static final String[] AXIS = {"+Z", "-X", "-Z", "+X"};

    private PlayerTags() {}

    static void register(TagCatalog catalog) {
        general(catalog.group("playergeneral"));
        position(catalog.group("playerposition"));
        riding(catalog.group("riding"));
        effects(catalog.group("playerpotion"));
        var gear = catalog.group("playerequipment");
        equipment(gear, "mainhand", EquipmentSlot.MAINHAND);
        equipment(gear, "offhand", EquipmentSlot.OFFHAND);
        equipment(gear, "helmet", EquipmentSlot.HEAD);
        equipment(gear, "chestplate", EquipmentSlot.CHEST);
        equipment(gear, "leggings", EquipmentSlot.LEGS);
        equipment(gear, "boots", EquipmentSlot.FEET);
    }

    private static void general(TagCatalog.Group g) {
        g.add("light", f -> f.level.getMaxLocalRawBrightness(f.pos, f.skyDarken));
        g.add("lighteye", f -> f.level.getMaxLocalRawBrightness(f.eyes, f.skyDarken));
        g.add("lightnosun", f -> f.level.getBrightness(LightLayer.BLOCK, f.pos));
        g.add("lightnosuneye", f -> f.level.getBrightness(LightLayer.BLOCK, f.eyes));
        g.add("lightsun", f -> Math.max(0, f.level.getBrightness(LightLayer.SKY, f.pos) - f.skyDarken));
        g.add("lightsuneye", f -> Math.max(0, f.level.getBrightness(LightLayer.SKY, f.eyes) - f.skyDarken));
        g.add("score", f -> f.player.getScore());
        g.add("gamemode", f -> f.mc.gameMode.getPlayerMode().getLongDisplayName().getString());
        g.add("gamemodeid", f -> f.mc.gameMode.getPlayerMode().getId());
        g.add("health", f -> decimal(f.player.getHealth()), "healthpoints");
        g.add("maxhealth", f -> decimal(f.player.getMaxHealth()), "maxhealthpoints");
        g.add("armor", f -> f.player.getArmorValue(), "armorpoints");
        g.add("foodlevel", f -> f.player.getFoodData().getFoodLevel(), "foodpoints");
        g.add("maxfoodlevel", f -> FoodConstants.MAX_FOOD, "maxfoodpoints");
        g.add("saturation", f -> decimal(f.player.getFoodData().getSaturationLevel()), "foodsaturation");
        g.add("exhaustion", f -> decimal(f.cache.localData(f).exhaustion()), "foodexhaustion");
        g.add("airticks", f -> f.player.getAirSupply());
        g.add("maxairticks", f -> f.player.getMaxAirSupply());
        g.add("playerlevel", f -> f.player.experienceLevel);
        g.add("xpthislevel", f -> currentExperience(f));
        g.add("xpuntilnext", f -> f.player.getXpNeededForNextLevel() - currentExperience(f));
        g.add("xpcap", f -> f.player.getXpNeededForNextLevel());
        g.add("username", f -> f.player.getGameProfile().getName());
        g.add("inwater", f -> f.player.isInWater(), "underwater");
        g.add("wet", f -> f.player.isInWaterRainOrBubble());
        g.add("alive", f -> f.player.isAlive());
        g.add("burning", f -> f.player.isOnFire());
        g.add("riding", f -> f.player.isPassenger());
        g.add("sneaking", f -> f.player.isShiftKeyDown());
        g.add("sprinting", f -> f.player.isSprinting());
        g.add("invisible", f -> f.player.isInvisible());
        g.add("eating", f -> f.player.isUsingItem() && f.player.getUseItem().getUseAnimation() == UseAnim.EAT);
    }

    private static int currentExperience(Frame f) {
        // 与原版 /experience query points 使用相同的浮点乘法和向下取整，避免多显示一点。
        return Mth.floor(f.player.experienceProgress * f.player.getXpNeededForNextLevel());
    }

    private static void position(TagCatalog.Group g) {
        g.add("chunkx", f -> f.pos.getX() >> 4);
        g.add("chunkz", f -> f.pos.getZ() >> 4);
        g.add("chunkoffsetx", f -> f.pos.getX() & 15);
        g.add("chunkoffsetz", f -> f.pos.getZ() & 15);
        g.add("x", f -> decimal(f.player.getX()), "xr");
        g.add("y", f -> decimal(f.player.getY()), "yr");
        g.add("yeye", f -> decimal(f.player.getEyeY()), "yeyer");
        g.add("z", f -> decimal(f.player.getZ()), "zr");
        g.add("xi", f -> f.pos.getX());
        g.add("yi", f -> f.pos.getY());
        g.add("yeyei", f -> f.eyes.getY());
        g.add("zi", f -> f.pos.getZ());
        g.add("speed", f -> speed(20 * f.motion.length()));
        g.add("speedx", f -> speed(20 * Math.abs(f.motion.x)));
        g.add("speedy", f -> speed(20 * Math.abs(f.motion.y)));
        g.add("speedz", f -> speed(20 * Math.abs(f.motion.z)));
        g.add("speedxz", f -> speed(20 * f.motion.horizontalDistance()));
        g.add("pitch", f -> decimal(f.player.getXRot()));
        g.add("direction", f -> decimal(Mth.wrapDegrees(f.player.getYRot())));
        g.add("roughdirection", f -> COMPASS[2 * direction(f, 4)]);
        g.add("finedirection", f -> COMPASS[direction(f, 8)]);
        g.add("abrroughdirection", f -> SHORT[2 * direction(f, 4)]);
        g.add("abrfinedirection", f -> SHORT[direction(f, 8)]);
        g.add("axisdirection", f -> AXIS[direction(f, 4)]);
        g.add("directionhud", f -> {
            int heading = direction(f, 16);
            int i = heading / 2;
            String left = SHORT[(i + 7) % 8];
            String right = SHORT[(i + 1) % 8];
            return heading % 2 == 0 ? "§r" + left + "   §c" + SHORT[i] + "§r   " + right
                    : String.format(Locale.ROOT, "§r   %2s   %2s   ", SHORT[i], right);
        });
    }

    private static int direction(Frame f, int divisions) {
        return Math.floorMod(Mth.floor(f.player.getYRot() * divisions / 360.0 + 0.5), divisions);
    }

    private static void equipment(TagCatalog.Group g, String prefix, EquipmentSlot slot) {
        Function<Frame, ItemStack> stack = f -> f.player.getItemBySlot(slot);
        g.add(prefix + "name", f -> {
            ItemStack item = stack.apply(f);
            if (item.isEmpty()) return "";
            String arrows = item.getItem() instanceof BowItem ? " (" + f.count(Items.ARROW, -1) + ")" : "";
            return item.getHoverName().getString() + arrows;
        });
        g.add(prefix + "uniquename", f -> stack.apply(f).isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.apply(f).getItem()));
        g.add(prefix + "damage", f -> durability(stack.apply(f), ItemStack::getDamageValue));
        g.add(prefix + "maxdamage", f -> durability(stack.apply(f), ItemStack::getMaxDamage));
        g.add(prefix + "damageleft", f -> durability(stack.apply(f), item -> item.getMaxDamage() - item.getDamageValue()));
        g.add(prefix + "quantity", f -> f.count(stack.apply(f).getItem(), stack.apply(f).getDamageValue()));
        g.add(prefix + "icon", f -> f.stackIcon(stack.apply(f), false));
        g.add(prefix + "largeicon", f -> f.stackIcon(stack.apply(f), true));
    }

    private static int durability(ItemStack item, Function<ItemStack, Integer> value) {
        return item.isEmpty() ? -1 : item.isDamageableItem() ? value.apply(item) : 0;
    }

    private static void effects(TagCatalog.Group g) {
        g.indexed("potioneffect", 32, (f, i) -> {
            MobEffectInstance effect = f.effect(i);
            if (effect == null) return "";
            String name = I18n.get(effect.getDescriptionId());
            int amp = effect.getAmplifier();
            if (amp == 0) return name;
            String power = "potion.potency." + amp;
            return name + " " + (I18n.exists(power) ? I18n.get(power) : amp + 1);
        });
        g.indexed("potionduration", 32, (f, i) -> f.effect(i) == null ? "0:00"
                : MobEffectUtil.formatDuration(f.effect(i), 1, f.level.tickRateManager().tickrate()).getString());
        // 无限效果的内部时长是 -1，转成正值才能通过旧布局的时长判断。
        g.indexed("potiondurationticks", 32, (f, i) -> f.effect(i) == null ? 0
                : f.effect(i).isInfiniteDuration() ? Integer.MAX_VALUE : f.effect(i).getDuration());
        g.indexed("potionnegative", 32, (f, i) -> f.effect(i) != null
                && f.effect(i).getEffect().value().getCategory() == MobEffectCategory.HARMFUL);
        g.indexed("potionicon", 32, (f, i) -> effectIcon(f, i, false));
        g.indexed("potionlargeicon", 32, (f, i) -> effectIcon(f, i, true));
    }

    private static String effectIcon(Frame frame, int index, boolean large) {
        var effect = frame.effect(index);
        return effect == null ? "" : frame.addIcon(HudIcon.effect(effect.getEffect(), large));
    }

    private static void riding(TagCatalog.Group g) {
        g.add("ridinghorse", f -> f.player.getVehicle() instanceof AbstractHorse);
        g.add("horsehealth", f -> f.player.getVehicle() instanceof AbstractHorse horse ? Float.toString(horse.getHealth()) : "-1");
        g.add("horsemaxhealth", f -> f.player.getVehicle() instanceof AbstractHorse horse ? Float.toString(horse.getMaxHealth()) : "-1");
        g.add("horsespeed", f -> f.player.getVehicle() instanceof AbstractHorse horse
                ? speed(20 * 2.158585751990136 * horse.getAttributeValue(Attributes.MOVEMENT_SPEED)) : "-1");
        g.add("horsejumpstrength", f -> {
            if (!(f.player.getVehicle() instanceof AbstractHorse horse)) return "-1";
            double height = 0;
            // 按原模组满蓄力跳跃模型逐刻应用重力和阻力，结果为方块数。
            for (double v = horse.getAttributeValue(Attributes.JUMP_STRENGTH); v > 0; v = (v - 0.08) * 0.98) {
                height += v;
            }
            return speed(height);
        }, "horsejumpstr");
    }
}
