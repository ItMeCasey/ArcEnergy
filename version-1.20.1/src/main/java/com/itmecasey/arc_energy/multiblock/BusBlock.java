package com.itmecasey.arc_energy.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The FE port of a structure. On a capacitor, using it switches between input and output. */
public class BusBlock extends PartBlock implements EntityBlock {
    public BusBlock(Properties properties) {
        super(Part.BUS, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BusBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BusBlockEntity bus) {
            bus.setOutput(!bus.output());
            ((ServerPlayer) player).displayClientMessage(Component.translatable(bus.output() ? "gui.arc_energy.output" : "gui.arc_energy.input"), true);
        }
        return InteractionResult.SUCCESS;
    }
}
