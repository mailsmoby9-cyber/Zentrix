package dev.zentrix.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class Notifications {
   private static final int MAX_ITEMS = 5;
   private static final List<Notifications.Item> ITEMS = new ArrayList<>(6);

   private Notifications() {
   }

   public static void moduleToggled(Module m) {
      if (m != null) {
         UiSounds.toggle(m.enabled);
         String sub = m.enabled ? I18n.t("Enabled") : I18n.t("Disabled");
         push(m.name, sub, m.enabled ? Notifications.Kind.ENABLED : Notifications.Kind.DISABLED, 2400L);
      }
   }

   public static void info(String title, String subtitle) {
      UiSounds.notifyPing();
      push(title, subtitle, Notifications.Kind.INFO, 2800L);
   }

   public static synchronized void clear() {
      ITEMS.clear();
   }

   public static synchronized void push(String title, String subtitle, Notifications.Kind kind, long durationMs) {
      for (int i = ITEMS.size() - 1; i >= 0; i--) {
         if (ITEMS.get(i).title.equals(title)) {
            ITEMS.remove(i);
         }
      }

      ITEMS.add(new Notifications.Item(title, subtitle, kind, durationMs));

      while (ITEMS.size() > 5) {
         ITEMS.remove(0);
      }
   }

   public static synchronized void snapshotInto(List<Notifications.Item> out, float dt) {
      out.clear();
      long now = System.currentTimeMillis();
      float speed = 1.0F - (float)Math.exp(-13.0F * dt);
      Iterator<Notifications.Item> it = ITEMS.iterator();

      while (it.hasNext()) {
         Notifications.Item item = it.next();
         boolean exp = item.expired(now);
         float target = exp ? 0.0F : 1.0F;
         item.slide = item.slide + (target - item.slide) * speed;
         if (exp && item.slide < 0.015F) {
            it.remove();
         } else {
            out.add(item);
         }
      }
   }

   public static final class Item {
      public final String title;
      public final String subtitle;
      public final Notifications.Kind kind;
      public final long createdMs;
      public final long durationMs;
      public float slide;
      public float animY = Float.NaN;

      Item(String title, String subtitle, Notifications.Kind kind, long durationMs) {
         this.title = title;
         this.subtitle = subtitle;
         this.kind = kind;
         this.createdMs = System.currentTimeMillis();
         this.durationMs = durationMs;
         this.slide = 0.0F;
      }

      public float progress(long now) {
         return Math.max(0.0F, Math.min(1.0F, (float)(now - this.createdMs) / (float)this.durationMs));
      }

      public boolean expired(long now) {
         return now - this.createdMs >= this.durationMs;
      }
   }

   public enum Kind {
      ENABLED,
      DISABLED,
      INFO;
   }
}
