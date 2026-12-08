package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.feature.PanicFeature;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.BlockDustParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
   private static final Set<String> HIDDEN = Set.of(
      "explosion",
      "explosion_emitter",
      "block",
      "block_crumble",
      "block_marker",
      "bubble",
      "bubble_pop",
      "bubble_column_up",
      "current_down",
      "entity_effect",
      "ambient_entity_effect"
   );

   @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("HEAD"), cancellable = true)
   private void zentrix$hideByType(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz, CallbackInfoReturnable<Particle> cir) {
      if (PanicFeature.isActive()) {
         return;
      }

      if (Modules.NO_RENDER.on() && Modules.NR_PARTICLES.value) {
         Identifier id = Registries.PARTICLE_TYPE.getId(effect.getType());
         if (id != null && "minecraft".equals(id.getNamespace()) && HIDDEN.contains(id.getPath())) {
            cir.setReturnValue(null);
            return;
         }
      }

      // FpsBoost & Performance profile: cull far world particles for smoother frame pacing
      boolean fpsPart = Modules.FPS_BOOST.on() && Modules.FPS_PARTICLES.value;
      boolean perfMode = Modules.APPEARANCE.on() && Modules.GFX_QUALITY.index == 2;
      if (fpsPart || perfMode) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc != null && mc.player != null) {
            double maxD = fpsPart ? Modules.FPS_DIST.value * 0.75 : 24.0;
            double dx = x - mc.player.getX();
            double dy = y - mc.player.getY();
            double dz = z - mc.player.getZ();
            if (dx * dx + dy * dy + dz * dz > maxD * maxD) {
               cir.setReturnValue(null);
            }
         }
      }
   }

   @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$hideBlockDust(Particle particle, CallbackInfo ci) {
      if (!PanicFeature.isActive() && Modules.NO_RENDER.on() && Modules.NR_PARTICLES.value && particle instanceof BlockDustParticle) {
         ci.cancel();
      }
   }
}
