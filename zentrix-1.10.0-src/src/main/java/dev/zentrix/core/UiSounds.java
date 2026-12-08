package dev.zentrix.core;

import dev.zentrix.feature.PanicFeature;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * 100% custom non-vanilla synthesized UI feedback sounds (no vanilla Minecraft button clicks).
 */
public final class UiSounds {
   private static final SoundEvent CLICK = SoundEvent.of(Identifier.of("zentrix", "ui_click"));
   private static final SoundEvent ENABLE = SoundEvent.of(Identifier.of("zentrix", "ui_enable"));
   private static final SoundEvent DISABLE = SoundEvent.of(Identifier.of("zentrix", "ui_disable"));
   private static final SoundEvent NOTIFY = SoundEvent.of(Identifier.of("zentrix", "ui_notify"));

   private UiSounds() {
   }

   public static boolean active() {
      return !PanicFeature.isActive() && Modules.APPEARANCE.enabled && Modules.UI_SOUNDS.value;
   }

   /** Тихая громкость интерфейса: 0.35 — слышно, но не перекрывает игру. */
   public static final float UI_VOLUME = 0.35F;

   /** Не даём звукам наслаиваться: 40 мс хватает, чтобы «дребезг» от быстрых кликов ушёл. */
   private static long lastPlay;
   private static SoundEvent lastEvent;

   public static void click() {
      play(CLICK, 1.04F, UI_VOLUME);
   }

   public static void toggle(boolean enabled) {
      play(enabled ? ENABLE : DISABLE, enabled ? 1.06F : 0.94F, UI_VOLUME);
   }

   public static void notifyPing() {
      play(NOTIFY, 1.0F, UI_VOLUME);
   }

   private static void play(SoundEvent event, float pitch, float volume) {
      if (!active()) {
         return;
      }

      long now = System.currentTimeMillis();
      if (event == lastEvent && now - lastPlay < 40L) {
         return;
      }
      lastEvent = event;
      lastPlay = now;

      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc != null && mc.getSoundManager() != null) {
         mc.getSoundManager().play(PositionedSoundInstance.ui(event, pitch, volume));
      }
   }
}
