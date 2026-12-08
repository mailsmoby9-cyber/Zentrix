package dev.zentrix.core;

import java.util.List;
import java.util.Locale;
import org.lwjgl.glfw.GLFW;

public final class Module {
   public final String name;
   public final Category category;
   public final List<Setting> settings;
   /** Только через setEnabled(): ручная правка флага ломала «Панику». */
   public boolean enabled;

   /** Дополнительный выключатель: паника гасит всё, не трогая сохранённый выбор модулей. */
   private static boolean emergencyOff;

   public static void setEmergencyOff(boolean off) {
      emergencyOff = off;
   }

   public static boolean emergencyOff() {
      return emergencyOff;
   }

   /** Работает ли модуль прямо сейчас (включён и не в аварийном режиме). */
   public boolean on() {
      return this.enabled && !emergencyOff;
   }

   public void setEnabled(boolean v) {
      this.enabled = v;
   }
   public int key = -1;
   private String description = "";

   public Module(String name, Category category, Setting... settings) {
      this(name, category, false, settings);
   }

   public Module(String name, Category category, boolean enabled, Setting... settings) {
      this.name = name;
      this.category = category;
      this.enabled = enabled;
      this.settings = List.of(settings);
   }

   public Module desc(String text) {
      this.description = text == null ? "" : text;
      return this;
   }

   public String description() {
      return this.description;
   }

   public boolean hasKey() {
      return this.key != -1 && this.key > 0;
   }

   public static String keyName(int key) {
      if (key != -1 && key > 0) {
         return switch (key) {
            case 32 -> "SPACE";
            case 39 -> "'";
            case 44 -> ",";
            case 45 -> "-";
            case 46 -> ".";
            case 47 -> "/";
            case 59 -> ";";
            case 61 -> "=";
            case 91 -> "[";
            case 92 -> "\\";
            case 93 -> "]";
            case 96 -> "`";
            case 257, 335 -> "ENTER";
            case 258 -> "TAB";
            case 260 -> "INS";
            case 261 -> "DEL";
            case 262 -> "RIGHT";
            case 263 -> "LEFT";
            case 264 -> "DOWN";
            case 265 -> "UP";
            case 266 -> "PGUP";
            case 267 -> "PGDN";
            case 268 -> "HOME";
            case 269 -> "END";
            case 280 -> "CAPS";
            case 340 -> "LSHIFT";
            case 341 -> "LCTRL";
            case 342 -> "LALT";
            case 344 -> "RSHIFT";
            case 345 -> "RCTRL";
            case 346 -> "RALT";
            default -> {
               if (key >= 290 && key <= 314) {
                  yield "F" + (key - 290 + 1);
               } else if (key >= 320 && key <= 329) {
                  yield "NUM" + (key - 320);
               } else {
                  String n = GLFW.glfwGetKeyName(key, 0);
                  yield n != null && !n.isEmpty() ? n.toUpperCase(Locale.ROOT) : "K" + key;
               }
            }
         };
      } else {
         return I18n.t("None");
      }
   }
}
