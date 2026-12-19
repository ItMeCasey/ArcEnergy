package com.itmecasey.arc_energy.compat;

import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: BarelyCorePayloads.playToClient requires a CustomPacketPayload record
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Syncs Arc Energy machine recipes from server to client for BEI, JEI, and REI on Minecraft 26.3. */
// core-bypass: BarelyCorePayloads.playToClient requires a CustomPacketPayload record
public record RecipeSyncPacket(
        List<ViewerRecipes.MachineEntry> pulverizing,
        List<ViewerRecipes.MachineEntry> refining,
        // core-bypass: BarelyCorePayloads.playToClient requires a CustomPacketPayload record
        List<ViewerRecipes.InfusingEntry> infusing) implements CustomPacketPayload {

    // core-bypass: BarelyCorePayloads.playToClient requires a CustomPacketPayload.Type
    public static final CustomPacketPayload.Type<RecipeSyncPacket> TYPE =
            // core-bypass: BarelyCorePayloads.playToClient requires a CustomPacketPayload.Type
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ModInfo.ID, "viewer_recipes"));

    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> STACK_LIST =
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(256));

    private static final StreamCodec<RegistryFriendlyByteBuf, ViewerRecipes.MachineEntry> MACHINE_ENTRY = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, ViewerRecipes.MachineEntry::id,
            STACK_LIST.apply(ByteBufCodecs.list(4)), ViewerRecipes.MachineEntry::inputs,
            ItemStack.OPTIONAL_STREAM_CODEC, ViewerRecipes.MachineEntry::output,
            ByteBufCodecs.VAR_INT, ViewerRecipes.MachineEntry::energy,
            ByteBufCodecs.VAR_INT, ViewerRecipes.MachineEntry::time,
            ViewerRecipes.MachineEntry::new);

    private static final StreamCodec<RegistryFriendlyByteBuf, ViewerRecipes.InfusingEntry> INFUSING_ENTRY = new StreamCodec<>() {
        @Override
        public ViewerRecipes.InfusingEntry decode(RegistryFriendlyByteBuf buf) {
            ResourceLocation id = ResourceLocation.STREAM_CODEC.decode(buf);
            String infuse = ByteBufCodecs.STRING_UTF8.decode(buf);
            int amount = ByteBufCodecs.VAR_INT.decode(buf);
            List<ItemStack> base = STACK_LIST.decode(buf);
            ItemStack output = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
            int energy = ByteBufCodecs.VAR_INT.decode(buf);
            int time = ByteBufCodecs.VAR_INT.decode(buf);
            return new ViewerRecipes.InfusingEntry(id, infuse, amount, base, output, energy, time);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, ViewerRecipes.InfusingEntry entry) {
            ResourceLocation.STREAM_CODEC.encode(buf, entry.id());
            ByteBufCodecs.STRING_UTF8.encode(buf, entry.infuse());
            ByteBufCodecs.VAR_INT.encode(buf, entry.amount());
            STACK_LIST.encode(buf, entry.base());
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, entry.output());
            ByteBufCodecs.VAR_INT.encode(buf, entry.energy());
            ByteBufCodecs.VAR_INT.encode(buf, entry.time());
        }
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, RecipeSyncPacket> STREAM_CODEC = StreamCodec.composite(
            MACHINE_ENTRY.apply(ByteBufCodecs.list(512)), RecipeSyncPacket::pulverizing,
            MACHINE_ENTRY.apply(ByteBufCodecs.list(512)), RecipeSyncPacket::refining,
            INFUSING_ENTRY.apply(ByteBufCodecs.list(512)), RecipeSyncPacket::infusing,
            RecipeSyncPacket::new);

    @Override
    // core-bypass: BarelyCorePayloads.playToClient requires a CustomPacketPayload record
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register() {
        BarelyCorePayloads.playToClient(TYPE, STREAM_CODEC,
                (msg, player) -> ViewerRecipes.set(msg.pulverizing(), msg.refining(), msg.infusing()));
    }

    public static void sendTo(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        BarelyCorePayloads.sendToPlayer(player, new RecipeSyncPacket(
                ViewerRecipes.collectPulverizing(server),
                ViewerRecipes.collectRefining(server),
                ViewerRecipes.collectInfusing(server)));
    }
}
