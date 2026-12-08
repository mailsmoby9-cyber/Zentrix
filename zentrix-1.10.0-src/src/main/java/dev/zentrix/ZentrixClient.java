package dev.zentrix;

import dev.zentrix.core.Account;
import dev.zentrix.core.Config;
import dev.zentrix.core.License;
import dev.zentrix.core.Module;
import dev.zentrix.core.Modules;
import dev.zentrix.core.Notifications;
import dev.zentrix.core.Session;
import dev.zentrix.feature.AmbienceFeature;
import dev.zentrix.feature.AmbienceRecovery;
import dev.zentrix.feature.AimAssistFeature;
import dev.zentrix.feature.AutoArmorFeature;
import dev.zentrix.feature.AutoShieldFeature;
import dev.zentrix.feature.AutoSprintFeature;
import dev.zentrix.feature.AutoSwapFeature;
import dev.zentrix.feature.AutoToolFeature;
import dev.zentrix.feature.AutoTotemFeature;
import dev.zentrix.feature.BowAimFeature;
import dev.zentrix.feature.ClientTimeFeature;
import dev.zentrix.feature.CombatExtrasFeature;
import dev.zentrix.feature.CombatTracker;
import dev.zentrix.feature.CooldownTracker;
import dev.zentrix.feature.FreeCamFeature;
import dev.zentrix.feature.GuiMoveFeature;
import dev.zentrix.feature.JumpCirclesFeature;
import dev.zentrix.feature.KillEffectFeature;
import dev.zentrix.feature.MovementExtrasFeature;
import dev.zentrix.feature.PanicFeature;
import dev.zentrix.feature.ParticlesFeature;
import dev.zentrix.feature.PredictionsFeature;
import dev.zentrix.feature.SafeWalkFeature;
import dev.zentrix.feature.StorageEspFeature;
import dev.zentrix.feature.TargetEspFeature;
import dev.zentrix.feature.TriggerBotFeature;
import dev.zentrix.feature.UtilityFeatures;
import dev.zentrix.feature.WorldDraw3d;
import dev.zentrix.feature.WorldExtrasFeature;
import dev.zentrix.ui.AuthScreen;
import dev.zentrix.ui.ClickGuiScreen;
import dev.zentrix.ui.HudOverlay;
import dev.zentrix.ui.LicenseScreen;
import dev.zentrix.ui.ZentrixTitleScreen;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.KeyBinding.Category;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.util.Identifier;

public final class ZentrixClient implements ClientModInitializer {
   public static final String ID = "zentrix";
   private static final Set<Integer> HELD_KEYS = new HashSet<>();

