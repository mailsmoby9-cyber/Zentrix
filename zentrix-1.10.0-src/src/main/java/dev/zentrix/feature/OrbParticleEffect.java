package dev.zentrix.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;

public record OrbParticleEffect(int color, float scale, int life) implements ParticleEffect {
   public static final MapCodec<OrbParticleEffect> CODEC = RecordCodecBuilder.mapCodec(
      instance -> instance.group(
            Codec.INT.fieldOf("color").forGetter(OrbParticleEffect::color),
            Codec.FLOAT.fieldOf("scale").forGetter(OrbParticleEffect::scale),
            Codec.INT.fieldOf("life").forGetter(OrbParticleEffect::life)
         )
         .apply(instance, OrbParticleEffect::new)
   );
   public static final PacketCodec<RegistryByteBuf, OrbParticleEffect> PACKET_CODEC = PacketCodec.tuple(
      PacketCodecs.INTEGER,
      OrbParticleEffect::color,
      PacketCodecs.FLOAT,
      OrbParticleEffect::scale,
      PacketCodecs.VAR_INT,
      OrbParticleEffect::life,
      OrbParticleEffect::new
   );

   public ParticleType<?> getType() {
      return ModParticles.GLOW_ORB;
   }
}
