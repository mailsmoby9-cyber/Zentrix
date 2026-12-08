package dev.zentrix.feature;

import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.PendingParticleFactory;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.particle.BillboardParticle.RenderType;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;

public final class GlowOrbParticle extends BillboardParticle {
   private static final float TWO_PI = (float) (Math.PI * 2);
   private final float baseScale;
   private final float baseAlpha;
   private final float fadeStep;

   private GlowOrbParticle(
      ClientWorld world, double x, double y, double z, double velocityX, double velocityY, double velocityZ, OrbParticleEffect effect, SpriteProvider sprites
   ) {
      super(world, x, y, z, velocityX, velocityY, velocityZ, sprites.getFirst());
      this.baseScale = Math.max(0.05F, effect.scale());
      this.baseAlpha = 0.94F;
      this.maxAge = Math.max(1, effect.life());
      this.fadeStep = 1.0F / this.maxAge;
      this.collidesWithWorld = false;
      this.gravityStrength = -0.0022F;
      this.velocityMultiplier = 0.985F;
      float angle = this.random.nextFloat() * (float) (Math.PI * 2);
      float drift = 0.035F + this.random.nextFloat() * 0.055F;
      this.velocityX = MathHelper.cos(angle) * drift;
      this.velocityZ = MathHelper.sin(angle) * drift;
      this.velocityY = 0.032F + this.random.nextFloat() * 0.05F;
      this.scale = this.baseScale * (0.85F + this.random.nextFloat() * 0.35F);
      this.setColor((effect.color() >> 16 & 0xFF) / 255.0F, (effect.color() >> 8 & 0xFF) / 255.0F, (effect.color() & 0xFF) / 255.0F);
      this.setAlpha(this.baseAlpha);
   }

   public void tick() {
      super.tick();
      if (this.age < this.maxAge) {
         float remaining = 1.0F - this.age * this.fadeStep;
         this.setAlpha(this.baseAlpha * remaining * remaining);
         this.scale = this.baseScale * (0.45F + 0.55F * remaining);
      }
   }

   protected RenderType getRenderType() {
      return RenderType.PARTICLE_ATLAS_TRANSLUCENT;
   }

   public static final class Factory implements PendingParticleFactory<OrbParticleEffect> {
      public ParticleFactory<OrbParticleEffect> create(FabricSpriteProvider spriteProvider) {
         return (effect, world, x, y, z, velocityX, velocityY, velocityZ, random) -> new GlowOrbParticle(
            world, x, y, z, velocityX, velocityY, velocityZ, effect, spriteProvider
         );
      }
   }
}
