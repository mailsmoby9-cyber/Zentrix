package dev.zentrix.ui;

import dev.zentrix.core.Config;
import dev.zentrix.core.Geo;
import dev.zentrix.core.I18n;
import dev.zentrix.core.Keys;
import dev.zentrix.core.License;
import dev.zentrix.core.Module;
import dev.zentrix.core.Modules;
import dev.zentrix.core.Notifications;
import dev.zentrix.core.UiState;
import dev.zentrix.feature.ArrowsFeature;
import dev.zentrix.feature.CombatExtrasFeature;
import dev.zentrix.feature.CombatTracker;
import dev.zentrix.feature.CooldownTracker;
import dev.zentrix.feature.HitMarkerFeature;
import dev.zentrix.feature.NameTagsFeature;
import dev.zentrix.feature.PanicFeature;
import dev.zentrix.feature.TpsTracker;
import dev.zentrix.feature.Waypoints3dFeature;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.GameOptions;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

public final class HudOverlay {
   private static final Identifier LOGO = Identifier.of("zentrix", "textures/gui/logo.png");
   private static final Identifier ICON_BINDS = Identifier.of("zentrix", "textures/gui/icons/binds.png");
   private static final Identifier ICON_POTIONS = Identifier.of("zentrix", "textures/gui/icons/potions.png");
   private static final Identifier ICON_STAFF = Identifier.of("zentrix", "textures/gui/icons/staff.png");
   private static final Identifier ICON_NOTIFY = Identifier.of("zentrix", "textures/gui/icons/notify.png");
   private static final Identifier ICON_CHECK = Identifier.of("zentrix", "textures/gui/icons/check.png");
   private static final Identifier ICON_SHIELD = Identifier.of("zentrix", "textures/gui/icons/shield.png");
   private static final Identifier ICON_SPARK = Identifier.of("zentrix", "textures/gui/icons/spark.png");
   private static final Identifier ICON_TPS = Identifier.of("zentrix", "textures/gui/icons/tps.png");
   private static final Identifier ICON_PING = Identifier.of("zentrix", "textures/gui/icons/ping.png");
   private static final Identifier ICON_HEART = Identifier.of("zentrix", "textures/gui/icons/heart.png");
   private static final Identifier ICON_TIMER = Identifier.of("zentrix", "textures/gui/icons/timer.png");
   private static final Identifier ICON_ARROW = Identifier.of("zentrix", "textures/gui/icons/arrow.png");
   private static final Identifier ICON_WAYPOINTS = Identifier.of("zentrix", "textures/gui/icons/pin.png");
   private static final Map<String, Float> WP_SMOOTH_ANGLES = new HashMap<>();
   private static final Set<RegistryEntry<StatusEffect>> WARNED_POTIONS = new HashSet<>();
   private static final boolean[] WARNED_LOW_ARMOR = new boolean[4];
   private static final Map<String, Float> LAST_COOLDOWNS = new HashMap<>();
   private static final Set<Integer> HIDDEN_HP_ENTITIES = new HashSet<>();
   private static float waypointsAnim;
   private static float cooldownsAnim;
   private static int cachedTpsTenth = -1;
   private static String cachedTpsStr = "20.0";
   private static final String[] STAFF_KEYWORDS = new String[]{
      "admin", "moder", "helper", "staff", "owner", "curator", "support", "админ", "модер", "хелпер", "куратор", "стафф", "мл.модер", "гл.админ", "ст.модер"
   };
   private static final float BASE_HUD_COMPACT = 0.64F;
   private static final float CARD_R = 4.5F;
   private static final float BORDER_W = 1.4F;
   private static final Map<String, HudOverlay.Rect> ALL_RECTS = new LinkedHashMap<>();
   private static final List<HudOverlay.Rect> ACTIVE_RECTS = new ArrayList<>(16);
   private static final float[] POS = new float[2];
   private static final StringBuilder SB = new StringBuilder(32);
   private static final int MAX_MODS = 128;
   private static final float[] BIND_ROW_ANIM = new float[128];
   private static final String[] BIND_LAST_KEY = new String[128];
   private static final float[] ARRAY_ROW_ANIM = new float[128];
   private static final List<Module> ARRAY_SORTED = new ArrayList<>(64);
   private static final int MAX_POTIONS = 16;
   private static final HudOverlay.PotionRow[] LIVE_POTIONS = new HudOverlay.PotionRow[16];
   private static final HudOverlay.PotionRow[] LAST_POTIONS = new HudOverlay.PotionRow[16];
   private static int livePotionCount = 0;
   private static int lastPotionCount = 0;
   private static final List<String> LIVE_STAFF = new ArrayList<>(16);
   private static final List<String> LAST_STAFF = new ArrayList<>(16);
   private static final List<Notifications.Item> LIVE_NOTIFS = new ArrayList<>(8);
   private static final Map<RegistryEntry<StatusEffect>, String> EFFECT_NAME_CACHE = new LinkedHashMap<>(32);
   private static final String[] TIME_SEC_CACHE = new String[3600];
   private static final String[] SMALL_INT = new String[256];
   private static long lastStaffScanMs = 0L;
   private static int lastTabSize = -1;
   private static Object lastNetHandler = null;
   private static final float[] KEY_ANIM;
   private static final EquipmentSlot[] ARMOR_SLOTS;
   private static final String[] ARMOR_TAG;
   private static int cachedFps;
   private static String cachedFpsStr;
   private static int cachedPing;
   private static String cachedPingStr;
   private static int cachedHpTenth;
   private static String cachedHpStr;
   private static int cachedMaxHp;
   private static String cachedMaxHpStr;
   private static int cachedDistTenth;
   private static String cachedDistStr;
   private static long lastNs;
   private static float targetAnim;
   private static float targetHpSmooth;
   private static float targetTrailSmooth;
   private static float targetHurtFlash;
   private static float targetHitPhase;
   private static LivingEntity lastTarget;
   private static int lastTargetHurt;
   private static float bindsAnim;
   private static float bindsSmoothW;
   private static float potionsAnim;
   private static float staffAnim;
   private static String dragId;
   private static float dragOffX;
   private static float dragOffY;

   private HudOverlay() {
   }

   private static String intStr(int n) {
      return n >= 0 && n < SMALL_INT.length ? SMALL_INT[n] : Integer.toString(n);
   }

