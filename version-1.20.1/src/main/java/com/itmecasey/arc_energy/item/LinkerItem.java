package com.itmecasey.arc_energy.item;

import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.pylon.PylonBlock;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Sneak-use a pylon to pick it, then sneak-use a pylon or an FE block to link or unlink it. Sneak-use the air to let go. */
public class LinkerItem extends Item {
    private static final String[] RESULTS = {"linked", "unlinked", "too_far", "no_free_link", "cleared"};
    private static final String KEY_DIM = "arc_from_dim";
    private static final String KEY_POS = "arc_from_pos";

    public LinkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();
        PylonBlockEntity pylon = PylonBlock.baseOf(level, clicked);
        ControllerBlockEntity substation = pylon == null ? ControllerBlockEntity.substationAt(level, clicked) : null;
        BlockPos target = pylon != null ? pylon.getBlockPos() : substation != null ? substation.getBlockPos() : clicked;
        CompoundTag tag = stack.getTag();
        String fromDim = tag != null && tag.contains(KEY_DIM) ? tag.getString(KEY_DIM) : null;
        BlockPos fromPos = tag != null && tag.contains(KEY_POS) ? BlockPos.of(tag.getLong(KEY_POS)) : null;
        PylonBlockEntity source = fromDim != null && fromPos != null
                && fromDim.equals(level.dimension().location().toString())
                && level.getBlockEntity(fromPos) instanceof PylonBlockEntity found ? found : null;
        if (source == null) {
            if (pylon != null) {
                CompoundTag out = stack.getOrCreateTag();
                out.putString(KEY_DIM, level.dimension().location().toString());
                out.putLong(KEY_POS, target.asLong());
                say(player, "selected");
            }
            return InteractionResult.SUCCESS;
        }
        int result = source.toggle(target);
        if (result == 4) {
            clear(stack);
        }
        say(player, RESULTS[result]);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        CompoundTag tag = stack.getTag();
        if (player.isShiftKeyDown() && tag != null && tag.contains(KEY_POS)) {
            if (!level.isClientSide) {
                clear(stack);
                say(player, "cleared");
            }
            return InteractionResultHolder.success(stack);
        }
        return InteractionResultHolder.pass(stack);
    }

    private static void clear(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            tag.remove(KEY_DIM);
            tag.remove(KEY_POS);
        }
    }

    private static void say(Player player, String key) {
        ((ServerPlayer) player).displayClientMessage(Component.translatable("message.arc_energy." + key), true);
    }
}
