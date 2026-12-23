package com.itmecasey.arc_energy.pylon;

import com.itmecasey.arc_energy.Menus;
import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.item.LinkerItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
    protected boolean propagatesSkylightDown(BlockState state) {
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

    /** A formed tower is drawn by its base; loose pieces must render their own models. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (level.getBlockState(pos).is(this)) {
            return; // property-only state change
        }

        // A mast or crown can disappear below the remaining top of a tower.
        // If its base survives, rescan immediately instead of waiting for its next tick.
        if (!(this instanceof PylonBaseBlock)) {
            PylonBlockEntity base = baseOf(level, pos.below());
            if (base != null) {
                base.check();
            }
        }

        // If the base is gone there is no block entity left to unform the other pieces.
        Block mast = ModContent.blocks().get("pylon_mast");
        Block crown = ModContent.blocks().get("pylon_crown");
        for (int i = 1; i <= PylonBlockEntity.MAX_MASTS + 1; i++) {
            BlockPos above = pos.above(i);
            BlockState part = level.getBlockState(above);
            if (!part.is(mast) && !part.is(crown)) {
                break; // never cross a gap or another pylon base
            }
            if (part.getValue(FORMED)) {
                level.setBlock(above, part.setValue(FORMED, false), Block.UPDATE_CLIENTS);
            }
            if (part.is(crown)) {
                break;
            }
        }
    }

    private static boolean belongsToCompleteTower(BlockGetter blocks, BlockPos pos) {
        Block mast = ModContent.blocks().get("pylon_mast");
        Block base = ModContent.blocks().get("pylon_base");
        for (int i = 0; i <= PylonBlockEntity.MAX_MASTS + 1; i++) {
            BlockPos at = pos.below(i);
            BlockState state = blocks.getBlockState(at);
            if (state.is(base)) {
                int masts = PylonBlockEntity.findMasts(blocks, at);
                return masts > 0 && i <= masts + 1;
            }
            if (i > 0 && !state.is(mast)) {
                return false;
            }
        }
        return false;
    }

    /** Recover legacy invisible orphan parts when the containing chunk loads.
     *  Pylons are vertical, so all of their blocks are in this one chunk.
     */
    public static void repairOrphanedParts(ServerLevel level, LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        int startX = chunk.getPos().getMinBlockX();
        int startZ = chunk.getPos().getMinBlockZ();
        for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
            LevelChunkSection section = sections[sectionIndex];
            if (!section.maybeHas(s -> s.getBlock() instanceof PylonBlock && s.getValue(FORMED))) {
                continue;
            }
            int startY = level.getMinY() + sectionIndex * 16;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!(state.getBlock() instanceof PylonBlock) || !state.getValue(FORMED)) {
                            continue;
                        }
                        BlockPos pos = new BlockPos(startX + x, startY + y, startZ + z);
                        if (!belongsToCompleteTower(chunk, pos)) {
                            chunk.setBlockState(pos, state.setValue(FORMED, false), Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        return stack.getItem() instanceof LinkerItem ? InteractionResult.PASS : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        PylonBlockEntity base = baseOf(level, pos);
        if (base == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (base.masts() > 0) {
                Menus.open((ServerPlayer) player, base);
            } else {
                // not a tower yet: say so instead of opening the screen
                ((ServerPlayer) player).sendOverlayMessage(net.minecraft.network.chat.Component.translatable("status.arc_energy.2"));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
