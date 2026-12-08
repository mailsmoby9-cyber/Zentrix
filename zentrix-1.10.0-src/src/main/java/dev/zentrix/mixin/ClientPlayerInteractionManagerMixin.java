package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.CombatExtrasFeature;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
   @Shadow
   private int blockBreakingCooldown;
   @Shadow
   private float currentBreakingProgress;

   @Inject(method = "updateBlockBreakingProgress(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)Z", at = @At("HEAD"))
   private void zentrix$fastBreakHead(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
      if (Modules.FAST_BREAK.on()) {
         if (Modules.FB_NO_DELAY.value && this.blockBreakingCooldown > 0) {
            this.blockBreakingCooldown = 0;
         }
      }
   }

   @Inject(method = "updateBlockBreakingProgress(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Direction;)Z", at = @At("RETURN"))
   private void zentrix$fastBreakBoost(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
      if (Modules.FAST_BREAK.on()) {
         float speed = Modules.FB_SPEED.value;
         if (speed > 1.01F && this.currentBreakingProgress > 0.0F && this.currentBreakingProgress < 1.0F) {
            float extra = (speed - 1.0F) * 0.06F;
            this.currentBreakingProgress = Math.min(1.0F, this.currentBreakingProgress + extra);
         }
      }
   }

   @Inject(method = "attackEntity(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;)V", at = @At("HEAD"))
   private void zentrix$onPlayerAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc != null && player == mc.player) {
         CombatExtrasFeature.onPlayerAttack(mc, target);
      }
   }
}
