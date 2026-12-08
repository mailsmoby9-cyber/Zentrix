package dev.zentrix.core;

import org.lwjgl.glfw.GLFW;

public final class Keys {
   private Keys() {
   }

   public static String label(int key) {
      if (key <= 0) {
         return I18n.t("None");
      }

      if (key >= 65 && key <= 90) {
         return String.valueOf((char)(65 + (key - 65)));
      }

      if (key >= 48 && key <= 57) {
         return String.valueOf((char)(48 + (key - 48)));
      }

      if (key >= 290 && key <= 301) {
         return "F" + (1 + (key - 290));
      }

      if (key >= 320 && key <= 329) {
         return "NP" + (key - 320);
      }

      return switch (key) {
         case 32 -> "SPC";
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
         case 257, 335 -> "ENT";
         case 258 -> "TAB";
         case 260 -> "INS";
         case 262 -> "→";
         case 263 -> "←";
         case 264 -> "↓";
         case 265 -> "↑";
         case 266 -> "PGUP";
         case 267 -> "PGDN";
         case 268 -> "HOME";
         case 269 -> "END";
         case 280 -> "CAPS";
         case 340 -> "LSHF";
         case 341 -> "LCTL";
         case 342 -> "LALT";
         case 344 -> "RSHF";
         case 345 -> "RCTL";
         case 346 -> "RALT";
         default -> {
            String n = GLFW.glfwGetKeyName(key, 0);
            yield n != null && !n.isEmpty() ? n.toUpperCase() : "K" + key;
         }
      };
   }
}
