package com.itmecasey.arc_energy.client;

import com.itmecasey.arc_energy.ModContent;
import com.itmecasey.arc_energy.multiblock.ControllerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Draws a formed reactor or capacitor: the controller draws the whole machine and every part block is invisible. */
public final class StructureRenderer implements BlockEntityRenderer<ControllerBlockEntity, StructureRenderer.State> {
    static final Identifier ATLAS = Identifier.fromNamespaceAndPath(ModContent.MODID, "textures/entity/structure.png");

    public static final class State extends BlockEntityRenderState {
        StructureDraw.Shape shape;
        BlockPos origin = BlockPos.ZERO;
        float time;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ControllerBlockEntity controller, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(controller, state, breakProgress);
        state.shape = null;
        StructureArcs.track(controller, controller.kind == com.itmecasey.arc_energy.Kind.CAPACITOR);
        if (!controller.formed() || controller.getLevel() == null) {
            return;
        }
        BlockPos min = controller.min();
        BlockPos max = controller.max();
        state.origin = min.subtract(controller.getBlockPos());
        state.time = controller.getLevel().getGameTime() % 24000L + partialTicks;
        state.shape = new StructureDraw.Shape(max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1,
                controller.kinds(), controller.windows(), controller.kind == com.itmecasey.arc_energy.Kind.CAPACITOR, controller.running(),
                controller.status() == ControllerBlockEntity.OVERHEATED,
                cameraPosition.x - min.getX(), cameraPosition.y - min.getY(), cameraPosition.z - min.getZ());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.shape == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(state.origin.getX(), state.origin.getY(), state.origin.getZ());
        RenderType solid = RenderTypes.entityCutoutCull(ATLAS);
        RenderType glass = RenderTypes.entityTranslucentCull(ATLAS);
        collector.submitCustomGeometry(poseStack, solid, (pose, buffer) -> {
            Quads quads = new Quads(pose, buffer, state.lightCoords);
            StructureDraw.draw(quads, state.shape, state.time);
        });
        collector.submitCustomGeometry(poseStack, glass, (pose, buffer) -> {
            Quads quads = new Quads(pose, buffer, state.lightCoords);
            quads.glassPass = true;
            StructureDraw.draw(quads, state.shape, state.time);
        });
        poseStack.popPose();
    }

    // no @Override: only NeoForge has this on the renderer
    public net.minecraft.world.phys.AABB getRenderBoundingBox(ControllerBlockEntity controller) {
        return controller.getRenderBoundingBox();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 320;
    }
}
