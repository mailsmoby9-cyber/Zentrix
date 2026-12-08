package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.CooldownTracker;
import dev.zentrix.feature.PanicFeature;
import dev.zentrix.feature.TpsTracker;
import dev.zentrix.feature.UtilityFeatures;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.CooldownUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
   @Inject(method = "sendChatMessage(Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$panicUnlockChat(String content, CallbackInfo ci) {
      if (PanicFeature.interceptChat(content)) {
         ci.cancel();
      }
   }

   @Inject(method = "onGameJoin(Lnet/minecraft/network/packet/s2c/play/GameJoinS2CPacket;)V", at = @At("TAIL"))
   private void zentrix$onServerJoin(GameJoinS2CPacket packet, CallbackInfo ci) {
      TpsTracker.reset();
      CooldownTracker.clear();
   }

   @Inject(method = "onWorldTimeUpdate(Lnet/minecraft/network/packet/s2c/play/WorldTimeUpdateS2CPacket;)V", at = @At("TAIL"))
   private void zentrix$trackTps(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
      TpsTracker.onWorldTimePacket();
   }

   @Inject(method = "onCooldownUpdate(Lnet/minecraft/network/packet/s2c/play/CooldownUpdateS2CPacket;)V", at = @At("TAIL"))
   private void zentrix$trackCooldown(CooldownUpdateS2CPacket packet, CallbackInfo ci) {
      if (!PanicFeature.isActive() && packet != null) {
         CooldownTracker.onServerCooldown(packet.cooldownGroup(), packet.cooldown());
      }
   }

   @Inject(method = "onEntityVelocityUpdate(Lnet/minecraft/network/packet/s2c/play/EntityVelocityUpdateS2CPacket;)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$scaleVelocity(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
      if (!PanicFeature.isActive() && Modules.VELOCITY.on()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc != null && mc.player != null) {
            if (packet.getEntityId() == mc.player.getId()) {
               double h = Modules.VEL_H.value * 0.01;
               double v = Modules.VEL_V.value * 0.01;
               if (h <= 0.001 && v <= 0.001) {
                  ci.cancel();
               } else if (!(h >= 0.999) || !(v >= 0.999)) {
                  Vec3d vel = packet.getVelocity();
                  mc.execute(() -> {
                     if (mc.player != null) {
                        mc.player.setVelocity(vel.x * h, vel.y * v, vel.z * h);
                     }
                  });
                  ci.cancel();
               }
            }
         }
      }
   }

   @Inject(method = "onGameMessage(Lnet/minecraft/network/packet/s2c/play/GameMessageS2CPacket;)V", at = @At("TAIL"))
   private void zentrix$onGameMessage(GameMessageS2CPacket packet, CallbackInfo ci) {
      if (!PanicFeature.isActive() && packet != null && packet.content() != null) {
         String msg = packet.content().getString();
         CooldownTracker.onServerMessage(msg);
         if (Modules.AUTO_GG.on() && !packet.overlay()) {
            UtilityFeatures.onChatMessage(msg);
         }
      }
   }
}
