package com.itmecasey.arc_energy.multiblock;

import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.barelycore.api.network.BarelyCorePayload;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.network.PayloadType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Client-to-server settings update for an unformed controller's Builder Helper blueprint. */
public record BlueprintPacket(BlockPos pos, boolean enabled, boolean full, int w, int h, int d, boolean clearRepair) implements BarelyCorePayload {
    public static final PayloadType<BlueprintPacket> TYPE =
            new PayloadType<>(new ResourceLocation(ModInfo.ID, "blueprint"));

    public static final PayloadCodec<BlueprintPacket> CODEC = PayloadCodec.of(
            (buf, msg) -> {
                buf.writeBlockPos(msg.pos);
                buf.writeBoolean(msg.enabled);
                buf.writeBoolean(msg.full);
                buf.writeVarInt(msg.w);
                buf.writeVarInt(msg.h);
                buf.writeVarInt(msg.d);
                buf.writeBoolean(msg.clearRepair);
            },
            buf -> new BlueprintPacket(
                    buf.readBlockPos(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readBoolean()));

    @Override
    public PayloadType<? extends BarelyCorePayload> type() {
        return TYPE;
    }

    public static void register() {
        BarelyCorePayloads.protocolVersion(ModInfo.ID, "1");
        BarelyCorePayloads.playToServer(TYPE, CODEC, BlueprintPacket::handle);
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