   /** Маленькая плашка в углу, когда ключ скоро кончается или срок истёк. */
   private static void renderLicenseBadge(DrawContext ctx) {
      if (!dev.zentrix.core.Session.authenticated) {
         return;
      }
      if (License.isActivated() && License.isExpired()) {
         return;
      }
      int left = License.daysLeft();
      boolean expired = License.isExpired();
      if (!expired && left > 3 && !License.clockWentBack()) {
         return;
      }
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc == null || mc.getWindow() == null || mc.textRenderer == null) {
         return;
      }
      Draw.setScale(1.0F);
      Draw.begin(ctx, mc.textRenderer);
      Draw.lowFx(true);
      float dw = mc.getWindow().getScaledWidth();
      String txt = expired ? "КЛЮЧ ИСТЁК" : (License.clockWentBack() ? "ЧАСЫ НАЗАД" : "КЛЮЧ " + left + " ДН");
      String full = "ZX " + txt;
      float w = Draw.width(full, true) + 18.0F;
      float x = dw / 2.0F - w / 2.0F;
      float y = 8.0F;
      int bg = expired ? -14671840 : -12303292;
      Draw.rrect(x, y, w, 16.0F, 8.0F, Colors.withAlpha(bg, expired ? 210 : 170));
      Draw.textCentered(full, x + w / 2.0F, y + 4.0F, -1, true);
   }

   public static void init() {
      HudRenderCallback.EVENT.register((HudRenderCallback)(ctx, counter) -> {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (!(mc.currentScreen instanceof ChatScreen)) {
            renderInternal(ctx, false, -1, -1);
            renderLicenseBadge(ctx);
         }
      });
   }

   public static void renderInChat(DrawContext ctx, int mouseX, int mouseY) {
      renderInternal(ctx, true, mouseX, mouseY);
   }

   public static boolean chatMouseDown(double mouseX, double mouseY, int screenHeight) {
      if (!Modules.HUD.on()) {
         return false;
      }

      if (mouseY >= screenHeight - 20) {
         return false;
      }

      float mx = (float)mouseX;
      float my = (float)mouseY;
      HudOverlay.Rect hit = null;

      for (int i = 0; i < ACTIVE_RECTS.size(); i++) {
         HudOverlay.Rect r = ACTIVE_RECTS.get(i);
         if (r.hit(mx, my)) {
            hit = r;
         }
      }

      if (hit == null) {
         return false;
      }

      dragId = hit.id;
      dragOffX = mx - hit.x;
      dragOffY = my - hit.y;
      return true;
   }

   public static boolean chatMouseDrag(double mouseX, double mouseY) {
      if (dragId == null) {
         return false;
      }

      MinecraftClient mc = MinecraftClient.getInstance();
      int sw = mc.getWindow().getScaledWidth();
      int sh = mc.getWindow().getScaledHeight();
      HudOverlay.Rect r = ALL_RECTS.get(dragId);
      float rw = r != null ? r.w : 90.0F;
      float rh = r != null ? r.h : 24.0F;
      float nx = Math.max(4.0F, Math.min(sw - rw - 4.0F, (float)mouseX - dragOffX));
      float ny = Math.max(4.0F, Math.min(sh - rh - 22.0F, (float)mouseY - dragOffY));
      float cx = sw * 0.5F;
      if (Math.abs(nx + rw * 0.5F - cx) < 6.0F) {
         nx = cx - rw * 0.5F;
      }

      float availW = Math.max(1.0F, sw - rw);
      float availH = Math.max(1.0F, sh - rh);
      UiState.setHudPos(dragId, nx / availW, ny / availH);
      return true;
   }

   public static boolean chatMouseUp() {
      if (dragId == null) {
         return false;
      }

      dragId = null;
      Config.save();
      return true;
   }

   public static void tickPotionAlerts(MinecraftClient mc) {
      if (PanicFeature.isActive() || !Modules.HUD.on() || !Modules.HUD_NOTIFICATIONS.value || !Modules.HUD_POTION_ALERT.value) {
         WARNED_POTIONS.clear();
         return;
      }

      if (mc == null || mc.player == null || mc.world == null) {
         WARNED_POTIONS.clear();
         return;
      }

      Collection<StatusEffectInstance> effects = mc.player.getStatusEffects();
      Set<RegistryEntry<StatusEffect>> present = new HashSet<>();

      for (StatusEffectInstance inst : effects) {
         RegistryEntry<StatusEffect> eff = inst.getEffectType();
         present.add(eff);
         if (inst.isInfinite()) {
            WARNED_POTIONS.remove(eff);
            continue;
         }

         int dur = inst.getDuration();
         if (dur > 120) {
            // Re-applied or long duration -> allow warning again when it reaches 5 seconds
            WARNED_POTIONS.remove(eff);
         } else if (dur <= 100 && dur > 2 && WARNED_POTIONS.add(eff)) {
            String name = Draw.sanitize(((StatusEffect)eff.value()).getName().getString());
            if (name.isEmpty()) {
               name = fallbackEffectName(eff);
            }

            if (name.isEmpty()) {
               name = I18n.t("Potion");
            }

            Notifications.info(name, I18n.t("5 seconds left"));
         }
      }

      WARNED_POTIONS.retainAll(present);

      // Low armor durability alert (< 15%)
      if (Modules.HUD.on() && Modules.HUD_LOW_ARMOR_ALERT.value) {
         for (int i = 0; i < 4; i++) {
            ItemStack st = mc.player.getEquippedStack(ARMOR_SLOTS[i]);
            if (st != null && !st.isEmpty() && st.isDamageable()) {
               int maxD = Math.max(1, st.getMaxDamage());
               int rem = Math.max(0, maxD - st.getDamage());
               float pct = (float)rem / maxD;
               if (pct < 0.15F) {
                  if (!WARNED_LOW_ARMOR[i]) {
                     WARNED_LOW_ARMOR[i] = true;
                     String part = Draw.sanitize(st.getName().getString());
                     if (part.isEmpty()) {
                        part = ARMOR_TAG[i];
                     }
                     Notifications.info(I18n.t("Armor low"), part + " (" + Math.max(1, Math.round(pct * 100.0F)) + "%)");
                  }
               } else if (pct > 0.22F) {
                  WARNED_LOW_ARMOR[i] = false;
               }
            } else {
               WARNED_LOW_ARMOR[i] = false;
            }
         }
      }

      // Cooldown ready alert
      if (Modules.HUD.on() && Modules.HUD_CD_READY_ALERT.value) {
         List<CooldownTracker.ActiveCooldown> activeCds = CooldownTracker.active();
         Set<String> curNames = new HashSet<>();
         for (CooldownTracker.ActiveCooldown ac : activeCds) {
            curNames.add(ac.label());
            LAST_COOLDOWNS.put(ac.label(), ac.remainingSec());
         }

         List<String> finished = new ArrayList<>();
         for (Map.Entry<String, Float> e : LAST_COOLDOWNS.entrySet()) {
            if (!curNames.contains(e.getKey())) {
               finished.add(e.getKey());
            }
         }

         for (String name : finished) {
            LAST_COOLDOWNS.remove(name);
            Notifications.info(name, I18n.t("Ready"));
         }
      } else if (!LAST_COOLDOWNS.isEmpty()) {
         LAST_COOLDOWNS.clear();
      }
   }

   private static void renderInternal(DrawContext ctx, boolean chatEdit, int mouseX, int mouseY) {
      // Паника и истёкшая лицензия гасят HUD целиком: раньше здесь проверялся только
      // флаг HUD, и после активации паники часть виджетов продолжала рисоваться.
      if (PanicFeature.isActive() || !License.isActivated() || License.isExpired()) {
         return;
      }

      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player != null && mc.world != null) {
         if (chatEdit || !mc.options.hudHidden && !mc.getDebugHud().shouldShowDebugHud()) {
            int sw = mc.getWindow().getScaledWidth();
            int sh = mc.getWindow().getScaledHeight();
            if (!chatEdit && mc.currentScreen == null && (Modules.NAME_TAGS.on() || Modules.WAYPOINTS_3D.on() || Modules.ARROWS.on() || Modules.HIT_MARKER.on())) {
               Theme.sync();
               float prevS = Draw.S;
               Draw.begin(ctx, mc.textRenderer);
               Draw.lowFx(!Modules.animsOn());
               if (Modules.NAME_TAGS.on()) {
                  NameTagsFeature.renderHud(ctx, mc, sw, sh);
               }

               if (Modules.WAYPOINTS_3D.on()) {
                  Waypoints3dFeature.renderHud(mc, sw, sh);
               }

               if (Modules.ARROWS.on()) {
                  ArrowsFeature.render(ctx, mc.getRenderTickCounter().getTickProgress(false));
               }

               if (Modules.HIT_MARKER.on()) {
                  HitMarkerFeature.render(ctx, sw, sh);
               }

               Draw.setScale(prevS);
            }

            if (Modules.HUD.on()) {
               if (chatEdit || mc.currentScreen == null) {
                  if (chatEdit && dragId != null) {
                     long win = mc.getWindow().getHandle();
                     if (GLFW.glfwGetMouseButton(win, 0) == 0) {
                        chatMouseUp();
                     } else {
                        chatMouseDrag(mouseX, mouseY);
                     }
                  }

                  long now = System.nanoTime();
                  float dt = lastNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - lastNs) / 1.0E9F));
                  lastNs = now;
                  Theme.sync();
                  boolean anim = Modules.animsOn();
                  float prevScale = Draw.S;
                  float hudScale = Modules.HUD_WIDGET_SCALE.value * 0.64F;
                  Draw.setScale(hudScale);
                  Draw.begin(ctx, mc.textRenderer);
                  Draw.origin(0.0F, 0.0F);
                  Draw.lowFx(!anim);
                  ACTIVE_RECTS.clear();
                  if (chatEdit) {
                     String hint = I18n.t("Drag HUD widgets freely while chat is open");
                     float hw = Draw.width(hint, false) + 22.0F;
                     float hx = (sw / Draw.S - hw) * 0.5F;
                     float hy = 6.0F;
                     Theme.box(hx, hy, hw, 20.0F, 4.5F, 1.4F, Theme.CARD_BORDER, Theme.PANEL);
                     Draw.text(hint, hx + 11.0F, hy + 5.5F, Theme.TEXT_DIM, false);
                  }

                  if (Modules.HUD_WATERMARK.value) {
                     renderWatermark(mc, sw, sh, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_ARRAYLIST.value) {
                     renderArrayList(sw, sh, dt, anim, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_BINDS.value) {
                     renderBinds(mc, sw, sh, dt, anim, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_COOLDOWNS.value) {
                     renderCooldowns(ctx, mc, sw, sh, dt, anim, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_WAYPOINTS.value) {
                     renderWaypointsHud(mc, sw, sh, dt, anim, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_POTIONS.value) {
                     renderPotions(mc, sw, sh, dt, anim, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_STAFF.value) {
                     renderStaff(mc, sw, sh, dt, anim, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_TARGET.value) {
                     renderTargetHud(ctx, mc, sw, sh, dt, anim, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_NOTIFICATIONS.value) {
                     renderNotifications(mc, sw, sh, dt, anim, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_ARMOR.value) {
                     renderArmor(ctx, mc, sw, sh, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_KEYSTROKES.value) {
                     renderKeystrokes(mc, sw, sh, dt, anim, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_COORDS.value) {
                     renderCoordinates(mc, sw, sh, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_CPS.value) {
                     renderCpsCombo(sw, sh, chatEdit, mouseX, mouseY);
                  }

                  if (Modules.HUD_SESSION.value) {
                     renderSessionInfo(sw, sh, chatEdit, mouseX, mouseY);
                  }

                  Draw.setScale(prevScale);
               }
            }
         }
      }
   }

   private static void place(String id, float wDes, float hDes, int sw, int sh) {
      UiState.HudPos p = UiState.hudPos(id);
      float wPx = wDes * Draw.S;
      float hPx = hDes * Draw.S;
      float xPx = p.x * Math.max(0.0F, sw - wPx);
      float yPx = p.y * Math.max(0.0F, sh - hPx);
      xPx = Math.max(4.0F, Math.min(sw - wPx - 4.0F, xPx));
      yPx = Math.max(4.0F, Math.min(sh - hPx - 4.0F, yPx));
      HudOverlay.Rect r = ALL_RECTS.computeIfAbsent(id, HudOverlay.Rect::new);
      r.set(xPx, yPx, wPx, hPx);
      ACTIVE_RECTS.add(r);

      POS[0] = xPx / Draw.S;
      POS[1] = yPx / Draw.S;
   }

   private static void drawCard(float x, float y, float w, float h, boolean chatEdit, String id, int mouseX, int mouseY) {
      HudOverlay.Rect box = ALL_RECTS.get(id);
      boolean active = chatEdit && (id.equals(dragId) || box != null && box.hit(mouseX, mouseY));
      int style = Modules.HUD_STYLE.index; // 0=Glass, 1=Minimal, 2=Neon, 3=Solid

      if (style == 1) {
         // Minimal: ultra-clean translucent backdrop with crisp hairline border
         int bg = Colors.withAlpha(Theme.PANEL, UiState.light ? 170 : 148);
         int border = active ? Theme.ACCENT_A : Colors.withAlpha(Theme.CARD_BORDER, 150);
         Theme.box(x, y, w, h, 3.8F, 0.9F, border, bg);
      } else if (style == 2) {
         // Neon: deep dark card with glowing themed border + top & bottom accent sheen
         int bg = Colors.withAlpha(Theme.PANEL, UiState.light ? 225 : 228);
         int border = active ? Theme.ACCENT_B : Colors.withAlpha(Theme.ACCENT_A, 215);
         Theme.box(x, y, w, h, 5.0F, 1.6F, border, bg);
         Draw.hGrad(x + 5.0F, y + 1.5F, Math.max(0.0F, w - 10.0F), 1.4F, Theme.ACCENT_A, Theme.ACCENT_B);
         Draw.hGrad(x + 8.0F, y + h - 2.6F, Math.max(0.0F, w - 16.0F), 1.0F, Colors.withAlpha(Theme.ACCENT_B, 110), Colors.withAlpha(Theme.ACCENT_A, 110));
      } else if (style == 3) {
         // Solid: opaque crisp high-contrast panel with left accent bar
         int bg = Colors.withAlpha(Theme.PANEL, 246);
         int border = active ? Theme.ACCENT_A : Theme.CARD_BORDER;
         Theme.box(x, y, w, h, 4.0F, 1.2F, border, bg);
         Draw.rrect(x + 1.4F, y + 4.5F, 2.0F, Math.max(2.0F, h - 9.0F), 1.0F, Theme.ACCENT_A);
      } else {
         // Glass (default): signature frosted card with top gradient specular highlight
         int border = active ? Theme.ACCENT_A : Theme.CARD_BORDER;
         Theme.box(x, y, w, h, 4.5F, 1.4F, border, Theme.PANEL);
         Draw.hGrad(
            x + 4.5F,
            y + 1.4F,
            Math.max(0.0F, w - 9.0F),
            1.1F,
            Colors.withAlpha(Theme.ACCENT_B, UiState.light ? 22 : 24),
            Colors.withAlpha(Theme.ACCENT_A, UiState.light ? 54 : 66)
         );
      }
   }

   private static int getPing(MinecraftClient mc) {
      if (mc.getNetworkHandler() != null && mc.player != null) {
         PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
         return entry != null ? Math.max(0, entry.getLatency()) : 0;
      } else {
         return 0;
      }
   }

   private static void renderWatermark(MinecraftClient mc, int sw, int sh, boolean chatEdit, int mx, int my) {
      int fps = mc.getCurrentFps();
      if (fps != cachedFps) {
         cachedFps = fps;
         cachedFpsStr = Integer.toString(fps);
      }

      int ping = getPing(mc);
      if (ping != cachedPing) {
         cachedPing = ping;
         cachedPingStr = Integer.toString(ping);
      }

      float tps = TpsTracker.getTps();
      int tpsTenth = Math.max(0, Math.min(200, Math.round(tps * 10.0F)));
      if (tpsTenth != cachedTpsTenth) {
         cachedTpsTenth = tpsTenth;
         cachedTpsStr = (tpsTenth / 10) + "." + (tpsTenth % 10);
      }

      float h = 23.0F;
      float pad = 9.0F;
      float logoSz = 12.0F;
      float icoSz = 9.5F;
      float icoGap = 4.0F;
      float sepGap = 11.0F;
      float brandW = Draw.width("zentrix", true);
      float tpsNumW = Draw.widthTabular(cachedTpsStr, false);
      float tpsLblW = Draw.width(" tps", false);
      float pingNumW = Draw.widthTabular(cachedPingStr, false);
      float msW = Draw.width(" ms", false);
      float fpsNumW = Draw.widthTabular(cachedFpsStr, false);
      float fpsLblW = Draw.width(" fps", false);
      float w = pad
         + logoSz
         + 6.0F
         + brandW
         + sepGap
         + icoSz
         + icoGap
         + tpsNumW
         + tpsLblW
         + sepGap
         + icoSz
         + icoGap
         + pingNumW
         + msW
         + sepGap
         + fpsNumW
         + fpsLblW
         + pad;
      place("watermark", w, h, sw, sh);
      float x = POS[0];
      float y = POS[1];
      drawCard(x, y, w, h, chatEdit, "watermark", mx, my);
      float cx = x + pad;
      float ty = y + (h - 9.0F) * 0.5F;
      float iy = y + (h - icoSz) * 0.5F;

      // Brand logo + zentrix
      Draw.icon(LOGO, cx, y + (h - logoSz) * 0.5F, logoSz, 256, Theme.ACCENT_A);
      cx += logoSz + 6.0F;
      Draw.text("zentrix", cx, ty, Theme.TEXT, true);
      cx += brandW + 5.0F;

      // Separator + TPS icon + live TPS
      Draw.fill(cx, y + 6.0F, 1.2F, h - 12.0F, Theme.CARD_BORDER);
      cx += 6.0F;
      int tpsCol = tps >= 18.5F ? -11870592 : (tps >= 15.0F ? -278748 : -495247);
      Draw.icon(ICON_TPS, cx, iy, icoSz, 64, tpsCol);
      cx += icoSz + icoGap;
      Draw.textTabular(cachedTpsStr, cx, ty, Theme.TEXT_DIM, false);
      cx += tpsNumW;
      Draw.text(" tps", cx, ty, Theme.TEXT_MUTED, false);
      cx += tpsLblW + 5.0F;

      // Separator + Ping/ms icon + live ms
      Draw.fill(cx, y + 6.0F, 1.2F, h - 12.0F, Theme.CARD_BORDER);
      cx += 6.0F;
      int pingCol = ping < 75 ? -11870592 : (ping < 150 ? -278748 : -495247);
      Draw.icon(ICON_PING, cx, iy, icoSz, 64, pingCol);
      cx += icoSz + icoGap;
      Draw.rollingText("wm_ping", cachedPingStr, ping, cx, ty, Theme.TEXT_DIM, false, false);
      cx += pingNumW;
      Draw.text(" ms", cx, ty, Theme.TEXT_MUTED, false);
      cx += msW + 5.0F;

      // Separator + FPS
      Draw.fill(cx, y + 6.0F, 1.2F, h - 12.0F, Theme.CARD_BORDER);
      cx += 6.0F;
      Draw.rollingText("wm_fps", cachedFpsStr, fps, cx, ty, Theme.TEXT_DIM, false, false);
      Draw.text(" fps", cx + fpsNumW, ty, Theme.TEXT_MUTED, false);
   }

   private static void renderBinds(MinecraftClient mc, int sw, int sh, float dt, boolean anim, boolean chatEdit, int mx, int my) {
      int modCount = Math.min(Modules.ALL.size(), 128);
      int activeCount = 0;
      int visibleCount = 0;
      String modeTag = "Toggle";
      float modeTagW = Draw.width("Toggle", false);
      float pad = 8.5F;
      float headerH = 21.0F;
      float rowH = 17.5F;
      float targetW = 148.0F;
      float animRowsH = 0.0F;

      for (int i = 0; i < modCount; i++) {
         Module m = Modules.ALL.get(i);
         if (m == Modules.AUTO_SWAP) {
            BIND_ROW_ANIM[i] = 0.0F;
            continue;
         }

         boolean bound = m.key != -1;
         boolean active = m.on() && bound;
         if (bound) {
            BIND_LAST_KEY[i] = Keys.label(m.key);
         }

         if (active) {
            activeCount++;
         }

         float target = active ? 1.0F : 0.0F;
         float speed = active ? 13.0F : 10.5F;
         float next = anim ? Ease.step(BIND_ROW_ANIM[i], target, dt * speed) : target;
         if (next < 0.004F) {
            next = 0.0F;
         } else if (next > 0.996F) {
            next = 1.0F;
         }

         BIND_ROW_ANIM[i] = next;
         if (next > 0.004F) {
            visibleCount++;
            float eased = Ease.outExpo(next);
            animRowsH += eased * rowH;
            String kLbl = BIND_LAST_KEY[i] != null ? BIND_LAST_KEY[i] : "?";
            float rw = pad * 2.0F + 10.0F + Draw.width(m.name, false) + modeTagW + Draw.width(kLbl, true) + 28.0F;
            if (rw > targetW) {
               targetW = rw;
            }
         }
      }

      boolean wantPanel = chatEdit || activeCount > 0 || visibleCount > 0;
      bindsAnim = anim ? Ease.step(bindsAnim, wantPanel ? 1.0F : 0.0F, dt * 11.5F) : (wantPanel ? 1.0F : 0.0F);
      if (!(bindsAnim <= 0.01F)) {
         boolean preview = chatEdit && visibleCount == 0;
         float listH = preview ? 2.0F * rowH : Math.max(rowH * 0.25F, animRowsH);
         bindsSmoothW = anim ? Ease.lerp(bindsSmoothW, targetW, Math.min(1.0F, dt * 12.0F)) : targetW;
         float w = bindsSmoothW;
         float h = headerH + 4.0F + listH + 5.0F;
         place("binds", w, h, sw, sh);
         float pa = Ease.outExpo(bindsAnim);
         float prevA = Draw.alpha(pa);
         float x = POS[0];
         float y = POS[1] + (1.0F - pa) * 5.0F;
         drawCard(x, y, w, h, chatEdit, "binds", mx, my);
         Draw.icon(ICON_BINDS, x + pad, y + 5.5F, 10.0F, 64, Theme.ACCENT_A);
         Draw.text(I18n.t("Binds"), x + pad + 14.0F, y + 6.0F, Theme.TEXT, true);
         String cnt = intStr(preview ? 2 : activeCount);
         Draw.textTabular(cnt, x + w - pad - Draw.widthTabular(cnt, false), y + 6.0F, Theme.TEXT_MUTED, false);
         Draw.fill(x + pad, y + headerH, w - pad * 2.0F, 1.2F, Theme.CARD_BORDER);
         float listTop = y + headerH + 3.0F;
         Draw.clip(x + 1.0F, listTop, w - 2.0F, Math.max(0.0F, h - (headerH + 5.0F)));
         float ry = y + headerH + 4.0F;
         if (preview) {
            drawAnimatedBindRow(x, ry, w, pad, "TriggerBot", "Toggle", "R", 1.0F);
            drawAnimatedBindRow(x, ry + rowH, w, pad, "AimAssist", "Toggle", "R", 1.0F);
         } else {
            for (int i = 0; i < modCount; i++) {
               float raw = BIND_ROW_ANIM[i];
               if (!(raw <= 0.004F)) {
                  Module m = Modules.ALL.get(i);
                  String kLbl = BIND_LAST_KEY[i] != null ? BIND_LAST_KEY[i] : "?";
                  float eased = Ease.outExpo(raw);
                  drawAnimatedBindRow(x, ry, w, pad, m.name, "Toggle", kLbl, eased);
                  ry += eased * rowH;
               }
            }
         }

         Draw.unclip();
         Draw.restore(prevA);
      }
   }

   private static void drawAnimatedBindRow(float x, float ry, float w, float pad, String modName, String modeTag, String keyLbl, float progress) {
      float rowAlpha = Draw.alpha(Ease.clamp(progress, 0.0F, 1.0F));
      float slideX = (1.0F - progress) * -10.0F;
      float rx = x + slideX;
      float dotR = 1.85F * progress;
      Draw.circle(rx + pad + 2.5F, ry + 8.5F, dotR, Theme.ACCENT_A);
      Draw.text(modName, rx + pad + 9.0F, ry + 3.5F, Theme.TEXT, false);
      float kw = Math.max(16.0F, Draw.width(keyLbl, true) + 8.0F);
      float kx = x + w - pad - kw + (1.0F - progress) * 8.0F;
      Theme.box(kx, ry + 1.5F, kw, 13.5F, 3.5F, 1.0F, Theme.CARD_BORDER, Theme.CHIP);
      Draw.textCentered(keyLbl, kx + kw * 0.5F, ry + 3.5F, Theme.TEXT, true);
      float modeW = Draw.width(modeTag, false);
      Draw.text(modeTag, kx - 6.0F - modeW, ry + 3.5F, Theme.TEXT_FAINT, false);
      Draw.restore(rowAlpha);
   }

   private static void renderPotions(MinecraftClient mc, int sw, int sh, float dt, boolean anim, boolean chatEdit, int mx, int my) {
      Collection<StatusEffectInstance> raw = mc.player.getStatusEffects();
      livePotionCount = 0;

      for (StatusEffectInstance inst : raw) {
         if (livePotionCount >= 16) {
            break;
         }

         if (inst.isInfinite() || inst.getDuration() > 1) {
            RegistryEntry<StatusEffect> eff = inst.getEffectType();
            String name = EFFECT_NAME_CACHE.get(eff);
            if (name == null) {
               name = Draw.sanitize(((StatusEffect)eff.value()).getName().getString());
               if (name.isEmpty()) {
                  name = fallbackEffectName(eff);
               }

               if (EFFECT_NAME_CACHE.size() > 64) {
                  EFFECT_NAME_CACHE.clear();
               }

               EFFECT_NAME_CACHE.put(eff, name);
            }

            if (!name.isEmpty()) {
               int amp = inst.getAmplifier();
               String label = amp > 0 ? name + " " + roman(amp + 1) : name;
               String dur = inst.isInfinite() ? "∞" : formatTicks(inst.getDuration());
               boolean lowTime = !inst.isInfinite() && inst.getDuration() < 200;
               LIVE_POTIONS[livePotionCount++].set(eff, label, dur, lowTime);
            }
         }
      }

      boolean hasLive = livePotionCount > 0;
      if (hasLive) {
         lastPotionCount = livePotionCount;

         for (int i = 0; i < livePotionCount; i++) {
            HudOverlay.PotionRow src = LIVE_POTIONS[i];
            LAST_POTIONS[i].set(src.effect, src.label, src.time, src.lowTime);
         }
      }

      boolean want = chatEdit || hasLive;
      potionsAnim = anim ? Ease.step(potionsAnim, want ? 1.0F : 0.0F, dt * 11.0F) : (want ? 1.0F : 0.0F);
      if (potionsAnim <= 0.01F) {
         lastPotionCount = 0;
      } else {
         HudOverlay.PotionRow[] show = hasLive ? LIVE_POTIONS : LAST_POTIONS;
         int showCount = hasLive ? livePotionCount : lastPotionCount;
         boolean previewRows = chatEdit && showCount == 0;
         int rowCount = previewRows ? 2 : showCount;
         if (rowCount != 0) {
            float headerH = 21.0F;
            float rowH = 18.0F;
            float pad = 8.5F;
            float w = 152.0F;
            if (!previewRows) {
               for (int i = 0; i < showCount; i++) {
                  HudOverlay.PotionRow r = show[i];
                  float rw = pad * 2.0F + 16.0F + Draw.width(r.label, false) + Draw.widthTabular(r.time, true) + 24.0F;
                  if (rw > w) {
                     w = rw;
                  }
               }
            }

            float h = headerH + 4.0F + rowCount * rowH + 5.0F;
            place("potions", w, h, sw, sh);
            float a = Ease.outExpo(potionsAnim);
            float prevA = Draw.alpha(a);
            float x = POS[0];
            float y = POS[1] + (1.0F - a) * 5.0F;
            drawCard(x, y, w, h, chatEdit, "potions", mx, my);
            Draw.icon(ICON_POTIONS, x + pad, y + 5.5F, 10.0F, 64, Theme.ACCENT_A);
            Draw.text(I18n.t("Potions"), x + pad + 14.0F, y + 6.0F, Theme.TEXT, true);
            String cnt = intStr(rowCount);
            Draw.textTabular(cnt, x + w - pad - Draw.widthTabular(cnt, false), y + 6.0F, Theme.TEXT_MUTED, false);
            Draw.fill(x + pad, y + headerH, w - pad * 2.0F, 1.2F, Theme.CARD_BORDER);
            float ry = y + headerH + 4.0F;
            if (previewRows) {
               drawPreviewPotion(x, ry, w, pad, "Speed II", "2:45");
               drawPreviewPotion(x, ry + rowH, w, pad, "Strength II", "1:30");
            } else {
               for (int i = 0; i < showCount; i++) {
                  HudOverlay.PotionRow r = show[i];
                  Identifier sprite = InGameHud.getEffectTexture(r.effect);
                  Draw.guiSprite(sprite, x + pad, ry + 3.0F, 11.5F, -1);
                  int timeCol = r.lowTime ? -495247 : Theme.TEXT_MUTED;
                  float tw = Draw.widthTabular(r.time, true);
                  float maxLabelW = Math.max(32.0F, w - pad * 2.0F - 15.5F - tw - 10.0F);
                  Draw.text(Draw.fit(r.label, maxLabelW, false), x + pad + 15.5F, ry + 4.0F, Theme.TEXT_DIM, false);
                  Draw.textTabular(r.time, x + w - pad - tw, ry + 4.0F, timeCol, true);
                  ry += rowH;
               }
            }

            Draw.restore(prevA);
         }
      }
   }

   private static String fallbackEffectName(RegistryEntry<StatusEffect> eff) {
      return eff.getKey().map(k -> {
         String path = k.getValue().getPath().replace('_', ' ');
         return path.isEmpty() ? "" : Character.toUpperCase(path.charAt(0)) + path.substring(1);
      }).orElse("");
   }

   private static void drawPreviewPotion(float x, float ry, float w, float pad, String name, String time) {
      Draw.rrect(x + pad + 2.0F, ry + 5.0F, 7.0F, 7.0F, 2.0F, Theme.ACCENT_B);
      Draw.text(name, x + pad + 15.5F, ry + 4.0F, Theme.TEXT_DIM, false);
      float tw = Draw.widthTabular(time, true);
      Draw.textTabular(time, x + w - pad - tw, ry + 4.0F, Theme.TEXT_MUTED, true);
   }

   private static void renderStaff(MinecraftClient mc, int sw, int sh, float dt, boolean anim, boolean chatEdit, int mx, int my) {
      ClientPlayNetworkHandler nh = mc.getNetworkHandler();
      if (nh == null) {
         LIVE_STAFF.clear();
         lastNetHandler = null;
         lastTabSize = -1;
      } else {
         Collection<PlayerListEntry> players = nh.getPlayerList();
         long nowMs = System.currentTimeMillis();
         if (nh != lastNetHandler || players.size() != lastTabSize || nowMs - lastStaffScanMs >= 500L) {
            lastNetHandler = nh;
            lastTabSize = players.size();
            lastStaffScanMs = nowMs;
            LIVE_STAFF.clear();

            for (PlayerListEntry e : players) {
               String name = Draw.sanitize(e.getProfile().name());
               if (!name.isEmpty()) {
                  String disp = e.getDisplayName() != null ? Draw.sanitize(e.getDisplayName().getString()) : name;
                  String lower = (disp + " " + name).toLowerCase(Locale.ROOT);

                  for (String kw : STAFF_KEYWORDS) {
                     if (lower.contains(kw)) {
                        LIVE_STAFF.add(name);
                        break;
                     }
                  }
               }
            }
         }
      }

      boolean hasLive = !LIVE_STAFF.isEmpty();
      if (hasLive) {
         LAST_STAFF.clear();
         LAST_STAFF.addAll(LIVE_STAFF);
      }

      boolean want = chatEdit || hasLive;
      staffAnim = anim ? Ease.step(staffAnim, want ? 1.0F : 0.0F, dt * 11.0F) : (want ? 1.0F : 0.0F);
      if (staffAnim <= 0.01F) {
         LAST_STAFF.clear();
      } else {
         List<String> show = hasLive ? LIVE_STAFF : LAST_STAFF;
         boolean preview = chatEdit && show.isEmpty();
         int rowCount = preview ? 1 : show.size();
         if (rowCount != 0) {
            float headerH = 21.0F;
            float rowH = 16.0F;
            float pad = 8.5F;
            float w = 132.0F;
            if (!preview) {
               for (int i = 0; i < rowCount; i++) {
                  float rw = pad * 2.0F + 12.0F + Draw.width(show.get(i), false) + 8.0F;
                  if (rw > w) {
                     w = rw;
                  }
               }
            }

            float h = headerH + 4.0F + rowCount * rowH + 5.0F;
            place("staff", w, h, sw, sh);
            float a = Ease.outExpo(staffAnim);
            float prevA = Draw.alpha(a);
            float x = POS[0];
            float y = POS[1] + (1.0F - a) * 5.0F;
            drawCard(x, y, w, h, chatEdit, "staff", mx, my);
            Draw.icon(ICON_STAFF, x + pad, y + 5.5F, 10.0F, 64, Theme.ACCENT_A);
            Draw.text(I18n.t("Staff"), x + pad + 14.0F, y + 6.0F, Theme.TEXT, true);
            String cnt = intStr(rowCount);
            Draw.textTabular(cnt, x + w - pad - Draw.widthTabular(cnt, false), y + 6.0F, Theme.TEXT_MUTED, false);
            Draw.fill(x + pad, y + headerH, w - pad * 2.0F, 1.2F, Theme.CARD_BORDER);
            float ry = y + headerH + 4.0F;
            if (preview) {
               Draw.circle(x + pad + 3.5F, ry + 7.5F, 2.2F, -495247);
               Draw.text("Moder_Example", x + pad + 11.0F, ry + 3.0F, Theme.TEXT_DIM, false);
            } else {
               for (int i = 0; i < rowCount; i++) {
                  Draw.circle(x + pad + 3.5F, ry + 7.5F, 2.2F, -495247);
                  Draw.text(show.get(i), x + pad + 11.0F, ry + 3.0F, Theme.TEXT_DIM, false);
                  ry += rowH;
               }
            }

            Draw.restore(prevA);
         }
      }
   }

   private static void renderTargetHud(DrawContext ctx, MinecraftClient mc, int sw, int sh, float dt, boolean anim, boolean chatEdit, int mx, int my) {
      LivingEntity live = CombatTracker.active(mc, 5000000000L);
      if (live != null) {
         if (live != lastTarget) {
            lastTarget = live;
            targetHpSmooth = live.getHealth();
            targetTrailSmooth = live.getHealth();
            lastTargetHurt = live.hurtTime;
         }

         if (live.hurtTime > lastTargetHurt && live.hurtTime >= 6) {
            targetHurtFlash = 1.0F;
            targetHitPhase = 0.0F;
            // Detect servers that spoof/hide player health (stuck at full maxHealth after taking a hit)
            if (live instanceof PlayerEntity && live != mc.player) {
               float raw = live.getHealth();
               float mxHp = Math.max(1.0F, live.getMaxHealth());
               if (Float.isNaN(raw) || raw <= 0.0F || Math.abs(raw - mxHp) < 0.001F) {
                  HIDDEN_HP_ENTITIES.add(live.getId());
               } else {
                  HIDDEN_HP_ENTITIES.remove(live.getId());
               }
            }
         } else if (live instanceof PlayerEntity && live != mc.player) {
            float raw = live.getHealth();
            float mxHp = Math.max(1.0F, live.getMaxHealth());
            if (!Float.isNaN(raw) && raw > 0.0F && Math.abs(raw - mxHp) > 0.05F) {
               HIDDEN_HP_ENTITIES.remove(live.getId());
            }
         }

         lastTargetHurt = live.hurtTime;
      }

      targetHurtFlash = Math.max(0.0F, targetHurtFlash - dt * 2.6F);
      LivingEntity show = (LivingEntity)(live != null ? live : (chatEdit ? mc.player : lastTarget));
      boolean want = live != null || chatEdit;
      targetAnim = anim ? Ease.step(targetAnim, want ? 1.0F : 0.0F, dt * 12.0F) : (want ? 1.0F : 0.0F);
      if (!(targetAnim <= 0.01F) && show != null) {
         // Resolve accurate HP (preferring real health, falling back to belowName scoreboard, else unknown "?")
         Float resolvedHp = resolveTargetHealth(mc, show);
         boolean hpUnknown = resolvedHp == null;
         float abs = Math.max(0.0F, show.getAbsorptionAmount());
         if (!hpUnknown) {
            float hpVal = resolvedHp;
            targetHpSmooth = anim ? Ease.lerp(targetHpSmooth, hpVal, Math.min(1.0F, dt * 14.0F)) : hpVal;
         }

         float w = 204.0F;
         float h = 44.0F;
         place("targethud", w, h, sw, sh);
         float a = Ease.outExpo(targetAnim);
         float prevA = Draw.alpha(a);
         float hit = targetHurtFlash;
         float hitSq = hit * hit;
         if (hit > 0.001F) {
            targetHitPhase += dt * 44.0F;
         }

         float shakeX = hit > 0.001F ? (float)Math.sin(targetHitPhase) * hitSq * 1.4F : 0.0F;
         float x = POS[0] + shakeX;
         float y = POS[1] + (1.0F - a) * 6.0F - hitSq * 2.2F;
         drawCard(x, y, w, h, chatEdit, "targethud", mx, my);

         float padX = 7.0F;
         float topY = y + 6.0F;

         // Left: crisp 2D player head avatar with smooth hurt tint
         float headBox = 30.0F;
         float headX = x + padX;
         float headY = y + (h - headBox) * 0.5F;
         int headBorder = hit > 0.05F ? Colors.lerp(Theme.CARD_BORDER, 0xFFFFFFFF, hit * 0.8F) : Theme.CARD_BORDER;
         Theme.box(headX, headY, headBox, headBox, 4.0F, 1.0F, headBorder, Theme.CHIP);

         float innerPad = 2.0F;
         float innerSz = headBox - innerPad * 2.0F;
         if (show instanceof AbstractClientPlayerEntity acp) {
            int headAlpha = Math.max(0, Math.min(255, Math.round(a * 255.0F)));
            int gb = Math.max(135, Math.round(255.0F - hit * 110.0F));
            int tint = (headAlpha << 24) | (0xFF << 16) | (gb << 8) | gb;
            ctx.getMatrices().pushMatrix();
            float s = Draw.S;
            ctx.getMatrices().translate((headX + innerPad) * s, (headY + innerPad) * s);
            ctx.getMatrices().scale(s, s);
            PlayerSkinDrawer.draw(ctx, acp.getSkin(), 0, 0, Math.round(innerSz), tint);
            ctx.getMatrices().popMatrix();
         } else {
            String init = show.getName().getString();
            String ch = (init != null && !init.isEmpty()) ? init.substring(0, 1).toUpperCase(Locale.ROOT) : "?";
            Draw.textCentered(ch, headX + headBox * 0.5F, headY + headBox * 0.5F - 4.0F, Theme.ACCENT_A, true);
         }

         float contentX = headX + headBox + 6.5F;

         // Top-right: colored rounded HP pill ("20 ♥" green / yellow / red, or "? ♥" gray if hidden)
         String hpLabel;
         int pillBg;
         int pillBorder;
         if (hpUnknown) {
            hpLabel = "?";
            pillBg = Colors.withAlpha(0xFF4A4A4A, 195);
            pillBorder = Colors.withAlpha(0xFF8B8B8B, 150);
         } else {
            float totalHp = Math.max(0.0F, targetHpSmooth + abs);
            float maxHpVal = Math.max(1.0F, show.getMaxHealth());
            float hpFrac = Ease.clamp(totalHp / maxHpVal, 0.0F, 1.0F);
            int hpRound = Math.round(totalHp);
            if (Math.abs(totalHp - hpRound) < 0.08F) {
               hpLabel = Integer.toString(hpRound);
            } else {
               int hpTenth = Math.round(totalHp * 10.0F);
               if (hpTenth != cachedHpTenth) {
                  cachedHpTenth = hpTenth;
                  cachedHpStr = formatTenths(hpTenth, "");
               }
               hpLabel = cachedHpStr;
            }

            // Монохром: уровень здоровья читается ЯРКОСТЬЮ — от светлого к тёмному.
            // Поглощение отличается добавкой белого штриха в кромке.
            if (abs > 0.5F) {
               pillBg = Colors.withAlpha(0xFFE8E8E8, 225);
               pillBorder = Colors.withAlpha(0xFFFFFFFF, 195);
            } else if (hpFrac > 0.6F) {
               pillBg = Colors.withAlpha(0xFFDCDCDC, 225);
               pillBorder = Colors.withAlpha(0xFFF2F2F2, 185);
            } else if (hpFrac > 0.3F) {
               pillBg = Colors.withAlpha(0xFF9A9A9A, 225);
               pillBorder = Colors.withAlpha(0xFFC4C4C4, 185);
            } else {
               pillBg = Colors.withAlpha(0xFF5C5C5C, 225);
               pillBorder = Colors.withAlpha(0xFF8A8A8A, 185);
            }
         }

         float hpTxtW = Draw.widthTabular(hpLabel, true);
         float heartSz = 7.5F;
         float pillW = Math.max(32.0F, hpTxtW + heartSz + 12.5F);
         float pillH = 13.0F;
         float pillX = x + w - padX - pillW;
         float pillY = topY - 1.5F;
         Theme.box(pillX, pillY, pillW, pillH, 3.6F, 0.9F, pillBorder, pillBg);
         Draw.textTabular(hpLabel, pillX + 5.0F, pillY + 2.5F, 0xFFFFFFFF, true);
         Draw.icon(ICON_HEART, pillX + pillW - 4.5F - heartSz, pillY + (pillH - heartSz) * 0.5F, heartSz, 64, 0xFFFFFFFF);

         // Top-left (right of 2D head): clean player name
         String name = Draw.sanitize(show.getName().getString());
         if (name.isEmpty()) {
            name = "Target";
         }

         float maxNameW = Math.max(38.0F, pillX - contentX - 5.0F);
         Draw.text(Draw.fit(name, maxNameW, true), contentX, topY, Theme.TEXT, true);

         // Bottom row: 4 armor pieces on left + Offhand & Mainhand on right
         float eqY = y + 21.5F;
         float slotW = 16.5F;
         float slotH = 17.5F;
         float gap = 2.5F;
         float sx = contentX;

         for (int i = 0; i < 4; i++) {
            ItemStack armor = show.getEquippedStack(ARMOR_SLOTS[i]);
            drawTargetEquipSlot(ctx, armor, sx, eqY, slotW, slotH, true);
            sx += slotW + gap;
         }

         // Right-aligned Offhand & Mainhand slots directly beneath the HP pill
         float handPairW = slotW * 2.0F + gap;
         float handX = x + w - padX - handPairW;
         drawTargetEquipSlot(ctx, show.getOffHandStack(), handX, eqY, slotW, slotH, false);
         drawTargetEquipSlot(ctx, show.getMainHandStack(), handX + slotW + gap, eqY, slotW, slotH, false);

         if (hit > 0.01F) {
            float sweepW = 34.0F;
            float sweepX = x + (w + sweepW) * (1.0F - hit) - sweepW;
            Draw.clip(x, y, w, h);
            Draw.fill(sweepX, y, sweepW, h, Colors.withAlpha(-1, Math.round(52.0F * hit)));
            Draw.unclip();
         }

         Draw.restore(prevA);
      }
   }

   private static Float resolveTargetHealth(MinecraftClient mc, LivingEntity show) {
      float raw = show.getHealth();
      if (show == mc.player) {
         return Float.isNaN(raw) ? null : Math.max(0.0F, raw);
      }

      if (show instanceof PlayerEntity pl && mc.world != null) {
         // Check belowName scoreboard objective (used by many servers to display real HP)
         Scoreboard sb = mc.world.getScoreboard();
         ScoreboardObjective obj = sb.getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
         if (obj != null) {
            ReadableScoreboardScore score = sb.getScore(pl, obj);
            if (score != null) {
               int val = score.getScore();
               if (val > 0 && val <= 1000) {
                  return (float)val;
               }
            }
         }

         if (HIDDEN_HP_ENTITIES.contains(show.getId())) {
            return null;
         }
      }

      if (Float.isNaN(raw) || (raw <= 0.0F && show.isAlive())) {
         return null;
      }

      return Math.max(0.0F, raw);
   }

   private static void drawTargetEquipSlot(DrawContext ctx, ItemStack stack, float x, float y, float w, float h, boolean armorSlot) {
      int slotBg = Colors.withAlpha(Theme.CHIP, 160);
      Theme.box(x, y, w, h, 3.0F, 0.85F, Colors.withAlpha(Theme.CARD_BORDER, 165), slotBg);
      if (stack == null || stack.isEmpty()) {
         return;
      }

      boolean hasDur = stack.isDamageable();
      float iconSz = 12.0F;
      float itemScale = (iconSz * Draw.S) / 16.0F;
      float px = (x + (w - iconSz) * 0.5F) * Draw.S;
      float py = (y + (hasDur ? 1.5F : (h - iconSz) * 0.5F)) * Draw.S;
      ctx.getMatrices().pushMatrix();
      ctx.getMatrices().translate(px, py);
      ctx.getMatrices().scale(itemScale, itemScale);
      ctx.drawItem(stack, 0, 0);
      ctx.getMatrices().popMatrix();

      // Clean thin horizontal durability bar right under each armor/weapon icon (matches reference layout)
      if (hasDur) {
         int maxD = Math.max(1, stack.getMaxDamage());
         int rem = Math.max(0, maxD - stack.getDamage());
         float frac = Ease.clamp((float)rem / maxD, 0.0F, 1.0F);
         // Монохром: чем целее предмет, тем светлее полоса.
         int durCol = Colors.lerp(0xFF6E6E6E, 0xFFFFFFFF, frac);
         float barX = x + 2.2F;
         float barW = w - 4.4F;
         float barY = y + h - 3.0F;
         Draw.rrect(barX, barY, barW, 1.7F, 0.8F, Colors.withAlpha(0xFF000000, 145));
         float fillW = Math.max(1.2F, barW * frac);
         Draw.rrect(barX, barY, fillW, 1.7F, 0.8F, durCol);
      }
   }

   private static void renderWaypointsHud(MinecraftClient mc, int sw, int sh, float dt, boolean anim, boolean chatEdit, int mx, int my) {
      List<UiState.Waypoint> selected = UiState.selectedHudWaypoints();
      boolean hasLive = !selected.isEmpty();
      boolean want = chatEdit || hasLive;
      waypointsAnim = anim ? Ease.step(waypointsAnim, want ? 1.0F : 0.0F, dt * 11.0F) : (want ? 1.0F : 0.0F);
      if (waypointsAnim <= 0.01F) {
         return;
      }

      boolean preview = chatEdit && !hasLive;
      int rowCount = preview ? 2 : Math.min(selected.size(), 6);
      float headerH = 21.0F;
      float rowH = 19.0F;
      float pad = 8.5F;
      float w = 158.0F;
      Geo.Pos pos = mc.player != null && mc.world != null
         ? new Geo.Pos(mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYaw(), mc.world.getRegistryKey().getValue().toString())
         : null;

      if (!preview) {
         for (int i = 0; i < rowCount; i++) {
            UiState.Waypoint wp = selected.get(i);
            String dStr = formatWaypointDist(pos, wp);
            float rw = pad * 2.0F + 16.0F + Draw.width(wp.name(), true) + Draw.widthTabular(dStr, true) + 18.0F;
            if (rw > w) {
               w = Math.min(220.0F, rw);
            }
         }
      }

      float h = headerH + 4.0F + rowCount * rowH + 5.0F;
      place("waypoints", w, h, sw, sh);
      float a = Ease.outExpo(waypointsAnim);
      float prevA = Draw.alpha(a);
      float x = POS[0];
      float y = POS[1] + (1.0F - a) * 5.0F;
      drawCard(x, y, w, h, chatEdit, "waypoints", mx, my);
      Draw.icon(ICON_WAYPOINTS, x + pad, y + 5.5F, 10.0F, 64, Theme.ACCENT_A);
      Draw.text(I18n.t("Waypoints"), x + pad + 14.0F, y + 6.0F, Theme.TEXT, true);
      String cnt = intStr(rowCount);
      Draw.textTabular(cnt, x + w - pad - Draw.widthTabular(cnt, false), y + 6.0F, Theme.TEXT_MUTED, false);
      Draw.fill(x + pad, y + headerH, w - pad * 2.0F, 1.2F, Theme.CARD_BORDER);

      float ry = y + headerH + 4.0F;
      if (preview) {
         drawWaypointHudRow(x, ry, w, pad, "Base", "1.9km", 0.45F, true);
         drawWaypointHudRow(x, ry + rowH, w, pad, "Airdrop", "320m", -0.85F, true);
      } else {
         float follow = 1.0F - (float)Math.exp(-13.0F * dt);
         float pt = mc.getRenderTickCounter().getTickProgress(false);
         double px = MathHelper.lerp(pt, mc.player.lastRenderX, mc.player.getX());
         double pz = MathHelper.lerp(pt, mc.player.lastRenderZ, mc.player.getZ());
         float playerYaw = MathHelper.lerpAngleDegrees(pt, mc.player.lastYaw, mc.player.getYaw());

         for (int i = 0; i < rowCount; i++) {
            UiState.Waypoint wp = selected.get(i);
            boolean sameDim = pos != null && Geo.sameDim(pos, wp);
            String dStr = formatWaypointDist(pos, wp);
            float rad = 0.0F;
            if (sameDim) {
               double dx = (wp.x() + 0.5) - px;
               double dz = (wp.z() + 0.5) - pz;
               float worldYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
               float targetDeg = MathHelper.wrapDegrees(worldYaw - playerYaw);
               Float prevDeg = WP_SMOOTH_ANGLES.get(wp.name());
               float smoothDeg;
               if (prevDeg == null || !anim) {
                  smoothDeg = targetDeg;
               } else {
                  float diff = MathHelper.wrapDegrees(targetDeg - prevDeg);
                  smoothDeg = prevDeg + diff * follow;
               }

               WP_SMOOTH_ANGLES.put(wp.name(), smoothDeg);
               rad = (float)Math.toRadians(smoothDeg);
            }

            drawWaypointHudRow(x, ry, w, pad, wp.name(), dStr, rad, sameDim);
            ry += rowH;
         }
      }

      Draw.restore(prevA);
   }

   private static void drawWaypointHudRow(float x, float ry, float w, float pad, String name, String distText, float arrowRad, boolean showArrow) {
      if (showArrow) {
         Draw.iconRot(ICON_ARROW, x + pad + 5.0F, ry + 8.5F, 9.5F, 64, arrowRad, Theme.ACCENT_A);
      } else {
         Draw.circle(x + pad + 5.0F, ry + 8.5F, 2.2F, Theme.TEXT_FAINT);
      }

      float dw = Draw.widthTabular(distText, true);
      float maxNameW = Math.max(36.0F, w - pad * 2.0F - 15.0F - dw - 8.0F);
      Draw.text(Draw.fit(name, maxNameW, false), x + pad + 14.5F, ry + 4.5F, Theme.TEXT, false);
      Draw.textTabular(distText, x + w - pad - dw, ry + 4.5F, Theme.ACCENT_A, true);
   }

   private static String formatWaypointDist(Geo.Pos pos, UiState.Waypoint wp) {
      if (pos == null) {
         return "—";
      } else if (!Geo.sameDim(pos, wp)) {
         return I18n.t("Dim");
      } else {
         double d = Geo.distance(pos, wp);
         SB.setLength(0);
         if (d >= 1000.0) {
            int tenths = (int)Math.round(d * 0.01);
            SB.append(tenths / 10).append('.').append(tenths % 10).append(I18n.ru() ? "км" : "km");
         } else {
            SB.append(Math.round(d)).append(I18n.ru() ? "м" : "m");
         }
         return SB.toString();
      }
   }

   private static void renderCooldowns(DrawContext ctx, MinecraftClient mc, int sw, int sh, float dt, boolean anim, boolean chatEdit, int mx, int my) {
      List<CooldownTracker.ActiveCooldown> list = CooldownTracker.active();
      boolean hasLive = !list.isEmpty();
      boolean want = chatEdit || hasLive;
      cooldownsAnim = anim ? Ease.step(cooldownsAnim, want ? 1.0F : 0.0F, dt * 11.5F) : (want ? 1.0F : 0.0F);
      if (cooldownsAnim <= 0.01F) {
         return;
      }

      boolean preview = chatEdit && !hasLive;
      int rowCount = preview ? 2 : Math.min(list.size(), 8);
      float headerH = 21.0F;
      float rowH = 19.5F;
      float pad = 8.5F;
      float w = 156.0F;
      if (!preview) {
         for (int i = 0; i < rowCount; i++) {
            CooldownTracker.ActiveCooldown cd = list.get(i);
            String tStr = formatCooldownSec(cd.remainingSec());
            float rw = pad * 2.0F + 16.0F + Draw.width(cd.label(), false) + Draw.widthTabular(tStr, true) + 20.0F;
            if (rw > w) {
               w = Math.min(220.0F, rw);
            }
         }
      }

      float h = headerH + 4.0F + rowCount * rowH + 5.0F;
      place("cooldowns", w, h, sw, sh);
      float a = Ease.outExpo(cooldownsAnim);
      float prevA = Draw.alpha(a);
      float x = POS[0];
      float y = POS[1] + (1.0F - a) * 5.0F;
      drawCard(x, y, w, h, chatEdit, "cooldowns", mx, my);
      Draw.icon(ICON_TIMER, x + pad, y + 5.5F, 10.0F, 64, Theme.ACCENT_A);
      Draw.text(I18n.t("Cooldowns"), x + pad + 14.0F, y + 6.0F, Theme.TEXT, true);
      String cnt = intStr(rowCount);
      Draw.textTabular(cnt, x + w - pad - Draw.widthTabular(cnt, false), y + 6.0F, Theme.TEXT_MUTED, false);
      Draw.fill(x + pad, y + headerH, w - pad * 2.0F, 1.2F, Theme.CARD_BORDER);

      float ry = y + headerH + 4.0F;
      if (preview) {
         drawCooldownRow(ctx, new ItemStack(Items.GOLDEN_APPLE), "Golden Apple", "3.0s", 0.65F, x, ry, w, pad);
         drawCooldownRow(ctx, new ItemStack(Items.ENDER_PEARL), "Ender Pearl", "1.2s", 0.35F, x, ry + rowH, w, pad);
      } else {
         for (int i = 0; i < rowCount; i++) {
            CooldownTracker.ActiveCooldown cd = list.get(i);
            drawCooldownRow(ctx, cd.icon(), cd.label(), formatCooldownSec(cd.remainingSec()), cd.fraction(), x, ry, w, pad);
            ry += rowH;
         }
      }

      Draw.restore(prevA);
   }

   private static void drawCooldownRow(DrawContext ctx, ItemStack icon, String label, String timeStr, float frac, float x, float ry, float w, float pad) {
      if (icon != null && !icon.isEmpty()) {
         float iconSz = 12.0F;
         float itemScale = (iconSz * Draw.S) / 16.0F;
         float px = (x + pad) * Draw.S;
         float py = (ry + 2.5F) * Draw.S;
         ctx.getMatrices().pushMatrix();
         ctx.getMatrices().translate(px, py);
         ctx.getMatrices().scale(itemScale, itemScale);
         ctx.drawItem(icon, 0, 0);
         ctx.getMatrices().popMatrix();
      } else {
         Draw.circle(x + pad + 5.5F, ry + 8.5F, 2.5F, Theme.ACCENT_A);
      }

      float tw = Draw.widthTabular(timeStr, true);
      float textX = x + pad + 15.5F;
      float maxLabelW = Math.max(32.0F, w - pad * 2.0F - 15.5F - tw - 8.0F);
      Draw.text(Draw.fit(label, maxLabelW, false), textX, ry + 3.5F, Theme.TEXT_DIM, false);
      int tCol = frac < 0.25F ? -11870592 : Theme.TEXT;
      Draw.textTabular(timeStr, x + w - pad - tw, ry + 3.5F, tCol, true);
      // Slim progress bar under row
      float barX = textX;
      float barW = Math.max(12.0F, x + w - pad - barX);
      float barY = ry + 15.2F;
      Draw.rrect(barX, barY, barW, 1.5F, 0.75F, Colors.withAlpha(Theme.CARD_BORDER, 100));
      if (frac > 0.01F) {
         Draw.rrect(barX, barY, Math.max(2.0F, barW * frac), 1.5F, 0.75F, Theme.ACCENT_A);
      }
   }

   private static String formatCooldownSec(float sec) {
      SB.setLength(0);
      if (sec >= 60.0F) {
         int total = Math.round(sec);
         int rem = total % 60;
         SB.append(total / 60).append(':');
         if (rem < 10) {
            SB.append('0');
         }
         SB.append(rem);
      } else {
         int tenths = Math.max(0, Math.round(sec * 10.0F));
         SB.append(tenths / 10).append('.').append(tenths % 10).append(I18n.ru() ? "с" : "s");
      }
      return SB.toString();
   }

   private static void renderNotifications(MinecraftClient mc, int sw, int sh, float dt, boolean anim, boolean chatEdit, int mx, int my) {
      Notifications.snapshotInto(LIVE_NOTIFS, dt);
      boolean preview = chatEdit && LIVE_NOTIFS.isEmpty();
      if (preview || !LIVE_NOTIFS.isEmpty()) {
         float cardH = 30.0F;
         float gap = 5.0F;
         int count = preview ? 1 : LIVE_NOTIFS.size();
         float cardW = 166.0F;
         if (!preview) {
            for (int i = 0; i < count; i++) {
               Notifications.Item it = LIVE_NOTIFS.get(i);
               String pill = statusBadgeText(it.kind);
               float needed = 34.0F + Draw.width(it.title, true) + 12.0F + Draw.width(pill, true) + 22.0F;
               if (needed > cardW) {
                  cardW = Math.min(232.0F, needed);
               }
            }
         }

         float totalH = count * cardH + Math.max(0, count - 1) * gap;
         place("notifications", cardW, totalH, sw, sh);
         float bx = POS[0];
         float by = POS[1];
         if (preview) {
            drawModernToast(bx, by, cardW, cardH, "TriggerBot", I18n.t("Enabled"), Notifications.Kind.ENABLED, 0.3F, 1.0F, chatEdit, mx, my);
         } else {
            long now = System.currentTimeMillis();
            float targetY = by + totalH - cardH;
            float yFollow = 1.0F - (float)Math.exp(-15.0F * dt);

            for (int i = count - 1; i >= 0; i--) {
               Notifications.Item it = LIVE_NOTIFS.get(i);
               if (!Float.isNaN(it.animY) && anim) {
                  it.animY = it.animY + (targetY - it.animY) * yFollow;
               } else {
                  it.animY = targetY;
               }

               float e = anim ? Ease.outExpo(it.slide) : 1.0F;
               float slideX = (1.0F - e) * 26.0F;
               drawModernToast(bx + slideX, it.animY, cardW, cardH, it.title, it.subtitle, it.kind, it.progress(now), e, chatEdit, mx, my);
               targetY -= cardH + gap;
            }
         }
      }
   }

   private static String statusBadgeText(Notifications.Kind kind) {
      return switch (kind) {
         case ENABLED -> "ON";
         case DISABLED -> "OFF";
         case INFO -> "INFO";
      };
   }

   private static void drawModernToast(
      float x, float y, float w, float h, String title, String sub, Notifications.Kind kind, float progress, float alpha, boolean chatEdit, int mx, int my
   ) {
      float prevA = Draw.alpha(alpha);
      drawCard(x, y, w, h, chatEdit, "notifications", mx, my);

      int accent = switch (kind) {
         case ENABLED -> -11870592;
         case DISABLED -> -495247;
         case INFO -> Theme.ACCENT_A;
      };
      float bSz = 17.0F;
      float bx = x + 7.0F;
      float by = y + (h - 2.5F - bSz) * 0.5F;
      Theme.box(bx, by, bSz, bSz, 4.0F, 1.0F, Colors.withAlpha(accent, 96), Colors.withAlpha(accent, 34));
      if (kind == Notifications.Kind.ENABLED) {
         Draw.icon(ICON_CHECK, bx + (bSz - 10.0F) * 0.5F, by + (bSz - 10.0F) * 0.5F, 10.0F, 64, accent);
      } else if (kind == Notifications.Kind.DISABLED) {
         Draw.textCentered("×", bx + bSz * 0.5F, by + (bSz - 9.0F) * 0.5F - 0.5F, accent, true);
      } else {
         Draw.icon(ICON_NOTIFY, bx + (bSz - 10.0F) * 0.5F, by + (bSz - 10.0F) * 0.5F, 10.0F, 64, accent);
      }

      String badge = statusBadgeText(kind);
      float pillW = Math.max(24.0F, Draw.width(badge, true) + 10.0F);
      float pillH = 13.5F;
      float pillX = x + w - 8.0F - pillW;
      float pillY = y + (h - 2.5F - pillH) * 0.5F;
      Theme.box(pillX, pillY, pillW, pillH, 3.5F, 1.0F, Colors.withAlpha(accent, 85), Colors.withAlpha(accent, 32));
      Draw.textCentered(badge, pillX + pillW * 0.5F, pillY + (pillH - 9.0F) * 0.5F, accent, true);
      float tx = bx + bSz + 7.5F;
      float maxTw = Math.max(36.0F, pillX - tx - 6.0F);
      if (kind == Notifications.Kind.INFO && sub != null && !sub.isEmpty()) {
         Draw.text(Draw.fit(title, maxTw, true), tx, y + 4.5F, Theme.TEXT, true);
         Draw.text(Draw.fit(sub, maxTw, false), tx, y + 14.5F, Theme.TEXT_MUTED, false);
      } else {
         Draw.text(Draw.fit(title, maxTw, true), tx, y + (h - 2.5F - 9.0F) * 0.5F, Theme.TEXT, true);
      }

      float rem = 1.0F - Ease.clamp(progress, 0.0F, 1.0F);
      float trackW = w - 12.0F;
      Draw.rrect(x + 6.0F, y + h - 3.4F, trackW, 1.6F, 0.8F, Colors.withAlpha(Theme.CARD_BORDER, 112));
      if (rem > 0.01F) {
         Draw.rrect(x + 6.0F, y + h - 3.4F, Math.max(2.0F, trackW * rem), 1.6F, 0.8F, Colors.withAlpha(accent, 216));
      }

      Draw.restore(prevA);
   }

   private static void renderArmor(DrawContext ctx, MinecraftClient mc, int sw, int sh, boolean chatEdit, int mx, int my) {
      int equipped = 0;

      for (EquipmentSlot sl : ARMOR_SLOTS) {
         if (!mc.player.getEquippedStack(sl).isEmpty()) {
            equipped++;
         }
      }

      if (equipped != 0 || chatEdit) {
         float slotW = 34.0F;
         float gap = 4.5F;
         float pad = 6.0F;
         float w = pad * 2.0F + 4.0F * slotW + 3.0F * gap;
         float h = 40.0F;
         place("armor", w, h, sw, sh);
         float x = POS[0];
         float y = POS[1];
         drawCard(x, y, w, h, chatEdit, "armor", mx, my);
         float cx = x + pad;

         for (int i = 0; i < 4; i++) {
            ItemStack st = mc.player.getEquippedStack(ARMOR_SLOTS[i]);
            Theme.box(cx, y + 4.5F, slotW, 31.0F, 3.8F, 1.0F, Theme.CARD_BORDER, Theme.CHIP);
            if (!st.isEmpty()) {
               float itemDrawSz = 14.0F * Draw.S;
               float itemScale = itemDrawSz / 16.0F;
               float px = (cx + (slotW - 14.0F) * 0.5F) * Draw.S;
               float py = (y + 6.5F) * Draw.S;
               ctx.getMatrices().pushMatrix();
               ctx.getMatrices().translate(px, py);
               ctx.getMatrices().scale(itemScale, itemScale);
               ctx.drawItem(st, 0, 0);
               ctx.getMatrices().popMatrix();
               int max = st.getMaxDamage();
               int pct = max > 0 ? Math.max(0, Math.min(100, Math.round((max - st.getDamage()) * 100.0F / max))) : 100;
               float frac = pct * 0.01F;
               int col = frac > 0.5F ? Colors.lerp(-278748, -11870592, (frac - 0.5F) * 2.0F) : Colors.lerp(-495247, -278748, frac * 2.0F);
               String pStr = intStr(pct) + "%";
               Draw.textCentered(pStr, cx + slotW * 0.5F, y + 21.5F, col, true);
               float bw = slotW - 6.0F;
               Draw.rrect(cx + 3.0F, y + 31.5F, bw, 2.2F, 1.0F, Theme.TRACK);
               if (frac > 0.02F) {
                  Draw.rrect(cx + 3.0F, y + 31.5F, Math.max(2.0F, bw * frac), 2.2F, 1.0F, col);
               }
            } else {
               Draw.textCentered(ARMOR_TAG[i], cx + slotW * 0.5F, y + 15.5F, Theme.OFF_TEXT, false);
            }

            cx += slotW + gap;
         }
      }
   }

   private static void renderKeystrokes(MinecraftClient mc, int sw, int sh, float dt, boolean anim, boolean chatEdit, int mx, int my) {
      GameOptions o = mc.options;
      boolean[] pressed = new boolean[]{
         o.forwardKey.isPressed(),
         o.leftKey.isPressed(),
         o.backKey.isPressed(),
         o.rightKey.isPressed(),
         o.jumpKey.isPressed(),
         o.attackKey.isPressed(),
         o.useKey.isPressed()
      };

      for (int i = 0; i < 7; i++) {
         KEY_ANIM[i] = anim ? Ease.step(KEY_ANIM[i], pressed[i] ? 1.0F : 0.0F, dt * 18.0F) : (pressed[i] ? 1.0F : 0.0F);
      }

      float cell = 24.0F;
      float gap = 3.5F;
      float w = cell * 3.0F + gap * 2.0F;
      float h = cell * 2.0F + gap + 20.0F + gap + 15.0F;
      place("keystrokes", w, h, sw, sh);
      float x = POS[0];
      float y = POS[1];
      if (chatEdit) {
         HudOverlay.Rect box = ALL_RECTS.get("keystrokes");
         boolean active = "keystrokes".equals(dragId) || box != null && box.hit(mx, my);
         Theme.box(x - 3.0F, y - 3.0F, w + 6.0F, h + 6.0F, 4.5F, 1.2F, active ? Theme.ACCENT_A : Theme.CARD_BORDER, Colors.withAlpha(Theme.PANEL, 96));
      }

      drawKeyCell(x + cell + gap, y, cell, cell, "W", KEY_ANIM[0]);
      float r2 = y + cell + gap;
      drawKeyCell(x, r2, cell, cell, "A", KEY_ANIM[1]);
      drawKeyCell(x + cell + gap, r2, cell, cell, "S", KEY_ANIM[2]);
      drawKeyCell(x + (cell + gap) * 2.0F, r2, cell, cell, "D", KEY_ANIM[3]);
      float r3 = r2 + cell + gap;
      float mbW = (w - gap) * 0.5F;
      int lc = CombatExtrasFeature.lmbCps();
      int rc = CombatExtrasFeature.rmbCps();
      drawKeyCell(x, r3, mbW, 20.0F, lc > 0 ? "L " + lc : "LMB", KEY_ANIM[5]);
      drawKeyCell(x + mbW + gap, r3, mbW, 20.0F, rc > 0 ? "R " + rc : "RMB", KEY_ANIM[6]);
      float r4 = r3 + 20.0F + gap;
      drawKeyCell(x, r4, w, 15.0F, "", KEY_ANIM[4]);
      int barCol = Colors.lerp(Theme.TEXT, Theme.ON_ACCENT, KEY_ANIM[4]);
      Draw.rrect(x + w * 0.5F - 14.0F, r4 + 6.7F, 28.0F, 1.6F, 0.8F, barCol);
   }

   private static void drawKeyCell(float x, float y, float w, float h, String lbl, float press) {
      int bg = Colors.lerp(Theme.PANEL, Theme.ACCENT_A, press * 0.9F);
      int border = Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, press);
      int txt = Colors.lerp(Theme.TEXT, Theme.ON_ACCENT, press);
      Theme.box(x, y, w, h, 4.0F, 1.2F, border, bg);
      Draw.textCentered(lbl, x + w * 0.5F, y + (h - 9.0F) * 0.5F, txt, true);
   }

   private static int cachedXyzX = Integer.MIN_VALUE;
   private static int cachedXyzY = Integer.MIN_VALUE;
   private static int cachedXyzZ = Integer.MIN_VALUE;
   private static String cachedXyzStr = "XYZ 0, 0, 0";
   private static int cachedBpsTenth = -1;
   private static String cachedSpdStr = "0.0 b/s";

   private static void renderCoordinates(MinecraftClient mc, int sw, int sh, boolean chatEdit, int mx, int my) {
      int px = (int)Math.floor(mc.player.getX());
      int py = (int)Math.floor(mc.player.getY());
      int pz = (int)Math.floor(mc.player.getZ());
      if (px != cachedXyzX || py != cachedXyzY || pz != cachedXyzZ) {
         cachedXyzX = px;
         cachedXyzY = py;
         cachedXyzZ = pz;
         SB.setLength(0);
         SB.append("XYZ ").append(px).append(", ").append(py).append(", ").append(pz);
         cachedXyzStr = SB.toString();
      }

      double bps = Math.hypot(mc.player.getX() - mc.player.lastX, mc.player.getZ() - mc.player.lastZ) * 20.0;
      int bpsTenth = (int)Math.round(bps * 10.0);
      if (bpsTenth != cachedBpsTenth) {
         cachedBpsTenth = bpsTenth;
         SB.setLength(0);
         SB.append(bpsTenth / 10).append('.').append(bpsTenth % 10).append(" b/s");
         cachedSpdStr = SB.toString();
      }

      String xyz = cachedXyzStr;
      String spd = cachedSpdStr;
      float pad = 8.5F;
      float h = 21.0F;
      float xyzW = Draw.widthTabular(xyz, true);
      float spdW = Draw.widthTabular(spd, false);
      float w = pad * 2.0F + xyzW + 12.0F + spdW;
      place("coords", w, h, sw, sh);
      float x = POS[0];
      float y = POS[1];
      drawCard(x, y, w, h, chatEdit, "coords", mx, my);
      float ty = y + (h - 9.0F) * 0.5F;
      Draw.textTabular(xyz, x + pad, ty, Theme.TEXT, true);
      Draw.fill(x + pad + xyzW + 5.5F, y + 5.5F, 1.1F, h - 11.0F, Theme.CARD_BORDER);
      Draw.textTabular(spd, x + pad + xyzW + 12.0F, ty, Theme.TEXT_MUTED, false);
   }

   private static void renderArrayList(int sw, int sh, float dt, boolean anim, boolean chatEdit, int mx, int my) {
      ARRAY_SORTED.clear();
      int modCount = Math.min(Modules.ALL.size(), 128);
      float maxW = 76.0F;
      float rowH = 16.5F;
      float totalH = 0.0F;

      for (int i = 0; i < modCount; i++) {
         Module m = Modules.ALL.get(i);
         boolean show = m.on() && m != Modules.HUD && m != Modules.APPEARANCE;
         float target = show ? 1.0F : 0.0F;
         float next = anim ? Ease.step(ARRAY_ROW_ANIM[i], target, dt * (show ? 14.0F : 11.0F)) : target;
         if (next < 0.005F) {
            next = 0.0F;
         } else if (next > 0.995F) {
            next = 1.0F;
         }

         ARRAY_ROW_ANIM[i] = next;
         if (next > 0.005F) {
            ARRAY_SORTED.add(m);
         }
      }

      if (!ARRAY_SORTED.isEmpty() || chatEdit) {
         ARRAY_SORTED.sort((a, b) -> Float.compare(Draw.width(b.name, true), Draw.width(a.name, true)));
         int limit = Math.min(ARRAY_SORTED.size(), 16);

         for (int i = 0; i < limit; i++) {
            Module m = ARRAY_SORTED.get(i);
            int idx = Modules.ALL.indexOf(m);
            float ea = Ease.outExpo(idx >= 0 ? ARRAY_ROW_ANIM[idx] : 1.0F);
            float rw = Draw.width(m.name, true) + 18.0F;
            if (rw > maxW) {
               maxW = rw;
            }

            totalH += ea * rowH;
         }

         if (limit == 0 && chatEdit) {
            totalH = rowH * 2.0F;
            maxW = 94.0F;
         }

         place("arraylist", maxW, Math.max(rowH, totalH), sw, sh);
         float x = POS[0];
         float y = POS[1];
         boolean alignRight = UiState.hudPos("arraylist").x >= 0.5F;
         if (chatEdit) {
            HudOverlay.Rect box = ALL_RECTS.get("arraylist");
            boolean active = "arraylist".equals(dragId) || box != null && box.hit(mx, my);
            Theme.box(
               x - 3.0F,
               y - 3.0F,
               maxW + 6.0F,
               Math.max(rowH, totalH) + 6.0F,
               4.5F,
               1.2F,
               active ? Theme.ACCENT_A : Theme.CARD_BORDER,
               Colors.withAlpha(Theme.PANEL, 85)
            );
         }

         float cy = y;
         if (limit == 0 && chatEdit) {
            drawArrayRow(x, cy, maxW, rowH, "TriggerBot", 1.0F, 0.0F, alignRight);
            drawArrayRow(x, cy + rowH, maxW, rowH, "AimAssist", 1.0F, 0.5F, alignRight);
         } else {
            for (int i = 0; i < limit; i++) {
               Module m = ARRAY_SORTED.get(i);
               int idx = Modules.ALL.indexOf(m);
               float ea = Ease.outExpo(idx >= 0 ? ARRAY_ROW_ANIM[idx] : 1.0F);
               float gradT = limit <= 1 ? 0.0F : (float)i / (limit - 1);
               drawArrayRow(x, cy, maxW, rowH, m.name, ea, gradT, alignRight);
               cy += ea * rowH;
            }
         }
      }
   }

   private static void drawArrayRow(float boxX, float y, float boxW, float rowH, String name, float ea, float gradT, boolean alignRight) {
      float prevA = Draw.alpha(ea);
      float rw = Draw.width(name, true) + 15.0F;
      float slide = (1.0F - ea) * (alignRight ? 10.0F : -10.0F);
      float rx = (alignRight ? boxX + boxW - rw : boxX) + slide;
      int acc = Colors.lerp(Theme.ACCENT_A, Theme.ACCENT_B, gradT * 0.7F);
      Theme.box(rx, y + 0.8F, rw, rowH - 1.6F, 3.2F, 1.0F, Colors.withAlpha(Theme.CARD_BORDER, 204), Colors.withAlpha(Theme.PANEL, 216));
      if (alignRight) {
         Draw.rrect(rx + rw - 2.6F, y + 2.6F, 2.0F, rowH - 5.2F, 1.0F, acc);
         Draw.text(name, rx + 6.0F, y + (rowH - 9.0F) * 0.5F, Theme.TEXT, true);
      } else {
         Draw.rrect(rx + 1.2F, y + 2.6F, 2.0F, rowH - 5.2F, 1.0F, acc);
         Draw.text(name, rx + 7.5F, y + (rowH - 9.0F) * 0.5F, Theme.TEXT, true);
      }

      Draw.restore(prevA);
   }

   private static void renderCpsCombo(int sw, int sh, boolean chatEdit, int mx, int my) {
      int lmb = CombatExtrasFeature.lmbCps();
      int rmb = CombatExtrasFeature.rmbCps();
      int combo = CombatExtrasFeature.combo();
      SB.setLength(0);
      SB.append(lmb).append(" | ").append(rmb).append(" CPS");
      String cpsStr = SB.toString();
      SB.setLength(0);
      SB.append("x").append(combo);
      String comboStr = SB.toString();
      float pad = 8.5F;
      float h = 21.0F;
      float cpsW = Draw.widthTabular(cpsStr, true);
      float cLblW = Draw.width("Combo ", false);
      float cValW = Draw.widthTabular(comboStr, true);
      float w = pad * 2.0F + 14.0F + cpsW + 12.0F + cLblW + cValW;
      place("cps", w, h, sw, sh);
      float x = POS[0];
      float y = POS[1];
      drawCard(x, y, w, h, chatEdit, "cps", mx, my);
      float ty = y + (h - 9.0F) * 0.5F;
      Draw.icon(ICON_SPARK, x + pad, y + (h - 10.0F) * 0.5F, 10.0F, 64, Theme.ACCENT_A);
      Draw.textTabular(cpsStr, x + pad + 14.0F, ty, Theme.TEXT, true);
      float sepX = x + pad + 14.0F + cpsW + 5.5F;
      Draw.fill(sepX, y + 5.5F, 1.1F, h - 11.0F, Theme.CARD_BORDER);
      Draw.text("Combo ", sepX + 6.5F, ty, Theme.TEXT_MUTED, false);
      Draw.textTabular(comboStr, sepX + 6.5F + cLblW, ty, combo > 0 ? Theme.ACCENT_A : Theme.TEXT_DIM, true);
   }

   private static void renderSessionInfo(int sw, int sh, boolean chatEdit, int mx, int my) {
      long sec = CombatExtrasFeature.sessionSeconds();
      long mins = sec / 60L;
      long rem = sec % 60L;
      SB.setLength(0);
      if (mins < 10L) {
         SB.append('0');
      }

      SB.append(mins).append(':');
      if (rem < 10L) {
         SB.append('0');
      }

      SB.append(rem);
      String timeStr = SB.toString();
      int kills = CombatExtrasFeature.kills();
      int deaths = CombatExtrasFeature.deaths();
      int kdTenths = deaths == 0 ? kills * 10 : Math.round(kills * 10.0F / deaths);
      String kdStr = formatTenths(kdTenths, "");
      float pad = 8.5F;
      float headerH = 20.0F;
      float rowH = 14.5F;
      float w = 132.0F;
      float h = headerH + 5.0F + rowH * 3.0F + 5.0F;
      place("session", w, h, sw, sh);
      float x = POS[0];
      float y = POS[1];
      drawCard(x, y, w, h, chatEdit, "session", mx, my);
      Draw.icon(ICON_SHIELD, x + pad, y + 5.0F, 10.0F, 64, Theme.ACCENT_A);
      Draw.text(I18n.t("Session"), x + pad + 14.0F, y + 5.5F, Theme.TEXT, true);
      Draw.textTabular(timeStr, x + w - pad - Draw.widthTabular(timeStr, false), y + 5.5F, Theme.TEXT_MUTED, false);
      Draw.fill(x + pad, y + headerH, w - pad * 2.0F, 1.1F, Theme.CARD_BORDER);
      float ry = y + headerH + 4.5F;
      drawStatRow(x, ry, w, pad, I18n.t("Kills"), intStr(kills), Theme.TEXT);
      drawStatRow(x, ry + rowH, w, pad, I18n.t("Deaths"), intStr(deaths), Theme.TEXT_DIM);
      drawStatRow(x, ry + rowH * 2.0F, w, pad, "K/D", kdStr, Theme.ACCENT_A);
   }

   private static void drawStatRow(float x, float y, float w, float pad, String label, String val, int valCol) {
      Draw.text(label, x + pad, y + 2.0F, Theme.TEXT_MUTED, false);
      Draw.textTabular(val, x + w - pad - Draw.widthTabular(val, true), y + 2.0F, valCol, true);
   }

   private static String formatTicks(int ticks) {
      int sec = Math.max(0, ticks / 20);
      if (sec < TIME_SEC_CACHE.length) {
         String cached = TIME_SEC_CACHE[sec];
         if (cached != null) {
            return cached;
         }

         int m = sec / 60;
         int s = sec % 60;
         SB.setLength(0);
         SB.append(m).append(':');
         if (s < 10) {
            SB.append('0');
         }

         SB.append(s);
         String res = SB.toString();
         TIME_SEC_CACHE[sec] = res;
         return res;
      } else {
         int m = sec / 60;
         int s = sec % 60;
         SB.setLength(0);
         SB.append(m).append(':');
         if (s < 10) {
            SB.append('0');
         }

         SB.append(s);
         return SB.toString();
      }
   }

   private static String formatTenths(int tenths, String suffix) {
      SB.setLength(0);
      SB.append(tenths / 10).append('.').append(tenths % 10).append(suffix);
      return SB.toString();
   }

   private static String roman(int n) {
      return switch (n) {
         case 2 -> "II";
         case 3 -> "III";
         case 4 -> "IV";
         case 5 -> "V";
         default -> Integer.toString(n);
      };
   }

   static {
      for (int i = 0; i < SMALL_INT.length; i++) {
         SMALL_INT[i] = Integer.toString(i);
      }

      for (int i = 0; i < 16; i++) {
         LIVE_POTIONS[i] = new HudOverlay.PotionRow();
         LAST_POTIONS[i] = new HudOverlay.PotionRow();
      }

      String[] ids = new String[]{
         "watermark", "binds", "cooldowns", "waypoints", "potions", "staff", "targethud", "notifications", "armor", "keystrokes", "coords", "arraylist", "cps", "session"
      };

      for (String id : ids) {
         ALL_RECTS.put(id, new HudOverlay.Rect(id));
      }

      KEY_ANIM = new float[7];
      ARMOR_SLOTS = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
      ARMOR_TAG = new String[]{"H", "C", "L", "B"};
      cachedFps = -1;
      cachedFpsStr = "0";
      cachedPing = -1;
      cachedPingStr = "0";
      cachedHpTenth = -1;
      cachedHpStr = "20.0";
      cachedMaxHp = -1;
      cachedMaxHpStr = " / 20";
      cachedDistTenth = -1;
      cachedDistStr = "0.0m";
      targetAnim = 0.0F;
      targetHpSmooth = 20.0F;
      targetTrailSmooth = 20.0F;
      targetHurtFlash = 0.0F;
      lastTargetHurt = 0;
      bindsAnim = 0.0F;
      bindsSmoothW = 148.0F;
      potionsAnim = 0.0F;
      staffAnim = 0.0F;
      dragId = null;
   }

   private static final class PotionRow {
      RegistryEntry<StatusEffect> effect;
      String label = "";
      String time = "";
      boolean lowTime;

      void set(RegistryEntry<StatusEffect> effect, String label, String time, boolean lowTime) {
         this.effect = effect;
         this.label = label;
         this.time = time;
         this.lowTime = lowTime;
      }
   }

   public static final class Rect {
      public float x;
      public float y;
      public float w;
      public float h;
      public final String id;

      public Rect(String id) {
         this.id = id;
      }

      public void set(float x, float y, float w, float h) {
         this.x = x;
         this.y = y;
         this.w = w;
         this.h = h;
      }

      public boolean hit(float px, float py) {
         return px >= this.x && py >= this.y && px <= this.x + this.w && py <= this.y + this.h;
      }
   }
}
