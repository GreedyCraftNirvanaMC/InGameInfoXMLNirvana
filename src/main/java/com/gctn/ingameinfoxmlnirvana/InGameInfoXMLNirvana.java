package com.gctn.ingameinfoxmlnirvana;

import com.mojang.logging.LogUtils;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

import java.util.OptionalLong;

@Mod(InGameInfoXMLNirvana.ID)
public final class InGameInfoXMLNirvana {
    public static final String ID = "ingameinfoxmlnirvana";
    public static final Logger LOGGER = LogUtils.getLogger();
    private static OptionalLong remoteSeed = OptionalLong.empty();
    private final ModConfigSpec.BooleanValue shareSeed;

    public InGameInfoXMLNirvana(IEventBus bus, ModContainer container) {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        shareSeed = builder.comment("Send the world seed to all players with this mod when they join.")
                .translation(ID + ".config.shareSeed").define("shareSeed", false);
        container.registerConfig(ModConfig.Type.SERVER, builder.build());
        bus.addListener(this::registerPayload);
        NeoForge.EVENT_BUS.addListener(this::onLogin);
    }

    private void registerPayload(RegisterPayloadHandlersEvent event) {
        // 客户端独立安装时，普通服务器未注册此通道也允许连接。
        event.registrar("1").optional().playToClient(Seed.TYPE,
                StreamCodec.composite(ByteBufCodecs.VAR_LONG, Seed::value, Seed::new),
                (payload, context) -> remoteSeed = OptionalLong.of(payload.value()));
    }

    private void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && shareSeed.get()
                && player.connection.hasChannel(Seed.TYPE)) {
            PacketDistributor.sendToPlayer(player, new Seed(player.serverLevel().getSeed()));
        }
    }

    public static OptionalLong remoteSeed() {
        return remoteSeed;
    }

    public static void disconnect() {
        remoteSeed = OptionalLong.empty();
    }

    private record Seed(long value) implements CustomPacketPayload {
        static final Type<Seed> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ID, "seed"));

        @Override
        public Type<Seed> type() {
            return TYPE;
        }
    }
}
