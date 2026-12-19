package com.itmecasey.arc_energy.multiblock;

import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload record
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Client-to-server settings update for an unformed controller's Builder Helper blueprint. */
// core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload record
public record BlueprintPacket(BlockPos pos, boolean enabled, boolean full, int w, int h, int d, boolean clearRepair) implements CustomPacketPayload {
    // core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload record
    public static final CustomPacketPayload.Type<BlueprintPacket> TYPE =
            // core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload.Type
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ModInfo.ID, "blueprint"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintPacket> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public BlueprintPacket decode(RegistryFriendlyByteBuf buf) {
            return new BlueprintPacket(
                    BlockPos.STREAM_CODEC.decode(buf),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readBoolean());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, BlueprintPacket msg) {
            BlockPos.STREAM_CODEC.encode(buf, msg.pos);
            buf.writeBoolean(msg.enabled);
            buf.writeBoolean(msg.full);
            buf.writeVarInt(msg.w);
            buf.writeVarInt(msg.h);
            buf.writeVarInt(msg.d);
            buf.writeBoolean(msg.clearRepair);
        }
    };

    @Override
    // core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload record
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register() {
        BarelyCorePayloads.protocolVersion(ModInfo.ID, "1");
        BarelyCorePayloads.playToServer(TYPE, STREAM_CODEC, BlueprintPacket::handle);
    }

    private static void handle(BlueprintPacket msg, ServerPlayer player) {
        if (!player.level().isLoaded(msg.pos())) {
            return;
        }
        if (player.distanceToSqr(msg.pos().getX() + 0.5, msg.pos().getY() + 0.5, msg.pos().getZ() + 0.5) > 64.0 * 64.0) {
            return;
        }
        if (player.level().getBlockEntity(msg.pos()) instanceof ControllerBlockEntity ctrl && !ctrl.formed()) {
            ctrl.applyBlueprint(msg.enabled(), msg.full(), msg.w(), msg.h(), msg.d(), msg.clearRepair());
        }
    }
}