   public void onInitializeClient() {
      Config.load();
      License.load();
      Account.load();
      CombatTracker.init();
      CombatExtrasFeature.init();
      TriggerBotFeature.init();
      AimAssistFeature.init();
      BowAimFeature.init();
      AutoSwapFeature.init();
      AutoTotemFeature.init();
      AutoArmorFeature.init();
      AutoShieldFeature.init();
      KillEffectFeature.init();
      AutoSprintFeature.init();
      GuiMoveFeature.init();
      SafeWalkFeature.init();
      MovementExtrasFeature.init();
      ClientTimeFeature.init();
      AutoToolFeature.init();
      WorldExtrasFeature.init();
      StorageEspFeature.init();
      FreeCamFeature.init();
      UtilityFeatures.init();
      JumpCirclesFeature.init();
      WorldDraw3d.init();
      TargetEspFeature.init();
      PredictionsFeature.init();
      ParticlesFeature.init();
      AmbienceFeature.init();
      AmbienceRecovery.init();
      HudOverlay.init();
      Category category = Category.create(Identifier.of("zentrix", "main"));
      KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.zentrix.open", Type.KEYSYM, 344, category));
      KeyBinding autoSwapKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.zentrix.autoswap", Type.KEYSYM, 86, category));
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (PanicFeature.isActive()) {
            // Drain keybinds silently so client stays 100% indistinguishable from vanilla Minecraft
            while (open.wasPressed()) {
            }

            while (autoSwapKey.wasPressed()) {
            }

            HELD_KEYS.clear();
            return;
         }

         CooldownTracker.tick(client);
         HudOverlay.tickPotionAlerts(client);

         if (Session.greeted || !(client.currentScreen instanceof TitleScreen) && !(client.currentScreen instanceof ZentrixTitleScreen)) {
            while (open.wasPressed()) {
               if (client.currentScreen == null && Account.exists() && Session.authenticated && License.isActivated() && !License.isExpired()) {
                  client.setScreen(new ClickGuiScreen());
               }
            }

            while (autoSwapKey.wasPressed()) {
               if (Modules.AUTO_SWAP.on() && Account.exists() && Session.authenticated && License.isActivated() && !License.isExpired()) {
                  int boundCode = InputUtil.fromTranslationKey(autoSwapKey.getBoundKeyTranslationKey()).getCode();
                  AutoSwapFeature.openWheel(client, boundCode);
               }
            }

            handleModuleBinds(client);
         } else {
            Session.greeted = true;
            if (!License.isActivated() || License.isExpired()) {
               client.setScreen(new LicenseScreen());
            } else if (!Account.exists()) {
               client.setScreen(AuthScreen.register());
            } else if (Account.recordLaunchAndNeedsPassword()) {
               client.setScreen(AuthScreen.verify());
            } else {
               Session.authenticated = true;
               client.setScreen(AuthScreen.welcome());
            }
         }
      });
   }

   /**
    * Отрицательные коды — кнопки мыши (см. ClickGuiScreen), положительные — клавиши.
    * Раньше здесь был только InputUtil.isKeyPressed, поэтому бинд на мышь не срабатывал.
    */
   private static boolean isBindDown(Window window, int bind) {
      try {
         if (bind < 0) {
            long handle = window.getHandle();
            int button = -bind - 1;
            return button >= 0 && button <= 7 && GLFW.glfwGetMouseButton(handle, button) == GLFW.GLFW_PRESS;
         }
         return InputUtil.isKeyPressed(window, bind);
      } catch (Throwable ignored) {
         return false;
      }
   }

   private static void handleModuleBinds(MinecraftClient client) {
      // Бинды работают и в меню: раньше currentScreen == null глушил их внутри GUI.
      if (client.player != null && (client.currentScreen == null || client.currentScreen instanceof ClickGuiScreen) && Account.exists() && Session.authenticated && License.isActivated() && !License.isExpired()) {
         Window window = client.getWindow();
         if (window != null) {
            Set<Integer> uniqueKeys = new HashSet<>();

            for (Module m : Modules.ALL) {
               if (m.key != 0 && m.key != -1) {
                  uniqueKeys.add(m.key);
               }
            }

            Set<Integer> justPressed = null;

            for (int k : uniqueKeys) {
               boolean down = isBindDown(window, k);
               if (down) {
                  if (HELD_KEYS.add(k)) {
                     if (justPressed == null) {
                        justPressed = new HashSet<>();
                     }

                     justPressed.add(k);
                  }
               } else {
                  HELD_KEYS.remove(k);
               }
            }

            HELD_KEYS.retainAll(uniqueKeys);
            if (justPressed != null) {
               boolean changed = false;

               for (Module m : Modules.ALL) {
                  if (m.key != 0 && m.key != -1 && justPressed.contains(m.key)) {
                     if (m == Modules.PANIC) {
                        PanicFeature.activate(client);
                        return;
                     }

                     if (m == Modules.AUTO_SWAP) {
                        if (!m.on()) {
                           m.enabled = true;
                           changed = true;
                        }
                        AutoSwapFeature.openWheel(client, m.key);
                        continue;
                     }

                     m.enabled = !m.enabled;
                     Notifications.moduleToggled(m);
                     changed = true;
                  }
               }

               if (changed) {
                  Config.save();
               }
            }
         }
      } else {
         HELD_KEYS.clear();
      }
   }
}
