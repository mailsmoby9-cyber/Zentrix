package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Passive client-side anticheat bot filter.
 * Sends zero packets and inspects only already-replicated tab/profile/UUID data.
 */
public final class AntiBotFeature {
   private AntiBotFeature() {
   }

   public static boolean isBot(Entity entity) {
      if (PanicFeature.isActive() || !Modules.ANTI_BOT.on() || !(entity instanceof PlayerEntity p)) {
         return false;
      }

      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null || mc.player == null || p == mc.player) {
         return false;
      }

      // 1. UUID check: anticheat bots frequently use non-v3/v4 UUIDs or fake blank names
      if (Modules.AB_UUID.value) {
         UUID id = p.getUuid();
         if (id == null) {
            return true;
         }

         int ver = id.version();
         // Standard Minecraft players use v4 (online) or v3 (offline/cracked) UUIDs
         if (ver != 4 && ver != 3) {
            return true;
         }

         String name = p.getName().getString();
         if (name == null || name.isBlank() || name.length() > 16 || name.contains("§")) {
            return true;
         }
      }

      // 2. Tab list check: real players in multiplayer appear in the network player list
      ClientPlayNetworkHandler nh = mc.getNetworkHandler();
      if (nh != null && !mc.isInSingleplayer()) {
         PlayerListEntry entry = nh.getPlayerListEntry(p.getUuid());
         if (Modules.AB_TAB.value && entry == null) {
            return true;
         }

         if (Modules.AB_PING.value && entry != null && entry.getLatency() <= 0 && p.age < 80) {
            return true;
         }
      }

      return false;
   }
}
