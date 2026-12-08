package dev.zentrix.feature;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.ClickGuiScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.AnvilScreen;
import net.minecraft.client.gui.screen.ingame.BookEditScreen;
import net.minecraft.client.gui.screen.ingame.CommandBlockScreen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.SignEditScreen;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.InputUtil.Key;
import org.lwjgl.glfw.GLFW;

public final class GuiMoveFeature {
   private static boolean activeInGui = false;

   private GuiMoveFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(GuiMoveFeature::onTick);
   }

   private static void onTick(MinecraftClient mc) {
      if (mc.player == null || mc.options == null) {
         activeInGui = false;
      } else if (!Modules.GUI_MOVE.on()) {
         if (activeInGui) {
            releaseKeys(mc);
            activeInGui = false;
         }
      } else {
         Screen scr = mc.currentScreen;
         if (scr == null) {
            if (activeInGui) {
               syncKeys(mc, false);
               activeInGui = false;
            }
         } else if (canMoveIn(scr) && mc.isWindowFocused() && !mc.isPaused()) {
            activeInGui = true;
            syncKeys(mc, true);
         } else {
            if (activeInGui) {
               releaseKeys(mc);
               activeInGui = false;
            }
         }
      }
   }

   private static boolean canMoveIn(Screen s) {
      if (s instanceof ClickGuiScreen gui) {
         return !gui.isTyping();
      } else {
         return !(s instanceof ChatScreen)
               && !(s instanceof AnvilScreen)
               && !(s instanceof SignEditScreen)
               && !(s instanceof BookEditScreen)
               && !(s instanceof CommandBlockScreen)
               && !(s instanceof CreativeInventoryScreen)
            ? s.getClass().getName().contains("ingame")
            : false;
      }
   }

   private static void syncKeys(MinecraftClient mc, boolean allowInScreen) {
      GameOptions o = mc.options;
      o.forwardKey.setPressed(isHardwareDown(mc, o.forwardKey, allowInScreen));
      o.backKey.setPressed(isHardwareDown(mc, o.backKey, allowInScreen));
      o.leftKey.setPressed(isHardwareDown(mc, o.leftKey, allowInScreen));
      o.rightKey.setPressed(isHardwareDown(mc, o.rightKey, allowInScreen));
      o.sprintKey.setPressed(isHardwareDown(mc, o.sprintKey, allowInScreen));
      if (Modules.GM_JUMP.value) {
         o.jumpKey.setPressed(isHardwareDown(mc, o.jumpKey, allowInScreen));
      }

      if (Modules.GM_SNEAK.value) {
         o.sneakKey.setPressed(isHardwareDown(mc, o.sneakKey, allowInScreen));
      }
   }

   private static void releaseKeys(MinecraftClient mc) {
      GameOptions o = mc.options;
      o.forwardKey.setPressed(false);
      o.backKey.setPressed(false);
      o.leftKey.setPressed(false);
      o.rightKey.setPressed(false);
      o.sprintKey.setPressed(false);
      o.jumpKey.setPressed(false);
      o.sneakKey.setPressed(false);
   }

   private static boolean isHardwareDown(MinecraftClient mc, KeyBinding key, boolean allowInScreen) {
      if (!allowInScreen && mc.currentScreen != null) {
         return false;
      }

      if (mc.isWindowFocused() && !mc.isPaused()) {
         Window win = mc.getWindow();
         if (win == null) {
            return false;
         }

         long handle = win.getHandle();
         if (handle == 0L) {
            return false;
         }

         Key bound = InputUtil.fromTranslationKey(key.getBoundKeyTranslationKey());
         if (bound == InputUtil.UNKNOWN_KEY) {
            return false;
         }

         return switch (bound.getCategory()) {
            case KEYSYM -> GLFW.glfwGetKey(handle, bound.getCode()) == 1;
            case MOUSE -> GLFW.glfwGetMouseButton(handle, bound.getCode()) == 1;
            case SCANCODE -> false;
            default -> throw new MatchException(null, null);
         };
      } else {
         return false;
      }
   }
}
