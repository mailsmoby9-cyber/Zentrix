package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.PanicFeature;
import java.util.WeakHashMap;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ItemPhysics: makes dropped items lie flat on the ground and gently tumble while airborne.
 * Strictly visual physics — no floating item name tags.
 */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
   @Shadow
   @Final
   private Random random;

   @Unique
   private static final WeakHashMap<ItemEntityRenderState, Boolean> ZENTRIX$ON_GROUND = new WeakHashMap<>();

   @Inject(
      method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V",
      at = @At("TAIL")
   )
   private void zentrix$trackGround(ItemEntity entity, ItemEntityRenderState state, float tickProgress, CallbackInfo ci) {
      if (!PanicFeature.isActive() && Modules.ITEM_PHYSICS.on() && state != null && entity != null) {
         ZENTRIX$ON_GROUND.put(state, entity.isOnGround());
      }
   }

   @Inject(
      method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void zentrix$itemPhysicsRender(
      ItemEntityRenderState state,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      CameraRenderState cameraState,
      CallbackInfo ci
   ) {
      if (PanicFeature.isActive() || !Modules.ITEM_PHYSICS.on() || state.itemRenderState.isEmpty()) {
         return;
      }

      boolean onGround = Boolean.TRUE.equals(ZENTRIX$ON_GROUND.get(state));
      Box box = state.itemRenderState.getModelBoundingBox();

      matrices.push();
      float flatY = (float)Math.max(0.025, Math.min(0.08, (box.maxY - box.minY) * 0.14));
      matrices.translate(0.0F, flatY, 0.0F);
      // Random natural yaw orientation per dropped item
      float yawDeg = (state.uniqueOffset * 57.29578F) % 360.0F;
      matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yawDeg));

      if (onGround) {
         // Lie cleanly flat on the ground surface
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
      } else if (Modules.IP_SPIN.value) {
         // Smooth tumbling spin while falling in midair
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(state.age * 16.0F));
         matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(state.age * 11.0F));
      } else {
         matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));
      }

      ItemEntityRenderer.render(matrices, queue, state.light, state, this.random, box);
      matrices.pop();
      ci.cancel();
   }
}
