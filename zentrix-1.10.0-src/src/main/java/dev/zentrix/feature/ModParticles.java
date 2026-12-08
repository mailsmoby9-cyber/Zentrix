package dev.zentrix.feature;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.ParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModParticles {
   public static final ParticleType<OrbParticleEffect> GLOW_ORB = FabricParticleTypes.complex(OrbParticleEffect.CODEC, OrbParticleEffect.PACKET_CODEC);

   private ModParticles() {
   }

   public static void register() {
      Registry.register(Registries.PARTICLE_TYPE, Identifier.of("zentrix", "glow_orb"), GLOW_ORB);
   }
}
