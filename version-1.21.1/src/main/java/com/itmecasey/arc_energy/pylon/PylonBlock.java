package com.itmecasey.arc_energy.pylon;

import com.itmecasey.arc_energy.Menus;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.item.LinkerItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A mast or a crown. Using it opens the base under it. */
public class PylonBlock extends Block {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public PylonBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** The base of the pylon this block belongs to, or null. */
    public static PylonBlockEntity baseOf(Level level, BlockPos pos) {
        BlockPos.MutableBlockPos at = pos.mutable();
        Block crown = ModContent.blocks().get("pylon_crown");
        for (int i = 0; i < PylonBlockEntity.MAX_MASTS + 2; i++) {
            if (level.getBlockEntity(at) instanceof PylonBlockEntity base) {
                return base;
            }
            Block block = level.getBlockState(at).getBlock();
            if (!(block instanceof PylonBlock) || i > 0 && block == crown) {
                return null;
            }
            at.move(0, -1, 0);
        }
        return null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        return stack.getItem() instanceof LinkerItem ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        PylonBlockEntity base = baseOf(level, pos);
        if (base == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (base.masts() > 0) {
                Menus.open((ServerPlayer) player, base);
            } else {
                // not a tower yet: say so instead of opening the screen
                ((ServerPlayer) player).displayClientMessage(net.minecraft.network.chat.Component.translatable("status.arc_energy.2"), true);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
