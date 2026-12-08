package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.PanicFeature;
import dev.zentrix.feature.SwingAnimationsFeature;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
   @Inject(
      method = "renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", shift = Shift.AFTER)
   )
   private void zentrix$viewModel(
      AbstractClientPlayerEntity player,
      float tickProgress,
      float pitch,
      Hand hand,
      float swingProgress,
      ItemStack item,
      float equipProgress,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      int light,
      CallbackInfo ci
   ) {
      if (PanicFeature.isActive() || item.isEmpty() || !Modules.VIEW_MODEL.on()) {
         return;
      }

      float tx;
      float ty;
      float tz;
      if (hand == Hand.MAIN_HAND) {
         tx = Modules.VM_MAIN_X.value;
         ty = Modules.VM_MAIN_Y.value;
         tz = Modules.VM_MAIN_Z.value;
      } else {
         tx = Modules.VM_OFF_X.value;
         ty = Modules.VM_OFF_Y.value;
         tz = Modules.VM_OFF_Z.value;
      }

      if (tx != 0.0F || ty != 0.0F || tz != 0.0F) {
         matrices.translate(tx, ty, tz);
      }

      float sc = Modules.VM_SCALE.value;
      if (Math.abs(sc - 1.0F) > 0.001F) {
         matrices.scale(sc, sc, sc);
      }
   }

   @Inject(
      method = "applySwingOffset(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/Arm;F)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void zentrix$customSwingOffset(MatrixStack matrices, Arm arm, float swingProgress, CallbackInfo ci) {
      if (SwingAnimationsFeature.isActive()) {
         SwingAnimationsFeature.apply(matrices, arm, swingProgress, 0.0F);
         ci.cancel();
      }
   }
}
