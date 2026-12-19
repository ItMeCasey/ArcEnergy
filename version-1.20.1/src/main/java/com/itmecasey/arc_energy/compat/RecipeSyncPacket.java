package com.itmecasey.arc_energy.compat;

import com.itmecasey.arc_energy.ModInfo;
import com.itmecasey.barelycore.api.network.BarelyCorePayload;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.network.PayloadType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Syncs Arc Energy machine recipes from server to client for BEI and JEI on Minecraft 1.20.1. */
public record RecipeSyncPacket(
        List<ViewerRecipes.MachineEntry> pulverizing,
        List<ViewerRecipes.MachineEntry> refining,
        List<ViewerRecipes.InfusingEntry> infusing) implements BarelyCorePayload {

    public static final PayloadType<RecipeSyncPacket> TYPE =
            new PayloadType<>(new ResourceLocation(ModInfo.ID, "viewer_recipes"));

    public static final PayloadCodec<RecipeSyncPacket> CODEC = PayloadCodec.of(
            (buf, msg) -> {
                writeMachines(buf, msg.pulverizing);
                writeMachines(buf, msg.refining);
                writeInfusing(buf, msg.infusing);
            },
            buf -> new RecipeSyncPacket(readMachines(buf), readMachines(buf), readInfusing(buf)));

    private static void writeStacks(FriendlyByteBuf buf, List<ItemStack> stacks) {
        buf.writeVarInt(stacks.size());
        for (ItemStack s : stacks) {
            buf.writeItem(s);
        }
    }

    private static List<ItemStack> readStacks(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<ItemStack> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            out.add(buf.readItem());
        }
        return out;
    }

    private static void writeMachines(FriendlyByteBuf buf, List<ViewerRecipes.MachineEntry> list) {
        buf.writeVarInt(list.size());
        for (ViewerRecipes.MachineEntry e : list) {
            buf.writeResourceLocation(e.id());
            buf.writeVarInt(e.inputs().size());
            for (List<ItemStack> slot : e.inputs()) {
                writeStacks(buf, slot);
            }
            buf.writeItem(e.output());
            buf.writeVarInt(e.energy());
            buf.writeVarInt(e.time());
        }
    }

    private static List<ViewerRecipes.MachineEntry> readMachines(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<ViewerRecipes.MachineEntry> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ResourceLocation id = buf.readResourceLocation();
            int slots = buf.readVarInt();
            List<List<ItemStack>> inputs = new ArrayList<>(slots);
            for (int j = 0; j < slots; j++) {
                inputs.add(readStacks(buf));
            }
            ItemStack output = buf.readItem();
            int energy = buf.readVarInt();
            int time = buf.readVarInt();
            out.add(new ViewerRecipes.MachineEntry(id, inputs, output, energy, time));
        }
        return out;
    }

    private static void writeInfusing(FriendlyByteBuf buf, List<ViewerRecipes.InfusingEntry> list) {
        buf.writeVarInt(list.size());
        for (ViewerRecipes.InfusingEntry e : list) {
            buf.writeResourceLocation(e.id());
            buf.writeUtf(e.infuse());
            buf.writeVarInt(e.amount());
            writeStacks(buf, e.base());
            buf.writeItem(e.output());
            buf.writeVarInt(e.energy());
            buf.writeVarInt(e.time());
        }
    }

    private static List<ViewerRecipes.InfusingEntry> readInfusing(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<ViewerRecipes.InfusingEntry> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ResourceLocation id = buf.readResourceLocation();
            String infuse = buf.readUtf();
            int amount = buf.readVarInt();
            List<ItemStack> base = readStacks(buf);
            ItemStack output = buf.readItem();
            int energy = buf.readVarInt();
            int time = buf.readVarInt();
            out.add(new ViewerRecipes.InfusingEntry(id, infuse, amount, base, output, energy, time));
        }
        return out;
    }

    @Override
    public PayloadType<? extends BarelyCorePayload> type() {
        return TYPE;
    }

    public static void register() {
        BarelyCorePayloads.playToClient(TYPE, CODEC,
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
