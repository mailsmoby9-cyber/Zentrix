package dev.zentrix.ui;

import java.util.HashMap;
import java.util.Map;

/** Сгенерировано tools/icongen/gen_sdf.py — руками не править. */
final class IconSdf {
   static final int CELL = 128;
   static final int COLS = 8;
   static final int ROWS = 6;
   static final int ATLAS = 1024;

   private static final Map<String, Integer> INDEX = new HashMap<>();

   static int indexOf(String name) {
      Integer i = INDEX.get(name);
      return i == null ? -1 : i;
   }

   static {
      INDEX.put("all", 0);
      INDEX.put("arrow", 1);
      INDEX.put("binds", 2);
      INDEX.put("check", 3);
      INDEX.put("chevron", 4);
      INDEX.put("client", 5);
      INDEX.put("collapse_all", 6);
      INDEX.put("combat", 7);
      INDEX.put("folder", 8);
      INDEX.put("globe", 9);
      INDEX.put("heart", 10);
      INDEX.put("list", 11);
      INDEX.put("moon", 12);
      INDEX.put("movement", 13);
      INDEX.put("notify", 14);
      INDEX.put("palette", 15);
      INDEX.put("pin", 16);
      INDEX.put("ping", 17);
      INDEX.put("play", 18);
      INDEX.put("potions", 19);
      INDEX.put("power", 20);
      INDEX.put("render", 21);
      INDEX.put("search", 22);
      INDEX.put("set_action", 23);
      INDEX.put("set_mode", 24);
      INDEX.put("set_slider", 25);
      INDEX.put("set_toggle", 26);
      INDEX.put("settings", 27);
      INDEX.put("shield", 28);
      INDEX.put("sidebar", 29);
      INDEX.put("spark", 30);
      INDEX.put("staff", 31);
      INDEX.put("star", 32);
      INDEX.put("star_o", 33);
      INDEX.put("sun", 34);
      INDEX.put("timer", 35);
      INDEX.put("tps", 36);
      INDEX.put("trophy", 37);
      INDEX.put("users", 38);
      INDEX.put("utility", 39);
      INDEX.put("visuals", 40);
      INDEX.put("world", 41);
   }

   private IconSdf() {
   }
}
