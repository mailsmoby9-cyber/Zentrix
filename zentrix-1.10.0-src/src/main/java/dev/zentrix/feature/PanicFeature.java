package dev.zentrix.feature;

import dev.zentrix.core.Config;
import dev.zentrix.core.I18n;
import dev.zentrix.core.Module;
import dev.zentrix.core.Modules;
import dev.zentrix.core.Notifications;
import dev.zentrix.core.Session;
import dev.zentrix.core.UiState;
import dev.zentrix.ui.ClickGuiScreen;
import dev.zentrix.ui.ZentrixTitleScreen;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;

public final class PanicFeature {
   public static final String DEFAULT_UNLOCK_CODE = "0909";
   private static boolean active = false;
   private static final Set<String> savedModules = new LinkedHashSet<>();

   private PanicFeature() {
   }

   public static String unlockCode() {
      String c = UiState.panicCode;
      return c == null || c.trim().isEmpty() ? DEFAULT_UNLOCK_CODE : c.trim();
   }

   public static boolean isActive() {
      return active;
   }

   public static Set<String> savedModules() {
      return savedModules;
   }

   public static void loadState(boolean panicActive, Set<String> saved) {
      active = panicActive;
      savedModules.clear();
      if (saved != null) {
         savedModules.addAll(saved);
      }

      if (active) {
         Module.setEmergencyOff(true);
         disableAllSilent();
         Session.greeted = true;
         Session.authenticated = true;
      } else {
         Module.setEmergencyOff(false);
      }
   }

   public static void activate(MinecraftClient mc) {
      if (active) {
         return;
      }

      boolean clearChat = Modules.PANIC_CLEAR_CHAT.value;
      savedModules.clear();

      for (Module m : Modules.ALL) {
         if (m != Modules.PANIC && m.enabled) {
            savedModules.add(m.name);
         }
      }

      active = true;
      // Аварийный режим: гасит ВСЕ модули (даже те 46, что не проверяют isActive)
      // и не трогает сохранённый выбор пользователя — он лежит в savedModules.
      Module.setEmergencyOff(true);
      disableAllSilent();
      Session.greeted = true;
      Session.authenticated = true;
      Notifications.clear();
      TargetEspFeature.clear();
      ParticlesFeature.clear();
      AmbienceFeature.clear();
      CombatTracker.clear();
      TriggerBotFeature.reset();
      ArrowsFeature.clear();
      CooldownTracker.clear();
      if (mc != null) {
         if (mc.currentScreen instanceof ClickGuiScreen) {
            mc.setScreen(null);
         } else if (mc.currentScreen instanceof ZentrixTitleScreen) {
            mc.setScreen(new TitleScreen());
         }

         if (mc.options != null) {
            double g = mc.options.getGamma().getValue();
            if (g > 1.0) {
               mc.options.getGamma().setValue(1.0);
            }
         }

         if (clearChat && mc.inGameHud != null && mc.inGameHud.getChatHud() != null) {
            mc.inGameHud.getChatHud().clear(true);
         }
      }

      Config.save();
   }

   public static void deactivate(MinecraftClient mc) {
      if (!active) {
         return;
      }

      active = false;
      Module.setEmergencyOff(false);
      Modules.PANIC.enabled = false;
      if (savedModules.isEmpty()) {
         Modules.HUD.enabled = true;
      } else {
         for (Module m : Modules.ALL) {
            if (m != Modules.PANIC) {
               m.enabled = savedModules.contains(m.name);
            }
         }
      }

      savedModules.clear();
      Config.save();
      Notifications.info("Panic", I18n.t("Client restored"));
   }

   public static boolean interceptChat(String rawMessage) {
      if (rawMessage == null) {
         return false;
      }

      String trimmed = rawMessage.trim();
      if (active) {
         if (unlockCode().equals(trimmed)) {
            deactivate(MinecraftClient.getInstance());
            return true;
         }
         return false;
      }

      // Allow configuring custom panic unlock code cleanly without leaking to server chat:
      // .panic code <newCode>
      String lower = trimmed.toLowerCase(Locale.ROOT);
      if (lower.startsWith(".panic code ")) {
         String newCode = trimmed.substring(12).trim();
         if (!newCode.isEmpty() && newCode.length() <= 24) {
            UiState.panicCode = newCode;
            Config.save();
            Notifications.info("Panic", I18n.t("Code updated") + ": " + newCode);
         } else {
            Notifications.info("Panic", I18n.t("Current code") + ": " + unlockCode());
         }
         return true;
      }

      return false;
   }

   private static void disableAllSilent() {
      for (Module m : Modules.ALL) {
         m.enabled = false;
      }
   }
}
