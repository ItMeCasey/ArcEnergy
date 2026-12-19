package com.itmecasey.arc_energy.item;

import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.itmecasey.arc_energy.pylon.PylonBlock;
import com.itmecasey.arc_energy.pylon.PylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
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
        GlobalPos from = stack.get(ModContent.FROM);
        PylonBlockEntity source = from != null && from.dimension().equals(level.dimension())
                && level.getBlockEntity(from.pos()) instanceof PylonBlockEntity found ? found : null;
        if (source == null) {
            if (pylon != null) {
                stack.set(ModContent.FROM, GlobalPos.of(level.dimension(), target));
                say(player, "selected");
            }
            return InteractionResult.SUCCESS;
        }
        int result = source.toggle(target);
        if (result == 4) {
            stack.remove(ModContent.FROM);
        }
        say(player, RESULTS[result]);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && stack.has(ModContent.FROM)) {
            if (!level.isClientSide) {
                stack.remove(ModContent.FROM);
                say(player, "cleared");
            }
            return InteractionResultHolder.success(stack);
        }
        return InteractionResultHolder.pass(stack);
    }

    private static void say(Player player, String key) {
        ((ServerPlayer) player).displayClientMessage(Component.translatable("message.arc_energy." + key), true);
    }
}
