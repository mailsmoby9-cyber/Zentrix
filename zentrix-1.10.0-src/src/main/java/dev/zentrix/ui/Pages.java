package dev.zentrix.ui;

import dev.zentrix.core.Auth;
import dev.zentrix.core.Category;
import dev.zentrix.core.Geo;
import dev.zentrix.core.I18n;
import dev.zentrix.core.Keys;
import dev.zentrix.core.Module;
import dev.zentrix.core.Modules;
import dev.zentrix.core.Notifications;
import dev.zentrix.core.Profiles;
import dev.zentrix.core.UiState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class Pages {
   private static final float PAD = 12.0F;
   private static final float GAP = 6.0F;
   private final ClickGuiScreen host;
   private final TextField cfgName = new TextField(24, TextField.LABEL, false);
   private final TextField friendName = new TextField(16, TextField.NAME, false);
   private final TextField wpName = new TextField(24, TextField.LABEL, false);
   private final TextField wpX = new TextField(8, TextField.NUMBER, false);
   private final TextField wpY = new TextField(8, TextField.NUMBER, false);
   private final TextField wpZ = new TextField(8, TextField.NUMBER, false);
   private List<String> configs = new ArrayList<>();
   private String status = "";
   private float statusT;
   private final Map<String, Anim> hov = new HashMap<>();

   Pages(ClickGuiScreen host) {
      this.host = host;
      this.cfgName.onEnter = this::saveConfig;
      this.friendName.onEnter = this::addFriend;
      this.wpName.onEnter = this::addWaypoint;
      this.wpX.onEnter = this::addWaypoint;
      this.wpY.onEnter = this::addWaypoint;
      this.wpZ.onEnter = this::addWaypoint;
      this.refreshConfigs();
   }

   void refreshConfigs() {
      this.configs = Profiles.list();
   }

   int count(Category c) {
      return switch (c) {
         case CONFIGS -> this.configs.size();
         case FRIENDS -> UiState.friends().size();
         case WAYPOINTS -> UiState.waypoints().size();
         case BINDS -> boundCount();
         default -> 0;
      };
   }

   private static int boundCount() {
      int n = 0;

      for (Module m : Modules.ALL) {
         if (m.key != -1) {
            n++;
         }
      }

      return n;
   }

   void entered(Category c) {
      this.statusT = 0.0F;
      if (c == Category.CONFIGS) {
         this.refreshConfigs();
      }
   }

   private void say(String key) {
      this.status = key;
      this.statusT = 3.2F;
   }

   float draw(Category c, float x, float y, float w, float dt, float vy, float vh) {
      if (this.statusT > 0.0F) {
         this.statusT -= dt;
      }
      return switch (c) {
         case CONFIGS -> this.drawConfigs(x, y, w, dt, vy, vh);
         case FRIENDS -> this.drawFriends(x, y, w, dt, vy, vh);
         case WAYPOINTS -> this.drawWaypoints(x, y, w, dt, vy, vh);
         case BINDS -> this.drawBinds(x, y, w, dt, vy, vh);
         default -> 0.0F;
      };
   }

   private float drawConfigs(float x, float y, float w, float dt, float vy, float vh) {
      float top = y;
      panel(x, y, w, 90.0F);
      Draw.text(I18n.t("New config"), x + 12.0F, y + 11.0F, Theme.TEXT, true);
      this.field(this.cfgName, "Config name", x + 12.0F, y + 28.0F, w - 24.0F - 92.0F, 30.0F, dt);
      this.button("cfg.save", I18n.t("Save"), x + w - 12.0F - 84.0F, y + 28.0F, 84.0F, 30.0F, true, dt, this::saveConfig);
      this.statusLine(x + 12.0F, y + 68.0F, w - 24.0F);
      y += 102.0F;
      Draw.text(I18n.t("Saved configs"), x + 2.0F, y, Theme.TEXT_FAINT, false);
      y += 16.0F;
      if (this.configs.isEmpty()) {
         this.emptyRow(x, y, w, "No saved configs yet");
         y += 40.0F;
      }

      for (int i = 0; i < this.configs.size(); i++) {
         String name = this.configs.get(i);
         if (y + 36.0F >= vy && y <= vy + vh) {
            panel(x, y, w, 36.0F);
            Draw.text(Draw.fit(name, w - 24.0F - 118.0F, true), x + 12.0F, y + 13.5F, Theme.TEXT, true);
            this.button("cfg.del." + i, "×", x + w - 12.0F - 28.0F, y + 6.0F, 28.0F, 24.0F, false, dt, () -> this.deleteConfig(name));
            this.button("cfg.load." + i, I18n.t("Load"), x + w - 12.0F - 28.0F - 8.0F - 76.0F, y + 6.0F, 76.0F, 24.0F, true, dt, () -> this.loadConfig(name));
         }

         y += 42.0F;
      }

      return y - top;
   }

   private void saveConfig() {
      if (Profiles.clean(this.cfgName.text()).isEmpty()) {
         this.say("Enter a name first");
      } else {
         String saved = Profiles.save(this.cfgName.text());
         if (saved == null) {
            this.say("Could not save the config");
         } else {
            this.cfgName.clear();
            this.refreshConfigs();
            this.say("Config saved");
         }
      }
   }

   private void loadConfig(String name) {
      if (Profiles.load(name)) {
         this.host.onConfigLoaded();
         this.say("Config loaded");
      } else {
         this.say("Could not load the config");
      }
   }

   private void deleteConfig(String name) {
      Profiles.delete(name);
      this.refreshConfigs();
      this.say("Config deleted");
   }

   private float drawFriends(float x, float y, float w, float dt, float vy, float vh) {
      float top = y;
      panel(x, y, w, 90.0F);
      Draw.text(I18n.t("Add friend"), x + 12.0F, y + 11.0F, Theme.TEXT, true);
      this.field(this.friendName, "Nickname", x + 12.0F, y + 28.0F, w - 24.0F - 92.0F, 30.0F, dt);
      this.button("fr.add", I18n.t("Add"), x + w - 12.0F - 84.0F, y + 28.0F, 84.0F, 30.0F, true, dt, this::addFriend);
      this.statusLine(x + 12.0F, y + 68.0F, w - 24.0F);
      y += 102.0F;
      Draw.text(I18n.t("Your friends"), x + 2.0F, y, Theme.TEXT_FAINT, false);
      y += 16.0F;
      List<String> friends = UiState.friends();
      if (friends.isEmpty()) {
         this.emptyRow(x, y, w, "No friends yet");
         y += 40.0F;
      }

      for (int i = 0; i < friends.size(); i++) {
         String name = friends.get(i);
         int idx = i;
         if (y + 36.0F >= vy && y <= vy + vh) {
            panel(x, y, w, 36.0F);
            Draw.circle(x + 12.0F + 11.0F, y + 18.0F, 11.0F, Theme.TRACK_OFF);
            Draw.textCentered(name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT), x + 12.0F + 11.0F, y + 13.5F, Theme.TEXT, true);
            Draw.text(Draw.fit(name, w - 24.0F - 70.0F, true), x + 12.0F + 30.0F, y + 13.5F, Theme.TEXT, true);
            this.button("fr.del." + i, "×", x + w - 12.0F - 28.0F, y + 6.0F, 28.0F, 24.0F, false, dt, () -> this.removeFriend(idx));
         }

         y += 42.0F;
      }

      return y - top;
   }

   private void addFriend() {
      String n = this.friendName.text().trim();
      if (n.isEmpty()) {
         this.say("Enter a name first");
      } else if (!Auth.validName(n)) {
         this.say("Name: 3 to 16 letters, digits or _");
      } else if (UiState.hasFriend(n)) {
         this.say("Already in the list");
      } else if (UiState.addFriend(n)) {
         this.friendName.clear();
         this.say("Friend added");
         this.host.touch();
      } else {
         this.say("List is full");
      }
   }

   private void removeFriend(int i) {
      UiState.removeFriend(i);
      this.host.touch();
   }

   private float drawWaypoints(float x, float y, float w, float dt, float vy, float vh) {
      float top = y;
      Geo.Pos pos = this.host.playerPos();
      panel(x, y, w, 146.0F);
      Draw.text(I18n.t("New waypoint"), x + 12.0F, y + 11.0F, Theme.TEXT, true);
      this.field(this.wpName, "Waypoint name", x + 12.0F, y + 28.0F, w - 24.0F, 28.0F, dt);
      float fw = (w - 24.0F - 16.0F) / 3.0F;
      this.field(this.wpX, "X", x + 12.0F, y + 62.0F, fw, 28.0F, dt);
      this.field(this.wpY, "Y", x + 12.0F + fw + 8.0F, y + 62.0F, fw, 28.0F, dt);
      this.field(this.wpZ, "Z", x + 12.0F + (fw + 8.0F) * 2.0F, y + 62.0F, fw, 28.0F, dt);
      float bw = (w - 24.0F - 8.0F) / 2.0F;
      this.button("wp.here", I18n.t("My position"), x + 12.0F, y + 96.0F, bw, 28.0F, false, dt, this::fillPosition);
      this.button("wp.add", I18n.t("Add"), x + 12.0F + bw + 8.0F, y + 96.0F, bw, 28.0F, true, dt, this::addWaypoint);
      this.statusLine(x + 12.0F, y + 130.0F, w - 24.0F);
      y += 158.0F;
      Draw.text(I18n.t("Event waypoints"), x + 2.0F, y, Theme.TEXT_FAINT, false);
      y += 16.0F;
      List<UiState.Waypoint> list = UiState.waypoints();
      if (list.isEmpty()) {
         this.emptyRow(x, y, w, "No waypoints yet");
         y += 40.0F;
      }

      for (int i = 0; i < list.size(); i++) {
         UiState.Waypoint wp = list.get(i);
         int idx = i;
         if (y + 42.0F >= vy && y <= vy + vh) {
            panel(x, y, w, 42.0F);
            boolean hudSelected = UiState.isWaypointSelectedForHud(wp);
            float hudBtnW = 42.0F;
            float delX = x + w - 12.0F - 28.0F;
            float hudX = delX - 6.0F - hudBtnW;
            float rightEdge = hudX - 10.0F;
            String arrow = "";
            String info;
            if (pos == null) {
               info = "";
            } else if (!Geo.sameDim(pos, wp)) {
               info = I18n.t("Other dimension");
            } else {
               info = I18n.ru() ? Geo.distanceText(Geo.distance(pos, wp)).replace(" km", " км").replace(" m", " м") : Geo.distanceText(Geo.distance(pos, wp));
               arrow = Geo.arrow(Geo.relativeYaw(pos, wp));
            }

            float aw = arrow.isEmpty() ? 0.0F : Draw.width(arrow, true) + 6.0F;
            float iw = Draw.width(info, false);
            if (!arrow.isEmpty()) {
               Draw.text(arrow, rightEdge - aw + 6.0F, y + 16.5F, Theme.TEXT, true);
            }

            if (!info.isEmpty()) {
               Draw.text(info, rightEdge - aw - iw, y + 16.5F, Theme.TEXT_DIM, false);
            }

            float room = rightEdge - aw - iw - (x + 12.0F) - 10.0F;
            Draw.text(Draw.fit(wp.name(), room, true), x + 12.0F, y + 8.0F, Theme.TEXT, true);
            Draw.text(Draw.fit(wp.x() + "  " + wp.y() + "  " + wp.z(), room, false), x + 12.0F, y + 22.0F, Theme.TEXT_FAINT, false);
            this.button("wp.hud." + i, "HUD", hudX, y + 9.0F, hudBtnW, 24.0F, hudSelected, dt, () -> {
               UiState.toggleWaypointHud(wp);
               this.host.touch();
            });
            this.button("wp.del." + i, "×", delX, y + 9.0F, 28.0F, 24.0F, false, dt, () -> this.removeWaypoint(idx));
         }

         y += 48.0F;
      }

      return y - top;
   }

   private void fillPosition() {
      Geo.Pos p = this.host.playerPos();
      if (p == null) {
         this.say("Not in a world");
      } else {
         this.wpX.set(Integer.toString((int)Math.floor(p.x())));
         this.wpY.set(Integer.toString((int)Math.floor(p.y())));
         this.wpZ.set(Integer.toString((int)Math.floor(p.z())));
      }
   }

   private void addWaypoint() {
      int x;
      int y;
      int z;
      try {
         x = Integer.parseInt(this.wpX.text());
         y = Integer.parseInt(this.wpY.text());
         z = Integer.parseInt(this.wpZ.text());
      } catch (NumberFormatException e) {
         this.say("Bad coordinates");
         return;
      }

      int lim = 30000000;
      if (Math.abs(x) <= lim && Math.abs(y) <= lim && Math.abs(z) <= lim) {
         String name = Profiles.clean(this.wpName.text());
         if (name.isEmpty()) {
            name = "Point " + (UiState.waypoints().size() + 1);
         }

         Geo.Pos p = this.host.playerPos();
         if (!UiState.addWaypoint(new UiState.Waypoint(name, x, y, z, p == null ? "" : p.dim()))) {
            this.say("List is full");
         } else {
            this.wpName.clear();
            this.wpX.clear();
            this.wpY.clear();
            this.wpZ.clear();
            this.say("Waypoint added");
            this.host.touch();
         }
      } else {
         this.say("Bad coordinates");
      }
   }

   private void removeWaypoint(int i) {
      UiState.removeWaypoint(i);
      this.host.touch();
   }

   private float drawBinds(float x, float y, float w, float dt, float vy, float vh) {
      float top = y;
      Map<Integer, Integer> keyUse = new HashMap<>();
      List<Module> bound = new ArrayList<>();
      List<Module> unbound = new ArrayList<>();

      for (Module m : Modules.ALL) {
         if (m.key != -1) {
            bound.add(m);
            keyUse.merge(m.key, 1, Integer::sum);
         } else {
            unbound.add(m);
         }
      }

      panel(x, y, w, 46.0F);
      Draw.text(I18n.t("Active binds") + "  " + bound.size(), x + 12.0F, y + 10.0F, Theme.TEXT, true);
      if (this.statusT > 0.0F && !this.status.isEmpty()) {
         this.statusLine(x + 12.0F, y + 26.0F, w - 24.0F - 110.0F);
      } else {
         Draw.text(Draw.fit(I18n.t("Click a module below or its key chip to bind"), w - 24.0F - 110.0F, false), x + 12.0F, y + 26.0F, Theme.TEXT_FAINT, false);
      }

      if (!bound.isEmpty()) {
         this.button("binds.clear", I18n.t("Clear all"), x + w - 12.0F - 96.0F, y + 10.0F, 96.0F, 26.0F, false, dt, () -> {
            for (Module mx : Modules.ALL) {
               mx.key = -1;
            }

            this.host.stopBinding();
            this.host.touch();
            this.say("All binds cleared");
            Notifications.info("Binds", I18n.t("All binds cleared"));
         });
      }

      y += 58.0F;
      if (bound.isEmpty()) {
         this.emptyRow(x, y, w, "No active binds yet");
         y += 42.0F;
      } else {
         for (int i = 0; i < bound.size(); i++) {
            Module m = bound.get(i);
            if (y + 38.0F >= vy && y <= vy + vh) {
               boolean listening = this.host.isBinding(m);
               int sharedCount = keyUse.getOrDefault(m.key, 1);
               panel(x, y, w, 38.0F);
               int dotCol = m.on() ? Theme.ACCENT : Theme.TEXT_FAINT;
               Draw.circle(x + 12.0F + 4.0F, y + 19.0F, 3.0F, dotCol);
               float nameX = x + 12.0F + 14.0F;
               Draw.text(m.name, nameX, y + 8.5F, Theme.TEXT, true);
               Draw.text(I18n.t(m.category.label), nameX, y + 21.5F, Theme.TEXT_FAINT, false);
               float delX = x + w - 12.0F - 28.0F;
               this.button("bnd.del." + m.name, "×", delX, y + 7.0F, 28.0F, 24.0F, false, dt, () -> {
                  m.key = -1;
                  if (this.host.isBinding(m)) {
                     this.host.stopBinding();
                  }

                  this.host.touch();
                  this.say("Bind removed");
               });
               String keyLbl = listening ? I18n.t("Press key...") : Keys.label(m.key);
               float kw = Math.max(46.0F, Draw.width(keyLbl, true) + 18.0F);
               float kx = delX - 8.0F - kw;
               this.button("bnd.key." + m.name, keyLbl, kx, y + 7.0F, kw, 24.0F, listening, dt, () -> this.host.startBinding(m));
               if (sharedCount > 1 && !listening) {
                  String sh = I18n.t("Shared") + " ×" + sharedCount;
                  float sw = Draw.width(sh, false) + 12.0F;
                  float sx = kx - 8.0F - sw;
                  Draw.rrect(sx, y + 10.0F, sw, 18.0F, 5.0F, Theme.CHIP);
                  Draw.textCentered(sh, sx + sw * 0.5F, y + 14.5F, Theme.TEXT_DIM, false);
               }
            }

            y += 44.0F;
         }

         y += 6.0F;
      }

      if (!unbound.isEmpty()) {
         Draw.text(I18n.t("All modules list"), x + 2.0F, y, Theme.TEXT_FAINT, false);
         y += 16.0F;
         float colW = (w - 8.0F) / 2.0F;

         for (int i = 0; i < unbound.size(); i += 2) {
            float rowY = y;

            for (int col = 0; col < 2 && i + col < unbound.size(); col++) {
               Module m = unbound.get(i + col);
               float cx = x + col * (colW + 8.0F);
               if (rowY + 34.0F >= vy && rowY <= vy + vh) {
                  boolean listening = this.host.isBinding(m);
                  panel(cx, rowY, colW, 34.0F);
                  Draw.text(m.name, cx + 12.0F, rowY + 12.5F, Theme.TEXT_DIM, true);
                  String lbl = listening ? "..." : "···";
                  float bw = 34.0F;
                  this.button("bnd.add." + m.name, lbl, cx + colW - 12.0F - bw, rowY + 6.0F, bw, 22.0F, listening, dt, () -> this.host.startBinding(m));
               }
            }

            y += 40.0F;
         }
      }

      return y - top;
   }

   private static void panel(float x, float y, float w, float h) {
      Theme.box(x, y, w, h, 5.0F, 1.5F, Theme.CARD_BORDER, Theme.CARD);
   }

   private void emptyRow(float x, float y, float w, String key) {
      Theme.box(x, y, w, 34.0F, 5.0F, 1.5F, Theme.CARD_BORDER, Theme.TRACK);
      Draw.textCentered(I18n.t(key), x + w / 2.0F, y + 12.5F, Theme.TEXT_FAINT, false);
   }

   private void statusLine(float x, float y, float w) {
      if (!(this.statusT <= 0.0F) && !this.status.isEmpty()) {
         float a = Ease.clamp(this.statusT / 0.6F, 0.0F, 1.0F);
         Draw.text(Draw.fit(I18n.t(this.status), w, true), x, y, Colors.scaleAlpha(Theme.TEXT, a), true);
      }
   }

   private void field(TextField f, String placeholderKey, float x, float y, float w, float h, float dt) {
      f.draw(x, y, w, h, I18n.t(placeholderKey), this.host.focused(f), this.host.timeNow(), dt);
      this.host.reg(x, y, w, h, (b, px, py) -> this.host.focus(f), null);
   }

   private void button(String id, String label, float x, float y, float w, float h, boolean primary, float dt, Runnable act) {
      Anim a = this.hov.computeIfAbsent(id, k -> new Anim(0.0F, 16.0F));
      a.set(this.host.hover(x, y, w, h) ? 1.0F : 0.0F);
      a.step(dt);
      float hv = Ease.outExpo(a.get());
      if (primary) {
         Draw.rrect(x, y, w, h, 5.0F, Colors.lerp(Theme.ACCENT_B, Theme.ACCENT_A, 0.35F + 0.65F * hv));
         Draw.textCentered(Draw.fit(label, w - 10.0F, true), x + w / 2.0F, y + (h - 9.0F) / 2.0F, Theme.ON_ACCENT, true);
      } else {
         Theme.box(x, y, w, h, 5.0F, 1.5F, Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, hv * 0.6F), Colors.lerp(Theme.TRACK, Theme.CARD_HOVER, hv));
         Draw.textCentered(Draw.fit(label, w - 10.0F, false), x + w / 2.0F, y + (h - 9.0F) / 2.0F, Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, hv), false);
      }

      this.host.reg(x, y, w, h, (b, px, py) -> act.run(), null);
   }
}
