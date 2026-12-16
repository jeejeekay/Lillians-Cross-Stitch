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
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * Draws a framed cross stitch: a board one pixel (1/16 block) thick with the piece's cached texture
 * on its face, either flat against a wall or leaning back on a small easel. Everything uses the one
 * texture: the edges, the back and the easel are painted with a plain wood pixel taken from the frame.
 */
public class CrossStitchRenderer implements BlockEntityRenderer<CrossStitchBlockEntity, CrossStitchRenderer.State> {
    /** How thick the piece is: one pixel of a block, like a painting. */
    private static final float THICKNESS = 1F / 16F;
    /** A standing piece leans back this far from upright. */
    private static final float LEAN = (float) Math.toRadians(30);
    private static final float LEAN_COS = (float) Math.cos(LEAN), LEAN_SIN = (float) Math.sin(LEAN);
    /** The easel's back leg slopes this far the other way. */
    private static final float BACK_LEG = (float) Math.toRadians(20);
    /** How high off the ground the easel's ledge holds the bottom of the piece. */
    private static final float LEDGE = 3F / 16F;
    private static final float BAR = 1F / 16F;
    /** A round piece's edge is made of this many flat strips. */
    private static final int ROUND_SIDES = 24;

    public static class State extends BlockEntityRenderState {
        public @Nullable Identifier texture;
        public float width, height;
        public float woodU, woodV;
        public float yaw;
        public boolean standing;
        public boolean round;
    }

