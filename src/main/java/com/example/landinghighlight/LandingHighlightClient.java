package com.example.landinghighlight;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public class LandingHighlightClient implements ClientModInitializer {
    private static final double MIN_FALL = 5.0;
    private static final double MAX_RAYCAST = 128.0;

    private static Object lastWorld = null;
    private static double lastY = Double.NaN;
    private static double peakY = Double.NaN;
    private static double fallDistance = 0;

    @Override
    public void onInitializeClient() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            MinecraftClient client = MinecraftClient.getInstance();
            ClientPlayerEntity player = client.player;
            if (player == null || client.world == null) return;
            if (player.isSpectator() || player.getAbilities().flying) return;

            updateFall(player);
            if (fallDistance <= MIN_FALL) return;

            Vec3d start = player.getPos();
            Vec3d end = start.add(0, -MAX_RAYCAST, 0);

            BlockHitResult hit = client.world.raycast(new RaycastContext(
                start, end,
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                player
            ));
            if (hit.getType() != HitResult.Type.BLOCK) return;

            BlockPos pos = hit.getBlockPos();
            Vec3d camPos = context.camera().getPos();

            MatrixStack matrices = context.matrixStack();
            VertexConsumerProvider consumers = context.consumers();
            if (consumers == null) return;

            matrices.push();
            matrices.translate(
                pos.getX() - camPos.x,
                pos.getY() - camPos.y,
                pos.getZ() - camPos.z
            );

            VertexConsumer vc = consumers.getBuffer(RenderLayer.getLines());
            WorldRenderer.drawBox(matrices, vc, 0, 0, 0, 1, 1, 1, 1.0f, 0.2f, 0.2f, 0.9f);

            matrices.pop();

            if (consumers instanceof VertexConsumerProvider.Immediate immediate) {
                immediate.draw();
            }
        });
    }

    private static void updateFall(ClientPlayerEntity player) {
        double curY = player.getY();
        if (player.getWorld() != lastWorld || Double.isNaN(lastY) || Math.abs(curY - lastY) > 50) {
            lastWorld = player.getWorld();
            lastY = curY;
            peakY = curY;
            fallDistance = 0;
            return;
        }
        boolean reset = player.isOnGround() || player.isTouchingWater() || player.isClimbing();
        if (reset) {
            peakY = curY;
            fallDistance = 0;
        } else {
            if (curY >= lastY) peakY = curY;
            double fd = peakY - curY;
            fallDistance = fd > 0 ? fd : 0;
        }
        lastY = curY;
    }
}
