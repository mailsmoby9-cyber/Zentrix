package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
   @Inject(method = "getTargetingMargin()F", at = @At("RETURN"), cancellable = true)
   private void zentrix$expandHitbox(CallbackInfoReturnable<Float> cir) {
      if (Modules.HITBOXES.on()) {
         float add = Modules.HB_SIZE.value;
         if (!(add <= 0.001F)) {
            Entity self = (Entity)(Object)this;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.player != null && self != mc.player) {
               if (self instanceof LivingEntity && self.isAlive() && !self.isSpectator()) {
                  if (self instanceof PlayerEntity p) {
                     if (Modules.HB_IGNORE_FRIENDS.value && UiState.hasFriend(p.getName().getString())) {
                        return;
                     }
                  } else if (Modules.HB_PLAYERS_ONLY.value) {
                     return;
                  }

                  cir.setReturnValue((Float)cir.getReturnValue() + add);
               }
            }
         }
      }
   }

   @Inject(method = "slowMovement(Lnet/minecraft/block/BlockState;Lnet/minecraft/util/math/Vec3d;)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$noSlowCobwebs(BlockState state, Vec3d multiplier, CallbackInfo ci) {
      if (Modules.NO_SLOW.on() && Modules.NS_WEBS.value) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc != null && (Object)this == mc.player && state != null && state.isOf(Blocks.COBWEB)) {
            ci.cancel();
         }
      }
   }
}