    public CrossStitchRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CrossStitchBlockEntity blockEntity, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        BlockState block = blockEntity.getBlockState();
        state.round = block.getBlock() instanceof FramedCrossStitchBlock framed && framed.isRound();
        state.standing = block.getValue(FramedCrossStitchBlock.STANDING);
        state.yaw = block.getValue(FramedCrossStitchBlock.ROTATION) * 22.5F;
        PatternTextures.Piece piece = PatternTextures.get(blockEntity.getPattern(), state.round, blockEntity.getDisplay());
        state.texture = piece.texture(System.currentTimeMillis());
        state.width = piece.width();
        state.height = piece.height();
        state.woodU = piece.woodU();
        state.woodV = piece.woodV();
    }

    // A piece can be bigger than its block (bigger stitch sizes) and a standing one leans out of it,
    // so it has to stay drawn while its own block is off screen.
    @Override
    public AABB getRenderBoundingBox(CrossStitchBlockEntity blockEntity) {
        float reach = 1F + Math.max(1F, blockEntity.getDisplay().scaleFactor()) * 1.5F;
        return new AABB(blockEntity.getBlockPos()).inflate(reach);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.texture == null) return;
        RenderType type = RenderTypes.entityCutout(state.texture);
        float w = state.width, h = state.height;
        int light = state.lightCoords;
        float u = state.woodU, v = state.woodV;
        boolean round = state.round;

        poseStack.pushPose();
        // unrotated, the picture faces south (+z)
        poseStack.translate(0.5F, 0F, 0.5F);
        poseStack.rotate(new Quaternionf().rotateY((float) Math.toRadians(-state.yaw)));

        if (!state.standing) {
            // flat against the block behind it, centred on its own block
            poseStack.translate(0F, 0.5F - h / 2F, -0.5F);
            collector.submitCustomGeometry(poseStack, type, (pose, vertices) -> piece(vertices, pose, w, h, round, false, u, v, light));
            poseStack.popPose();
            return;
        }

        // On the easel. Everything that leans is drawn in a tilted space whose origin is the middle of
        // the ledge: x across, y up the slope, z out of the picture.
        float legX = Math.max(BAR, Math.min(w / 2F - BAR, 5F / 16F));
        float legTop = h * 0.8F;
        poseStack.pushPose();
        poseStack.translate(0F, LEDGE, BAR);
        poseStack.rotate(new Quaternionf().rotateX(-LEAN));
        collector.submitCustomGeometry(poseStack, type, (pose, vertices) -> {
            piece(vertices, pose, w, h, round, true, u, v, light);
            float foot = -LEDGE / LEAN_COS;   // down the slope to the ground
            box(vertices, pose, -legX - BAR / 2F, foot, -BAR, -legX + BAR / 2F, legTop, 0F, u, v, light, false);
            box(vertices, pose, legX - BAR / 2F, foot, -BAR, legX + BAR / 2F, legTop, 0F, u, v, light, false);
            box(vertices, pose, -legX - BAR, -BAR, -BAR, legX + BAR, 0F, THICKNESS + BAR, u, v, light, false);
        });
        poseStack.popPose();

        // the back leg, from where it meets the front legs down to the ground behind
        float jointY = LEDGE + legTop * LEAN_COS;
        float jointZ = BAR - legTop * LEAN_SIN - BAR / 2F;
        float length = jointY / (float) Math.cos(BACK_LEG);
        poseStack.translate(0F, jointY, jointZ);
        poseStack.rotate(new Quaternionf().rotateX(BACK_LEG));
        collector.submitCustomGeometry(poseStack, type, (pose, vertices) ->
                box(vertices, pose, -BAR / 2F, -length, -BAR / 2F, BAR / 2F, 0F, BAR / 2F, u, v, light, false));
        poseStack.popPose();
    }

    /**
     * The framed piece itself, standing on y = 0 with its back at z = 0 and its face at z = THICKNESS.
     * The back is only drawn when it can be seen (on the easel).
     */
    private static void piece(VertexConsumer vertices, PoseStack.Pose pose, float w, float h, boolean round, boolean withBack, float u, float v, int light) {
        float x0 = -w / 2F, x1 = w / 2F, z = THICKNESS;
        // The face. Its normal points straight up whichever way the piece is turned, so the cloth is lit
        // the same (and at full brightness for the light level) everywhere instead of going grey.
        vertex(vertices, pose, x0, 0F, z, 0F, 1F, light, 0F, 1F, 0F, false);
        vertex(vertices, pose, x1, 0F, z, 1F, 1F, light, 0F, 1F, 0F, false);
        vertex(vertices, pose, x1, h, z, 1F, 0F, light, 0F, 1F, 0F, false);
        vertex(vertices, pose, x0, h, z, 0F, 0F, light, 0F, 1F, 0F, false);
        if (!round) {
            box(vertices, pose, x0, 0F, 0F, x1, h, z, u, v, light, true);
            if (!withBack) return;
            vertex(vertices, pose, x1, 0F, 0F, u, v, light, 0F, 0F, -1F, true);
            vertex(vertices, pose, x0, 0F, 0F, u, v, light, 0F, 0F, -1F, true);
            vertex(vertices, pose, x0, h, 0F, u, v, light, 0F, 0F, -1F, true);
            vertex(vertices, pose, x1, h, 0F, u, v, light, 0F, 0F, -1F, true);
            return;
        }
        float radius = w / 2F, midY = h / 2F;
        for (int i = 0; i < ROUND_SIDES; i++) {
            double a0 = 2 * Math.PI * i / ROUND_SIDES, a1 = 2 * Math.PI * (i + 1) / ROUND_SIDES, am = (a0 + a1) / 2;
            float ax = radius * (float) Math.cos(a0), ay = midY + radius * (float) Math.sin(a0);
            float bx = radius * (float) Math.cos(a1), by = midY + radius * (float) Math.sin(a1);
            float nx = (float) Math.cos(am), ny = (float) Math.sin(am);
            // one strip of the edge
            vertex(vertices, pose, bx, by, z, u, v, light, nx, ny, 0F, true);
            vertex(vertices, pose, ax, ay, z, u, v, light, nx, ny, 0F, true);
            vertex(vertices, pose, ax, ay, 0F, u, v, light, nx, ny, 0F, true);
            vertex(vertices, pose, bx, by, 0F, u, v, light, nx, ny, 0F, true);
            if (withBack) {
                // one slice of the round back
                vertex(vertices, pose, 0F, midY, 0F, u, v, light, 0F, 0F, -1F, true);
                vertex(vertices, pose, bx, by, 0F, u, v, light, 0F, 0F, -1F, true);
                vertex(vertices, pose, ax, ay, 0F, u, v, light, 0F, 0F, -1F, true);
                vertex(vertices, pose, ax, ay, 0F, u, v, light, 0F, 0F, -1F, true);
            }
        }
    }

    /** A plain wood-coloured box. {@code skipFrontAndBack} leaves out the two big faces (the piece draws its own). */
    private static void box(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, float u, float v, int light, boolean skipFrontAndBack) {
        if (!skipFrontAndBack) {
            quad(vc, pose, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u, v, light, 0F, 0F, 1F);
            quad(vc, pose, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u, v, light, 0F, 0F, -1F);
        }
        quad(vc, pose, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u, v, light, 1F, 0F, 0F);
        quad(vc, pose, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u, v, light, -1F, 0F, 0F);
        quad(vc, pose, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u, v, light, 0F, 1F, 0F);
        quad(vc, pose, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u, v, light, 0F, -1F, 0F);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
            float dx, float dy, float dz, float u, float v, int light, float nx, float ny, float nz) {
        vertex(vc, pose, ax, ay, az, u, v, light, nx, ny, nz, true);
        vertex(vc, pose, bx, by, bz, u, v, light, nx, ny, nz, true);
        vertex(vc, pose, cx, cy, cz, u, v, light, nx, ny, nz, true);
        vertex(vc, pose, dx, dy, dz, u, v, light, nx, ny, nz, true);
    }

    /** @param turnNormal true for a normal that turns with the piece (real shading), false to use it as given */
    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light, float nx, float ny, float nz, boolean turnNormal) {
        VertexConsumer vertex = vertices.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light);
        if (turnNormal) {
            vertex.setNormal(pose, nx, ny, nz);
        } else {
            vertex.setNormal(nx, ny, nz);
        }
    }
}
