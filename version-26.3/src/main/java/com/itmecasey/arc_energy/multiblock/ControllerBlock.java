package com.itmecasey.arc_energy.multiblock;

import com.itmecasey.arc_energy.Kind;
import com.itmecasey.arc_energy.Menus;
import com.itmecasey.arc_energy.machine.ArcBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class ControllerBlock extends PartBlock implements EntityBlock {
    public ControllerBlock(Part part, Properties properties) {
        super(part, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ControllerBlockEntity(part == Part.CAPACITOR ? Kind.CAPACITOR : Kind.REACTOR, pos, state);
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
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ControllerBlockEntity entity) {
            if (entity.formed()) {
                Menus.open((ServerPlayer) player, entity);
            } else {
                // what is wrong with the box, not a hint
                ((ServerPlayer) player).sendOverlayMessage(net.minecraft.network.chat.Component.translatable("status.arc_energy." + entity.stat(2)));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
