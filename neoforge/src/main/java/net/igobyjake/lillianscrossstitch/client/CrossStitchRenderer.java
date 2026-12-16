package net.igobyjake.lillianscrossstitch.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.igobyjake.lillianscrossstitch.block.CrossStitchBlockEntity;
import net.igobyjake.lillianscrossstitch.block.FramedCrossStitchBlock;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** Draws a hung cross stitch: one flat rectangle with the piece's cached texture on it. */
public class CrossStitchRenderer implements BlockEntityRenderer<CrossStitchBlockEntity, CrossStitchRenderer.State> {
    /** How far the picture stands off the wall, in blocks. */
    private static final float DEPTH = 1F / 32F;

    public static class State extends BlockEntityRenderState {
        public @Nullable Identifier texture;
        public float width;
        public float height;
        public Direction facing = Direction.NORTH;
    }

    public CrossStitchRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CrossStitchBlockEntity blockEntity, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.facing = blockEntity.getBlockState().getValue(FramedCrossStitchBlock.FACING);
        boolean round = blockEntity.getBlockState().getBlock() instanceof FramedCrossStitchBlock block && block.isRound();
        PatternTextures.Piece piece = PatternTextures.get(blockEntity.getPattern(), round);
        state.texture = piece.texture();
        state.width = piece.width();
        state.height = piece.height();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.texture == null) return;
        float halfWidth = state.width / 2F, halfHeight = state.height / 2F;
        int light = state.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        // unrotated, the picture faces south (+z) and hangs on the block's north side
        poseStack.rotate(new Quaternionf().rotateY((float) Math.toRadians(-state.facing.toYRot())));
        poseStack.translate(0F, 0F, -0.5F + DEPTH);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(state.texture), (pose, vertices) -> {
            vertex(vertices, pose, -halfWidth, -halfHeight, 0F, 1F, light);
            vertex(vertices, pose, halfWidth, -halfHeight, 1F, 1F, light);
            vertex(vertices, pose, halfWidth, halfHeight, 1F, 0F, light);
            vertex(vertices, pose, -halfWidth, halfHeight, 0F, 0F, light);
        });
        poseStack.popPose();
    }

    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float u, float v, int light) {
        // The normal points straight up whichever wall the piece hangs on, so the cloth is lit the same
        // (and at full brightness for the light level) on every wall instead of going grey on some.
        vertices.addVertex(pose, x, y, 0F).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0F, 1F, 0F);
    }
}
