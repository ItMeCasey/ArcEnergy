package com.itmecasey.arc_energy.pylon;

import com.itmecasey.arc_energy.Menus;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.item.LinkerItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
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
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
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

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!level.isClientSide && !newState.is(this)) {
            loosenAbove(level, pos);
        }
    }

    /** The base draws a formed pylon and may be the block that is gone, so the parts above have to draw themselves again. */
    private static void loosenAbove(Level level, BlockPos pos) {
        Block mast = ModContent.blocks().get("pylon_mast");
        Block crown = ModContent.blocks().get("pylon_crown");
        for (int i = 1; i <= PylonBlockEntity.MAX_MASTS + 1; i++) {
            BlockPos above = pos.above(i);
            BlockState part = level.getBlockState(above);
            if (!part.is(mast) && !part.is(crown)) {
                return;
            }
            if (part.getValue(FORMED)) {
                level.setBlock(above, part.setValue(FORMED, false), Block.UPDATE_CLIENTS);
            }
            if (part.is(crown)) {
                return;
            }
        }
    }

    /** Shows masts and crowns that an older version left invisible without a base. A pylon is vertical, so it is all in one chunk. */
    public static void showOrphans(LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            if (!sections[index].maybeHas(PylonBlock::hidden)) {
                continue;
            }
            int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
            for (int i = 0; i < 4096; i++) {
                BlockState state = sections[index].getBlockState(i & 15, i >> 8, i >> 4 & 15);
                if (hidden(state)) {
                    BlockPos pos = chunk.getPos().getBlockAt(i & 15, bottom + (i >> 8), i >> 4 & 15);
                    if (!hasBase(chunk, pos)) {
                        chunk.setBlockState(pos, state.setValue(FORMED, false), false);
                    }
                }
            }
        }
    }

    private static boolean hidden(BlockState state) {
        return state.getBlock() instanceof PylonBlock && !(state.getBlock() instanceof PylonBaseBlock) && state.getValue(FORMED);
    }

    private static boolean hasBase(BlockGetter level, BlockPos pos) {
        Block mast = ModContent.blocks().get("pylon_mast");
        for (int i = 1; i <= PylonBlockEntity.MAX_MASTS + 1; i++) {
            BlockState below = level.getBlockState(pos.below(i));
            if (!below.is(mast)) {
                return below.getBlock() instanceof PylonBaseBlock;
            }
        }
        return false;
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
