package com.itmecasey.arc_energy.multiblock;

import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload record
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Client-to-server settings update for an unformed controller's Builder Helper blueprint. */
// core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload record
public record BlueprintPacket(BlockPos pos, boolean enabled, boolean full, int w, int h, int d, boolean clearRepair) implements CustomPacketPayload {
    // core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload record
    public static final CustomPacketPayload.Type<BlueprintPacket> TYPE =
            // core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload.Type
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(ModInfo.ID, "blueprint"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintPacket> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BlueprintPacket::pos,
            ByteBufCodecs.BOOL, BlueprintPacket::enabled,
            ByteBufCodecs.BOOL, BlueprintPacket::full,
            ByteBufCodecs.VAR_INT, BlueprintPacket::w,
            ByteBufCodecs.VAR_INT, BlueprintPacket::h,
            ByteBufCodecs.VAR_INT, BlueprintPacket::d,
            ByteBufCodecs.BOOL, BlueprintPacket::clearRepair,
            BlueprintPacket::new);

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
