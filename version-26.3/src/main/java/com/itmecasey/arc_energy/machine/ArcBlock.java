package com.itmecasey.arc_energy.machine;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.Menus;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** A machine block with an Arc Energy block entity and screen. */
public class ArcBlock extends Block implements EntityBlock {
    protected final Kind kind;
    private final BiFunction<BlockPos, BlockState, ArcBlockEntity> factory;

    public ArcBlock(Kind kind, BiFunction<BlockPos, BlockState, ArcBlockEntity> factory, Properties properties) {
        super(properties);
        this.kind = kind;
        this.factory = factory;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return factory.apply(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : (l, p, s, entity) -> {
            if (entity instanceof ArcBlockEntity arc) {
                arc.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ArcBlockEntity entity) {
            Menus.open((ServerPlayer) player, entity);
        }
        return InteractionResult.SUCCESS;
    }
}
