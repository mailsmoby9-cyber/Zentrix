package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * 100% custom non-vanilla synthesized PvP hit & kill sounds (assets/zentrix/sounds/*.ogg).
 */
public final class HitSoundsFeature {
   private static final SoundEvent[] HIT_SOUNDS = new SoundEvent[]{
      SoundEvent.of(Identifier.of("zentrix", "hit_skeet")),
      SoundEvent.of(Identifier.of("zentrix", "hit_neverlose")),
      SoundEvent.of(Identifier.of("zentrix", "hit_fatality")),
      SoundEvent.of(Identifier.of("zentrix", "hit_osu")),
      SoundEvent.of(Identifier.of("zentrix", "hit_bubble")),
      SoundEvent.of(Identifier.of("zentrix", "hit_crystal")),
      SoundEvent.of(Identifier.of("zentrix", "hit_rust")),
      SoundEvent.of(Identifier.of("zentrix", "hit_laser")),
      SoundEvent.of(Identifier.of("zentrix", "hit_bell")),
      SoundEvent.of(Identifier.of("zentrix", "hit_click"))
   };
   private static final SoundEvent KILL_SOUND = SoundEvent.of(Identifier.of("zentrix", "kill_confirm"));
   private static long lastPlayNs = 0L;

   private HitSoundsFeature() {
   }

   public static void onHit(boolean critical) {
      if (PanicFeature.isActive() || !Modules.HIT_SOUNDS.on()) {
         return;
      }

      long now = System.nanoTime();
      if (now - lastPlayNs < 55_000_000L) {
         return;
      }
      lastPlayNs = now;

      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null || mc.getSoundManager() == null) {
         return;
      }

      float vol = Math.max(0.1F, Math.min(1.5F, Modules.HS_VOLUME.value));
      float basePitch = Math.max(0.5F, Math.min(2.0F, Modules.HS_PITCH.value));
      float pitch = critical ? Math.min(2.0F, basePitch * 1.10F) : basePitch;
      int idx = Math.max(0, Math.min(HIT_SOUNDS.length - 1, Modules.HS_SOUND.index));

      mc.getSoundManager().play(PositionedSoundInstance.ui(HIT_SOUNDS[idx], pitch, vol));
   }

   public static void onKill() {
      if (PanicFeature.isActive() || !Modules.HIT_SOUNDS.on() || !Modules.HS_KILL_SOUND.value) {
         return;
      }

      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null || mc.getSoundManager() == null) {
         return;
      }

      float vol = Math.max(0.15F, Math.min(1.5F, Modules.HS_VOLUME.value * 1.05F));
      float pitch = Math.max(0.6F, Math.min(2.0F, Modules.HS_PITCH.value * 1.04F));
      mc.getSoundManager().play(PositionedSoundInstance.ui(KILL_SOUND, pitch, vol));
   }
}
