package dev.zentrix.ui;

import dev.zentrix.core.Account;
import dev.zentrix.core.Category;
import dev.zentrix.core.Config;
import dev.zentrix.core.Geo;
import dev.zentrix.core.I18n;
import dev.zentrix.core.Keys;
import dev.zentrix.core.Module;
import dev.zentrix.core.Modules;
import dev.zentrix.feature.AmbienceRecovery;
import dev.zentrix.core.Notifications;
import dev.zentrix.core.Setting;
import dev.zentrix.core.UiState;
import dev.zentrix.feature.PanicFeature;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ClickGuiScreen extends Screen {
   private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("zentrix-clickgui");
   private static boolean loggedRenderError;
   private static final Map<String, String> LOWER_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
   private static final int W = 1104;
   private static final int H = 510;
   private static final int SIDE_FULL = 168;
   private static final int SIDE_MINI = 58;
   private static final int HEAD = 50;
   private static final int GAP = 10;
   private static final int CARD_HEAD = 34;
   private static final int TAB_H = 26;
   private static final int MIN_TAB_H = 16;
   private static final float HALF_PI = (float) (Math.PI / 2);
   private static final Category[] CATS = Category.values();
   private static final ClickGuiScreen.Row[] ROWS = new ClickGuiScreen.Row[]{
      ClickGuiScreen.Row.header("Client categories"),
      ClickGuiScreen.Row.everything(),
      ClickGuiScreen.Row.of(Category.COMBAT),
      ClickGuiScreen.Row.of(Category.MOVEMENT),
      ClickGuiScreen.Row.of(Category.PLAYER),
      ClickGuiScreen.Row.of(Category.RENDER),
      ClickGuiScreen.Row.of(Category.VISUAL),
      ClickGuiScreen.Row.of(Category.CLIENT),
      ClickGuiScreen.Row.header("Settings"),
      ClickGuiScreen.Row.of(Category.CONFIGS),
      ClickGuiScreen.Row.of(Category.FRIENDS),
      ClickGuiScreen.Row.of(Category.WAYPOINTS),
      ClickGuiScreen.Row.of(Category.BINDS),
      ClickGuiScreen.Row.search()
   };
   private static final float ROW0_FULL = 66.0F;
   private static final float ROW0_MINI = 88.0F;
   private static final float TITLE_FULL = 20.0F;
   private static final float TITLE_MINI = 9.0F;
   private static final float SECTION_GAP = 8.0F;
   private static final Identifier LOGO = Identifier.of("zentrix", "textures/gui/logo.png");
   private static final Identifier CHEVRON = icon("chevron");
   private static final Identifier CHECK = icon("check");
   private static final Identifier SEARCH = icon("search");
   private static final Identifier SUN = icon("sun");
   private static final Identifier MOON = icon("moon");
   private static final Identifier STAR = icon("star");
   private static final Identifier STAR_O = icon("star_o");
   private static final Identifier ALL_ICON = icon("all");
   private static final Identifier SIDEBAR_ICON = icon("sidebar");
   private static final Identifier COLLAPSE_ALL = icon("collapse_all");
   private static final Identifier SET_SLIDER = icon("set_slider");
   private static final Identifier SET_TOGGLE = icon("set_toggle");
   private static final Identifier SET_MODE = icon("set_mode");
   private static final Identifier SET_ACTION = icon("set_action");
   private static final Identifier KEY_GLYPH = icon("binds");
   private int winW;
   private int winH;
   private int wx;
   private int wy;
   private float openT;
   private float time;
   private float oyNow;
   private float frameDt = 0.016F;
   private boolean closing;
   private boolean blurBroken;
   private long lastNs = System.nanoTime();
   private float avgDt = 0.016F;
   private boolean lowFx;
   private Category selected;
   private final Spring pillTop = new Spring(0.0F, 300.0F, 24.0F);
   private final Spring pillBot = new Spring(0.0F, 230.0F, 21.0F);
   private final Anim pillA = new Anim(1.0F, 12.0F);
   private final Anim collapseA = new Anim(0.0F, 11.0F);
   private final Anim sideHov = new Anim(0.0F, 16.0F);
   private final Anim favHov = new Anim(0.0F, 16.0F);
   private final Anim foldHov = new Anim(0.0F, 16.0F);
   private final Anim searchRowHov = new Anim(0.0F, 16.0F);
   private final Anim contentA = new Anim(1.0F, 10.0F);
   private final Anim glassA = new Anim(0.0F, 6.0F);
   private final float[] rowY = new float[ROWS.length];
   private float side = 168.0F;
   private Category beforeFav;
   private final Anim[] tabSel = new Anim[Category.values().length + 1];
   private final Anim[] tabHov = new Anim[Category.values().length + 1];
   private final String[] tabCount = new String[Category.values().length + 1];
   private final int[] tabN = new int[Category.values().length + 1];
   private final Anim titleLine = new Anim(0.0F, 7.0F);
   private final Anim searchBtnHov = new Anim(0.0F, 14.0F);
   private final Anim searchMenuA = new Anim(0.0F, 13.0F);
   private final Anim themeA = new Anim(0.0F, 8.0F);
   private final Anim langFade = new Anim(1.0F, 9.0F);
   private final Anim themeHov = new Anim(0.0F, 16.0F);
   // ---- анимации эталона v10 ----
   private final Anim skeletonA = new Anim(0.0F, 9.0F);
   private final Anim countPop = new Anim(0.0F, 14.0F);
   private float rippleX;
   private float rippleY;
   private float rippleT = 1.0F;
   private float cardHoverY = 0.0F;
   private final Anim justOn = new Anim(0.0F, 12.0F);
   private final Anim justFav = new Anim(0.0F, 12.0F);
   private float edgeRun = 0.0F;
   private String lastToggled = null;
   private String lastFavName = "";
   private final Anim themeFlash = new Anim(0.0F, 6.0F);
   private final Anim langHov = new Anim(0.0F, 16.0F);
   private final Anim palHov = new Anim(0.0F, 16.0F);
   private final Anim tooltipA = new Anim(0.0F, 12.0F);
   private Module hoveredModule;
   private Module lastTooltipModule;
   private float saveIn = -1.0F;
   private int tabH = 26;
   private boolean showFoot = true;
   private boolean laid;
   private final Map<Module, ClickGuiScreen.CardView> cards = new LinkedHashMap<>();
   private final List<ClickGuiScreen.CardView> visible = new ArrayList<>();
   private final List<ClickGuiScreen.SearchHit> searchHits = new ArrayList<>();
   private int searchCursor;
   private float searchScroll;
   private float searchScrollTarget;
   private boolean searchMenuOpen;
   private Category searchFilterCat;
   private boolean dirty = true;
   private boolean searchDirty = true;
   private String countText = "";
   private float[] colY = new float[2];
   private float[] segW = new float[8];
   private final TextField searchF = new TextField(28, TextField.ANY, false);
   private TextField focus;
   private Module bindingModule;
   private final Pages pages = new Pages(this);
   private ClickGuiScreen.CardView curCard;
   private float scroll;
   private float scrollTarget;
   private float contentH;
   private float barA;
   private float searchStamp = -10.0F;
   private ClickGuiScreen.Hit[] pool = new ClickGuiScreen.Hit[128];
   private int hitN;
   private ClickGuiScreen.Drag activeDrag;
   private Setting draggedSetting;
   private double mxL;
   private double myL;
   private boolean inContent;
   private float vx;
   private float vy;
   private float vw;
   private float vh;
   private Dust dust;
   private final Screen parent;

   private static Identifier icon(String name) {
      return Identifier.of("zentrix", "textures/gui/icons/" + name + ".png");
   }

   public ClickGuiScreen() {
      this(null);
   }

   public ClickGuiScreen(Screen parent) {
      super(Text.literal("zentrix dlc"));
      this.parent = parent;
      Draw.setScale(Modules.hudScale());
      this.selected = UiState.category;

      for (int i = 0; i < this.tabSel.length; i++) {
         this.tabSel[i] = new Anim(0.0F, 14.0F);
         this.tabHov[i] = new Anim(0.0F, 18.0F);
         int n = this.countFor(i == 0 ? null : CATS[i - 1]);
         this.tabN[i] = n;
         this.tabCount[i] = Integer.toString(n);
      }

      this.searchF.onChange = this::onQueryChanged;
      this.tabSel[this.selectedIndex()].snap(1.0F);
      this.collapseA.snap(UiState.sideCollapsed ? 1.0F : 0.0F);
      this.themeA.snap(UiState.light ? 1.0F : 0.0F);
      this.titleLine.set(1.0F);

      for (Module m : Modules.ALL) {
         this.cards.put(m, new ClickGuiScreen.CardView(m));
      }
   }

   private int countFor(Category c) {
      if (c == null) {
         return Modules.ALL.size();
      }

      return switch (c.kind) {
         case FAVORITES -> UiState.favCount();
         case PAGE -> this.pages.count(c);
         case MODULES -> {
            int n = 0;

            for (Module m : Modules.ALL) {
               if (m.category == c) {
                  n++;
               }
            }

            yield n;
         }
      };
   }

   protected void init() {
      this.relayout();
      this.updateSideLayout();
      if (!this.laid) {
         this.laid = true;
         int sr = this.selectedRow();
         if (sr >= 0) {
            this.pillTop.snap(this.rowY[sr]);
            this.pillBot.snap(this.rowY[sr] + this.tabH);
         }

         this.pillA.snap(sr >= 0 ? 1.0F : 0.0F);
      }

      this.lastNs = System.nanoTime();
   }

   private void relayout() {
      this.winW = (int)Math.min(1104.0F, (this.width - 16) / Draw.S);
      this.winH = (int)Math.min(510.0F, (this.height - 16) / Draw.S);
      this.wx = Math.round((this.width - this.winW * Draw.S) / 2.0F);
      this.wy = Math.round((this.height - this.winH * Draw.S) / 2.0F);
      int items = 0;
      int titles = 0;
      int foot = 34;

      for (ClickGuiScreen.Row r : ROWS) {
         if (r.isTitle()) {
            titles++;
         } else {
            items++;
         }
      }

      int gaps = Math.max(0, titles - 1);
      int avail = (int)(this.winH - 66.0F - 8.0F - titles * 20.0F - gaps * 8.0F);
      this.showFoot = avail - items * 18 >= foot;
      int usable = this.showFoot ? avail - foot : avail;
      this.tabH = items > 0 ? (int) Ease.clamp((float) usable / items - 2.0F, 16.0F, 26.0F) : 20;
      this.dust = new Dust(16, 7L, this.winW, this.winH);
   }

   public boolean shouldPause() {
      return false;
   }

   public void removed() {
      Config.save();
   }

   private int selectedIndex() {
      return this.selected == null ? 0 : this.selected.ordinal() + 1;
   }

   private void beginClose() {
      this.closing = true;
      this.searchMenuOpen = false;
      this.focus = null;
      this.bindingModule = null;
   }

   private int selectedRow() {
      for (int i = 0; i < ROWS.length; i++) {
         ClickGuiScreen.Row r = ROWS[i];
         if (!r.isTitle() && !r.openSearch && (r.all() ? this.selected == null : r.cat() == this.selected)) {
            return i;
         }
      }

      return -1;
   }

   private static int tabIndex(ClickGuiScreen.Row r) {
      return r.all() ? 0 : r.cat().ordinal() + 1;
   }

   private void updateSideLayout() {
      float ce = Ease.inOutCubic(this.collapseA.get());
      this.side = Ease.lerp(168.0F, 58.0F, ce);
      float y = Ease.lerp(66.0F, 88.0F, ce);

      for (int i = 0; i < ROWS.length; i++) {
         if (i > 0 && ROWS[i].isTitle()) {
            y += Ease.lerp(8.0F, 4.0F, ce);
         }

         this.rowY[i] = y;
         y += ROWS[i].isTitle() ? Ease.lerp(20.0F, 9.0F, ce) : this.tabH + 2.0F;
      }
   }

   private void toggleSidebar() {
      UiState.sideCollapsed = !UiState.sideCollapsed;
      this.touch();
   }

   private void toggleFavTab() {
      this.selectTab(this.selected == Category.FAVORITES ? this.beforeFav : Category.FAVORITES);
   }

   private void toggleCollapseAll() {
      List<Module> scope = new ArrayList<>();

      for (ClickGuiScreen.CardView cv : this.visible) {
         scope.add(cv.m);
      }

      if (scope.isEmpty()) {
         scope.addAll(Modules.ALL);
      }

      boolean openNow = !UiState.anyOpen(scope);
      UiState.setAllOpen(scope, openNow);

      for (Module m : scope) {
         ClickGuiScreen.CardView cv = this.cards.get(m);
         if (cv != null && !m.settings.isEmpty()) {
            cv.expand.set(openNow ? 1.0F : 0.0F);
         }
      }

      this.touch();
   }

   private void openSearchMenu() {
      this.searchMenuOpen = true;
      this.focus = this.searchF;
      this.bindingModule = null;
      this.searchScroll = this.searchScrollTarget = 0.0F;
      this.searchDirty = true;
   }

   private void closeSearchMenu() {
      this.searchMenuOpen = false;
      if (this.focus == this.searchF) {
         this.focus = null;
      }
   }

   private void selectTab(Category c) {
      if (c != this.selected) {
         if (c == Category.FAVORITES) {
            this.beforeFav = this.selected;
         }

         int from = this.selectedRow();
         this.selected = c;
         int to = this.selectedRow();
         if (to >= 0) {
            boolean down = from < 0 || this.rowY[to] > this.pillTop.get();
            this.pillBot.tune(down ? 360.0F : 190.0F, down ? 25.0F : 18.0F);
            this.pillTop.tune(down ? 190.0F : 360.0F, down ? 18.0F : 25.0F);
         }

         this.contentA.snap(0.0F);
         this.contentA.set(1.0F);
         // скелетон-блик по области контента, как в макете
         this.skeletonA.snap(1.0F);
         this.skeletonA.set(0.0F);
         UiState.category = c;
         this.focus = null;
         this.bindingModule = null;
         this.pages.entered(c);
         this.touch();
         this.scroll = this.scrollTarget = 0.0F;
         this.titleLine.snap(0.0F);
         this.titleLine.set(1.0F);
         this.dirty = true;
         this.restartIntro();
      }
   }

   private void toggleLang() {
      I18n.set(I18n.ru() ? I18n.Lang.EN : I18n.Lang.RU);
      this.langFade.snap(0.0F);
      this.langFade.set(1.0F);
      this.dirty = true;
      this.searchDirty = true;
      this.touch();
   }

   private void toggleTheme() {
      UiState.light = !UiState.light;
      this.themeFlash.snap(1.0F);
      this.themeA.set(UiState.light ? 1.0F : 0.0F);
      this.touch();
   }

   void touch() {
      this.saveIn = 0.6F;
   }

   void focus(TextField f) {
      this.focus = f;
      this.bindingModule = null;
   }

   boolean focused(TextField f) {
      return this.focus == f;
   }

   float timeNow() {
      return this.time;
   }

   void startBinding(Module m) {
      this.focus = null;
      this.bindingModule = this.bindingModule == m ? null : m;
   }

   void stopBinding() {
      this.bindingModule = null;
   }

   boolean isBinding(Module m) {
      return this.bindingModule == m;
   }

   private int getPing() {
      if (this.client != null && this.client.getNetworkHandler() != null && this.client.player != null) {
         PlayerListEntry e = this.client.getNetworkHandler().getPlayerListEntry(this.client.player.getUuid());
         return e != null ? Math.max(0, e.getLatency()) : 0;
      } else {
         return 0;
      }
   }

   Geo.Pos playerPos() {
      if (this.client != null && this.client.player != null && this.client.world != null) {
         ClientPlayerEntity p = this.client.player;
         return new Geo.Pos(p.getX(), p.getY(), p.getZ(), p.getYaw(), this.client.world.getRegistryKey().getValue().toString());
      } else {
         return null;
      }
   }

   void onConfigLoaded() {
      this.applyScale();
      this.dirty = true;
      this.searchDirty = true;
      this.touch();
   }

   private void toggleFav(ClickGuiScreen.CardView v) {
      UiState.setFav(v.m, !UiState.isFav(v.m));
      this.lastFavName = v.m.name;
      this.justFav.snap(1.0F);
      if (this.selected == Category.FAVORITES) {
         this.dirty = true;
      }

      this.touch();
   }

   private static void markDrop(ClickGuiScreen.CardView c) {
      if (c != null) {
         c.dropT = 0.8F;
         c.hDirty = true;
      }
   }

   private void toggleOpen(ClickGuiScreen.CardView v) {
      boolean open = v.expand.target() <= 0.5F;
      v.expand.set(open ? 1.0F : 0.0F);
      UiState.setOpen(v.m, open);
      this.touch();
   }

   private void applyScale() {
      if (Draw.setScale(Modules.hudScale())) {
         this.relayout();
      }
   }

   private void restartIntro() {
      for (ClickGuiScreen.CardView v : this.cards.values()) {
         v.introT = 0.0F;
         v.placed = false;
      }
   }

   private void rebuildVisible() {
      this.visible.clear();
      this.dirty = false;
      if (this.selected != null && this.selected.isPage()) {
         this.countText = "";
      } else {
         for (Module m : Modules.ALL) {
            if (this.selected == Category.FAVORITES ? UiState.isFav(m) : this.selected == null || m.category == this.selected) {
               this.visible.add(this.cards.get(m));
            }
         }

         this.countText = I18n.modules(this.visible.size());
      }
   }

   /** Нижний регистр с кэшем: имена модулей и настроек не меняются, строки не пересоздаём. */
   private String lower(String v) {
      if (v == null) {
         return "";
      }

      String hit = LOWER_CACHE.get(v);
      if (hit == null) {
         hit = v.toLowerCase(Locale.ROOT);
         if (LOWER_CACHE.size() > 512) {
            LOWER_CACHE.clear();
         }

         LOWER_CACHE.put(v, hit);
      }

      return hit;
   }

   private void rebuildSearchHits() {
      this.searchHits.clear();
      this.searchDirty = false;
      String q = this.searchF.text().trim().toLowerCase(Locale.ROOT);
      float now = this.time;

      for (Module m : Modules.ALL) {
         if (this.searchFilterCat == null || m.category == this.searchFilterCat) {
            if (q.isEmpty()) {
               this.searchHits.add(new ClickGuiScreen.SearchHit(m, null));
            } else {
               // fff: ищем по подстроке там, где она уже приведена к нижнему регистру.
               // Раньше toLowerCase вызывался для каждого модуля и каждой настройки на
               // каждое нажатие клавиши — на 78 модулях это заметный лаг ввода.
               boolean direct = this.lower(m.name).contains(q)
                  || this.lower(m.category.label).contains(q)
                  || I18n.t(m.category.label).toLowerCase(Locale.ROOT).contains(q);
               String matchedSetting = null;

               for (Setting st : m.settings) {
                  if (this.lower(st.name).contains(q) || I18n.t(st.name).toLowerCase(Locale.ROOT).contains(q)) {
                     matchedSetting = I18n.t(st.name);
                     break;
                  }
               }

               if (direct || matchedSetting != null) {
                  this.searchHits.add(new ClickGuiScreen.SearchHit(m, direct ? null : matchedSetting));
               }
            }
         }
      }

      // результат := момент сборки; из него считается «подлёт» строк, так что ввод
      // и фильтрация выглядят одним движением, а не подменой готового списка
      this.searchStamp = now;

      if (this.searchHits.isEmpty()) {
         this.searchCursor = 0;
      } else {
         this.searchCursor = Math.max(0, Math.min(this.searchCursor, this.searchHits.size() - 1));
      }
   }

   private void jumpToModule(Module m) {
      this.closeSearchMenu();
      this.searchF.clear();
      if (this.selected != null && (this.selected != m.category || this.selected.isPage())) {
         this.selectTab(m.category);
      }

      ClickGuiScreen.CardView cv = this.cards.get(m);
      if (cv != null) {
         if (!m.settings.isEmpty()) {
            cv.expand.set(1.0F);
            UiState.setOpen(m, true);
         }

         cv.highlightFlash = 1.0F;
      }

      this.dirty = true;
      this.searchDirty = true;
      this.touch();
   }

   public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      float dt = Math.min(0.05F, (float)(now - this.lastNs) / 1.0E9F);
      this.lastNs = now;
      this.frameDt = dt;
      this.time += dt;
      this.openT = Ease.clamp(this.openT + (this.closing ? -dt / 0.22F : dt / 0.3F), 0.0F, 1.0F);
      if (this.closing && this.openT <= 0.0F) {
         this.client.setScreen(this.parent);
      } else {
         if (this.time > 0.7F) {
            this.avgDt = this.avgDt + (dt - this.avgDt) * 0.06F;
            if (!this.lowFx && this.avgDt > 0.027F) {
               this.lowFx = true;
            } else if (this.lowFx && this.avgDt < 0.019F) {
               this.lowFx = false;
            }
         }

         this.step(dt);
         Theme.update(this.themeA.get());
         if (this.dirty) {
            this.rebuildVisible();
         }

         if (this.searchDirty) {
            this.rebuildSearchHits();
         }

         float e = Ease.outCubic(this.openT);
         if (Modules.blurOn() && !this.blurBroken && !this.lowFx && this.openT > 0.04F) {
            try {
               ctx.applyBlur();
            } catch (RuntimeException ex) {
               this.blurBroken = true;
            }
         }

         ctx.fill(0, 0, this.width, this.height, Colors.scaleAlpha(Theme.DIM, e * (this.lowFx ? 1.25F : Ease.lerp(1.0F, 0.62F, this.glassA.get()))));
         Draw.setScale(Modules.hudScale());
         Draw.begin(ctx, this.textRenderer);
         Draw.lowFx(this.lowFx);
         FontAtlas.ready();
         this.oyNow = this.wy + (1.0F - e) * 20.0F;
         Draw.origin(this.wx, this.oyNow);
         float prev = Draw.alpha(e);
         this.mxL = (mouseX - this.wx) / Draw.S;
         this.myL = (mouseY - this.oyNow) / Draw.S;
         this.hitN = 0;
         this.inContent = false;

         try {
            this.drawWindow();
         } catch (Throwable t) {
            // Never leave the GUI completely invisible: log once and draw a fallback panel.
            if (!loggedRenderError) {
               loggedRenderError = true;
               LOGGER.error("ClickGUI render failed", t);
            }

            Draw.fill(0.0F, 0.0F, this.winW, this.winH, -10565665);
            Draw.text("zentrix", 20.0F, 20.0F, -1, true);
         }

         Draw.restore(prev);
      }
   }

   private void step(float dt) {
      this.collapseA.set(UiState.sideCollapsed ? 1.0F : 0.0F);
      this.collapseA.step(dt);
      this.updateSideLayout();
      int sr = this.selectedRow();
      if (sr >= 0) {
         this.pillTop.to(this.rowY[sr]);
         this.pillBot.to(this.rowY[sr] + this.tabH);
      }

      this.pillTop.step(dt);
      this.pillBot.step(dt);
      this.pillA.set(sr >= 0 ? 1.0F : 0.0F);
      this.pillA.step(dt);
      this.sideHov.step(dt);
      this.favHov.step(dt);
      this.foldHov.step(dt);
      this.searchRowHov.step(dt);
      this.contentA.step(dt);
      this.glassA.set(Modules.blurOn() && !this.blurBroken && !this.lowFx ? 1.0F : 0.0F);
      this.glassA.step(dt);

      for (int i = 0; i < this.tabSel.length; i++) {
         this.tabSel[i].set(i == this.selectedIndex() ? 1.0F : 0.0F);
         this.tabSel[i].step(dt);
         this.tabHov[i].step(dt);
      }

      this.titleLine.step(dt);
      this.searchBtnHov.step(dt);
      this.searchMenuA.set(this.searchMenuOpen ? 1.0F : 0.0F);
      this.searchMenuA.step(dt);
      this.themeA.step(dt);
      this.langFade.step(dt);
      this.themeHov.step(dt);
      this.palHov.step(dt);
      this.tooltipA.step(dt);
      this.langHov.step(dt);
      if (!this.lowFx) {
         this.dust.step(dt, this.time, this.winW, this.winH);
      }

      for (ClickGuiScreen.CardView v : this.cards.values()) {
         v.step(dt);
      }

      this.scroll = this.scroll + (this.scrollTarget - this.scroll) * (1.0F - (float)Math.exp(-14.0F * dt));
      this.searchScroll = this.searchScroll + (this.searchScrollTarget - this.searchScroll) * (1.0F - (float)Math.exp(-14.0F * dt));
      if (this.barA > 0.0F) {
         this.barA = Math.max(0.0F, this.barA - dt * 1.4F);
      }

      this.skeletonA.step(dt);
      this.countPop.step(dt);
      this.justOn.step(dt);
      this.justFav.step(dt);
      this.themeFlash.step(dt);
      if (this.justOn.get() < 0.001F) {
         this.lastToggled = null;
      }

      if (this.edgeRun > 0.0F) {
         this.edgeRun = Math.max(0.0F, this.edgeRun - dt * 0.72F);
      }

      if (this.rippleT < 1.0F) {
         this.rippleT = Math.min(1.0F, this.rippleT + dt * 2.2F);
      }

      if (this.saveIn >= 0.0F) {
         this.saveIn -= dt;
         if (this.saveIn < 0.0F) {
            Config.save();
            this.saveIn = -1.0F;
         }
      }

      for (int i = 1; i < this.tabN.length; i++) {
         if (CATS[i - 1].kind != Category.Kind.MODULES) {
            int n = this.countFor(CATS[i - 1]);
            if (n != this.tabN[i]) {
               this.tabN[i] = n;
               this.tabCount[i] = Integer.toString(n);
            }
         }
      }
   }

   private void drawWindow() {
      float gs = UiState.light ? 0.55F : 1.0F;

      // одна мягкая тень под окном вместо двух «жёстких» рамок
      if (!this.lowFx) {
         Fx.shadow(0.0F, 0.0F, this.winW, this.winH, Theme.R_LG, 0xFF000000, 170);
      } else {
         Draw.rrect(-2.0F, 3.0F, this.winW + 4.0F, this.winH + 4.0F, Theme.R_LG, Theme.SHADOW);
      }

      float g = this.glassA.get();
      int bodyCol = Colors.scaleAlpha(Theme.BODY, Ease.lerp(1.0F, 0.9F, g));
      Theme.box(0.0F, 0.0F, this.winW, this.winH, Theme.R_LG, 1.4F, Colors.lerp(Theme.CARD_BORDER, -1, 0.06F), bodyCol);
      // стеклянная кромка: почти белая линия по верху, гаснущая к углам
      Fx.topEdge(0.0F, 1.0F, this.winW, -1, this.lowFx ? 14 : 30);
      if (!this.lowFx) {
         // угловое затенение: углы темнее центра, окно «садится» в фон
         Draw.clip(2.0F, 2.0F, this.winW - 4.0F, this.winH - 4.0F);
         Fx.vignette(2.0F, 2.0F, this.winW - 4.0F, this.winH - 4.0F, 26);
         // редкий пробегающий блик раз в ~6.5 с: одно движение, а оживляет всю панель
         float sweep = (this.time % 6.5F) / 6.5F;
         if (sweep < 0.22F) {
            float sp = Ease.inOutQuint(sweep / 0.22F);
            Fx.sheen(2.0F, 2.0F, this.winW - 4.0F, this.winH * 0.55F, sp, Math.round(10.0F * Ease.pulse(sweep / 0.22F)));
         }

         Draw.unclip();
      }
      Draw.clip(1.6F, 1.6F, this.side - 1.6F, this.winH - 3.2F);
      Draw.rrect(1.6F, 1.6F, this.side + 12.0F, this.winH - 3.2F, 5.0F, Colors.scaleAlpha(Theme.SIDEBAR, Ease.lerp(1.0F, 0.92F, g)));
      Draw.unclip();
      Draw.fill(this.side, 1.6F, 1.5F, this.winH - 3.2F, Theme.CARD_BORDER);
      Draw.hGrad(24.0F, 1.5F, this.winW - 48.0F, 1.0F, Colors.withAlpha(Theme.ACCENT_B, 0), Colors.withAlpha(Theme.ACCENT_A, UiState.light ? 90 : 78));
      Draw.hGrad(24.0F, 1.5F, this.winW - 48.0F, 1.0F, Colors.withAlpha(Theme.ACCENT_A, 78), Colors.withAlpha(Theme.ACCENT_B, 0));
      if (!this.lowFx) {
         // «aurora»: три больших мягких пятна, медленно дрейфуют по окну
         Draw.clip(6.0F, 6.0F, this.winW - 12, this.winH - 12);
         float t1 = (float)(this.time * 0.045);
         float ax1 = this.winW * 0.22F + (float)Math.sin(t1) * 26.0F;
         float ay1 = this.winH * 0.10F + (float)Math.cos(t1 * 0.8) * 18.0F;
         Draw.circle(ax1, ay1, 96.0F, Colors.withAlpha(-1, 8));
         Draw.circle(ax1, ay1, 62.0F, Colors.withAlpha(-1, 7));
         float ax2 = this.winW * 0.86F + (float)Math.cos(t1 * 0.7) * 22.0F;
         float ay2 = this.winH * 0.72F + (float)Math.sin(t1 * 1.1) * 20.0F;
         Draw.circle(ax2, ay2, 84.0F, Colors.withAlpha(-1, 5));

         // сетка-точки по контенту: шаг 24 px и только в основной области.
         // На 1104x510 это ~700 прямоугольников вместо ~2000 — и «пыль» на экране не читается.
         for (float gy = this.vy + 8.0F; gy < this.winH - 8.0F; gy += 24.0F) {
            for (float gx = this.side + 16.0F; gx < this.winW - 14.0F; gx += 24.0F) {
               Draw.fill(gx, gy, 1.0F, 1.0F, Colors.withAlpha(-1, 7));
            }
         }

         // затравка зерна: 18 точек, это уже фактура, а не «шум ради шума»
         for (int i = 0; i < this.dust.n; i++) {
            Draw.fill(
               this.dust.x(i),
               this.dust.y(i),
               this.dust.size(i),
               this.dust.size(i),
               Colors.scaleAlpha(Colors.lerp(Theme.ACCENT_A, Theme.ACCENT_B, this.dust.x(i) / this.winW), 0.3F * this.dust.alpha(i, this.winH))
            );
         }

         Draw.unclip();
      }

      // вспышка при смене темы: мягкая волна по окну (.flash)
      float tf = this.themeFlash.get();
      if (tf > 0.01F) {
         Draw.clip(1.6F, 1.6F, this.winW - 3.2F, this.winH - 3.2F);
         Draw.fill(1.6F, 1.6F, this.winW - 3.2F, this.winH - 3.2F,
            Colors.withAlpha(UiState.light ? -15724268 : -1, Math.round(26.0F * tf)));
         Draw.unclip();
      }

      float prev = Draw.alpha(0.3F + 0.7F * Ease.outExpo(this.langFade.get()));
      this.drawSidebar();
      this.drawHeader();
      this.hoveredModule = null;
      float cp = Draw.alpha(Ease.outExpo(this.contentA.get()));
      this.drawContent();
      this.drawModuleTooltip();
      Draw.restore(cp);
      this.drawSearchMenu();
      Draw.restore(prev);
   }

   private void drawModuleTooltip() {
      if (!this.searchMenuOpen && this.hoveredModule != null && !this.hoveredModule.description().isEmpty()) {
         this.lastTooltipModule = this.hoveredModule;
         this.tooltipA.set(1.0F);
      } else {
         this.tooltipA.set(0.0F);
      }

      float a = Ease.outExpo(this.tooltipA.get());
      if (!(a < 0.02F) && this.lastTooltipModule != null) {
         String desc = I18n.t(this.lastTooltipModule.description());
         if (!desc.isEmpty()) {
            float prevA = Draw.alpha(a);
            float maxW = Math.max(180.0F, this.vw - 28.0F);
            String name = this.lastTooltipModule.name;
            float nw = Draw.width(name, true);
            String fittedDesc = Draw.fit(desc, maxW - nw - 34.0F, false);
            float dw = Draw.width(fittedDesc, false);
            float bw = Math.min(maxW, nw + dw + 30.0F);
            float bh = 22.0F;
            float bx = this.vx + (this.vw - bw) * 0.5F;
            // мягкое парение тултипа (tipFloat)
            float float2 = (float)Math.sin(this.time * 1.85F) * 1.5F;
            float by = this.winH - bh - 10.0F + (1.0F - a) * 8.0F + float2;
            if (!this.lowFx) {
               Fx.shadow(bx, by, bw, bh, Theme.R_SM, 0xFF000000, Math.round(110.0F * a));
            }

            Theme.box(bx, by, bw, bh, Theme.R_SM, 1.1F, Colors.withAlpha(Theme.ACCENT_A, Math.round(150.0F * a)), Colors.withAlpha(Theme.PANEL, 242));
            if (!this.lowFx) {
               Fx.topEdge(bx, by, bw, -1, Math.round(40.0F * a));
            }
            // бегущий блик по тултипу (tipSheen)
            float sheen = (this.time * 0.5F) % 1.0F;
            Draw.clip(bx + 1.0F, by + 1.0F, bw - 2.0F, bh - 2.0F);
            Draw.hGrad(bx - bw + bw * 2.0F * sheen, by, bw * 0.5F, bh,
               Colors.withAlpha(-1, 0), Colors.withAlpha(-1, Math.round(22.0F * a)));
            Draw.unclip();
            // пульсирующая точка (dotPulse)
            float dp = 0.5F + 0.5F * (float)Math.sin(this.time * 3.6F);
            float ty = by + (bh - 9.0F) * 0.5F;
            Draw.circle(bx + 10.0F, by + bh * 0.5F, 2.3F + 0.9F * (1.0F - dp), Colors.withAlpha(-1, Math.round(255.0F * dp)));
            Draw.circle(bx + 10.0F, by + bh * 0.5F, 2.3F, Theme.ACCENT_A);
            Draw.text(name, bx + 17.0F, ty, Theme.ACCENT_A, true);
            Draw.text(fittedDesc, bx + 23.0F + nw, ty, Theme.TEXT_DIM, false);
            Draw.restore(prevA);
         }
      }
   }

   private void drawSidebar() {
      float ce = Ease.inOutCubic(this.collapseA.get());
      float lblA = Ease.clamp(1.0F - ce * 1.8F, 0.0F, 1.0F);
      float gs = UiState.light ? 0.6F : 1.0F;
      float lcx = Ease.lerp(30.0F, 29.0F, ce);
      float lcy = 29.0F;
      if (!this.lowFx) {
         Draw.circle(lcx, lcy, 21.0F, Colors.withAlpha(Theme.GLOW, Math.round(7.0F * gs)));
         Draw.circle(lcx, lcy, 14.0F, Colors.withAlpha(Theme.GLOW, Math.round(9.0F * gs)));
      }

      Draw.icon(LOGO, lcx - 15.0F, 14.0F, 30.0F, 256, Theme.LOGO);
      float lp = Draw.alpha(lblA);
      Draw.text("zentrix", 56.0F, 14.0F, Theme.TEXT, true);
      float pw = Draw.width("dlc", true) + 10.0F;
      Theme.box(56.0F, 29.0F, pw, 13.0F, Theme.R_XS, 1.0F, Theme.CARD_BORDER, Theme.TRACK);
      Draw.textCentered("dlc", 56.0F + pw / 2.0F, 31.0F, Theme.TEXT_DIM, true);
      Draw.restore(lp);
      float bs = 22.0F;
      float bx = Ease.lerp(this.side - 14.0F - bs, (this.side - bs) / 2.0F, ce);
      float by = Ease.lerp(18.0F, 52.0F, ce);
      this.sideHov.set(!this.searchMenuOpen && this.hover(bx, by, bs, bs) ? 1.0F : 0.0F);
      float sh = this.sideHov.get();
      Theme.box(bx, by, bs, bs, Theme.R_SM, 1.2F, Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, sh * 0.7F), Colors.lerp(Theme.TRACK, Theme.CARD_HOVER, sh));
      if (!this.lowFx) {
         Fx.topEdge(bx, by, bs, -1, Math.round(16.0F + 30.0F * sh));
      }
      Draw.icon(SIDEBAR_ICON, bx + (bs - 12.0F) / 2.0F, by + (bs - 12.0F) / 2.0F, 12.0F, 64, Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.4F + sh * 0.6F));
      if (!this.searchMenuOpen) {
         this.reg(bx, by, bs, bs, (btn, px, py) -> this.toggleSidebar(), null);
      }

      float pa = this.pillA.get();
      if (pa > 0.01F) {
         float top = this.pillTop.get();
         float ph = Math.max(12.0F, this.pillBot.get() - top);
         float pp = Draw.alpha(pa);
         if (!this.lowFx) {
            Fx.glow(8.0F, top, this.side - 16.0F, ph, Theme.R_SM, -1, 22);
         }

         Draw.rrect(8.0F, top, this.side - 16.0F, ph, Theme.R_SM, Theme.PILL);
         if (!this.lowFx) {
            // «дыхание» активного пункта: яркость края ходит на 8% — видно, что GUI живой
            float br = 0.5F + 0.5F * (float)Math.sin(this.time * 1.6F);
            Fx.topEdge(8.0F, top, this.side - 16.0F, -1, Math.round(26.0F + 16.0F * br));
         }
         if (!this.lowFx) {
            Fx.topEdge(8.0F, top, this.side - 16.0F, -1, 34);
         }
         // бегущий блик по пилюле (pillSweep, раз в ~4.6 s)
         float sweep = (this.time * 0.22F) % 1.0F;
         if (sweep > 0.72F) {
            float k2 = (sweep - 0.72F) / 0.28F;
            float sw2 = (this.side - 16.0F) * 0.45F;
            Draw.clip(8.0F, top, this.side - 16.0F, ph);
            Draw.hGrad(8.0F + (this.side - 16.0F) * k2 - sw2 * 0.5F, top, sw2, ph,
               Colors.withAlpha(-1, 0), Colors.withAlpha(-1, Math.round(28.0F * (1.0F - k2))));
            Draw.unclip();
         }
         Draw.restore(pp);
      }

      float rowW = this.side - 16.0F;

      for (int i = 0; i < ROWS.length; i++) {
         ClickGuiScreen.Row row = ROWS[i];
         float y = this.rowY[i];
         if (row.isTitle()) {
            if (lblA > 0.01F) {
               float tp = Draw.alpha(lblA);
               Draw.text(I18n.t(row.title()), 18.0F, y + 4.0F, Theme.TEXT_FAINT, false);
               Draw.restore(tp);
            }
         } else if (row.openSearch) {
            this.searchRowHov.set(!this.searchMenuOpen && this.hover(8.0F, y, rowW, this.tabH) ? 1.0F : 0.0F);
            float hvS = this.searchRowHov.get();
            if (hvS > 0.01F) {
               Draw.rrect(8.0F, y, rowW, this.tabH, Theme.R_SM, Colors.scaleAlpha(Theme.HOVER_TINT, hvS * 1.4F));
               if (!this.lowFx) {
                  Fx.topEdge(8.0F, y, rowW, -1, Math.round(14.0F * hvS));
               }
            }

            int tintS = Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, hvS * 0.7F);
            Draw.icon(SEARCH, 21.0F, y + (this.tabH - 13.5F) / 2.0F, 13.5F, 64, tintS);
            if (lblA > 0.01F) {
               float rp = Draw.alpha(lblA);
               Draw.text(Draw.fit(I18n.t("Search"), this.side - 74.0F, false), 42.0F, y + (this.tabH - 9.0F) / 2.0F, tintS, false);
               Draw.restore(rp);
            }

            if (!this.searchMenuOpen) {
               this.reg(8.0F, y, rowW, this.tabH, (btn, px, py) -> this.openSearchMenu(), null);
            }
         } else {
            Category cat = row.cat();
            int idx = tabIndex(row);
            this.tabHov[idx].set(!this.searchMenuOpen && this.hover(8.0F, y, rowW, this.tabH) ? 1.0F : 0.0F);
            float sel = this.tabSel[idx].get();
            float hv = this.tabHov[idx].get();
            if (hv > 0.01F) {
               Draw.rrect(8.0F, y, rowW, this.tabH, Theme.R_SM, Colors.scaleAlpha(Theme.HOVER_TINT, hv * (1.0F - sel) * 1.4F));
               if (!this.lowFx) {
                  Fx.topEdge(8.0F, y, rowW, -1, Math.round(14.0F * hv));
               }
            }

            // ореол вокруг иконки при наведении (.row::before)
            if (hv > 0.02F) {
               Draw.circle(28.0F, y + this.tabH * 0.5F, 15.0F * (0.6F + hv * 0.4F), Colors.withAlpha(-1, Math.round(30.0F * hv)));
            }

            int tint = Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, hv * 0.7F);
            tint = Colors.lerp(tint, Theme.ON_PILL, sel);
            Identifier ic = row.all() ? ALL_ICON : icon(cat.icon);
            float breathe = 1.0F + 0.06F * (0.5F + 0.5F * (float)Math.sin(this.time * 1.9F)) * sel;
            float isz = (13.5F + sel * 0.8F) * breathe;
            Draw.icon(ic, 21.0F + (14.0F - isz) / 2.0F, y + (this.tabH - isz) / 2.0F, isz, 64, Colors.lerp(tint, Theme.accent(0.25F), sel * 0.35F));
            if (lblA > 0.01F) {
               float rp = Draw.alpha(lblA);
               boolean badge = row.all();
               String n = badge ? this.tabCount[idx] : "";
               float bw = badge ? Draw.widthTabular(n, false) + 10.0F : 0.0F;
               String label = Draw.fit(row.all() ? I18n.t("All") : I18n.t(cat.label), this.side - 16.0F - bw - 8.0F - 42.0F, sel > 0.5F);
               Draw.textBold(label, 42.0F + sel * 1.2F, y + (this.tabH - 9.0F) / 2.0F, sel > 0.5F ? -1 : tint, sel > 0.5F);
               if (badge) {
                  float bdgY = y + (this.tabH - 14) / 2.0F;
                  Draw.rrect(this.side - 16.0F - bw, bdgY, bw, 14.0F, Theme.R_XS, Colors.lerp(Theme.TRACK, Theme.BADGE_SEL, sel));
                  if (!this.lowFx && sel > 0.05F) {
                     Fx.topEdge(this.side - 16.0F - bw, bdgY, bw, -1, Math.round(30.0F * sel));
                  }
                  Draw.textTabular(
                     n,
                     this.side - 16.0F - bw + (bw - Draw.widthTabular(n, false)) * 0.5F,
                     y + (this.tabH - 14) / 2.0F + 2.5F,
                     Colors.lerp(Theme.TEXT_FAINT, Theme.ON_PILL, sel),
                     false
                  );
               }

               Draw.restore(rp);
            }

            // всплывающая подпись справа при свёрнутом сайдбаре (rowtag)
            if (ce > 0.55F && hv > 0.02F) {
               String tag = row.all() ? I18n.t("All") : I18n.t(cat.label);
               float tw2 = Draw.width(tag, true) + 20.0F;
               float tx2 = this.side + 8.0F + (1.0F - hv) * 6.0F;
               float ty2 = y + this.tabH * 0.5F - 9.0F;
               if (!this.lowFx) {
                  Fx.shadow(tx2, ty2, tw2, 18.0F, Theme.R_SM, 0xFF000000, Math.round(90.0F * hv));
               }

               Theme.box(tx2, ty2, tw2, 18.0F, Theme.R_SM, 1.0F, Colors.withAlpha(-1, Math.round(40.0F * hv)), Colors.withAlpha(Theme.PANEL, Math.round(240.0F * hv)));
               if (!this.lowFx) {
                  Fx.topEdge(tx2, ty2, tw2, -1, Math.round(34.0F * hv));
               }
               Draw.fill(tx2 - 3.5F, ty2 + 6.5F, 5.0F, 5.0F, Colors.withAlpha(Theme.PANEL, Math.round(240.0F * hv)));
               Draw.text(tag, tx2 + 10.0F, ty2 + 4.5F, Colors.withAlpha(-1, Math.round(235.0F * hv)), true);
            }

            if (!this.searchMenuOpen) {
               this.reg(8.0F, y, rowW, this.tabH, (btn, px, py) -> this.selectTab(cat), null);
            }
         }
      }

      // счётчик как в эталоне: «включено N из M» над футером
      if (lblA > 0.01F) {
         float statY = this.winH - (this.showFoot ? 46.0F : 20.0F);
         String stat = I18n.t("enabled") + " " + Modules.enabledCount() + " " + I18n.t("of") + " " + Modules.ALL.size();
         float sp2 = Draw.alpha(lblA);
         Draw.text(Draw.fit(stat, this.side - 26.0F, false), 14.0F, statY, Theme.TEXT_FAINT, false);
         // тонкая линия над счётчиком: отделяет футер от списка без «коробки»
         Draw.hGrad(14.0F, statY - 8.0F, this.side - 28.0F, 1.0F, Colors.withAlpha(Theme.LINE, 0), Colors.withAlpha(Theme.LINE, 255));
         Draw.restore(sp2);
      }

      if (this.showFoot) {
         float fy = this.winH - 28;
         float dx = Ease.lerp(26.0F, this.side / 2.0F, ce);
         String user = Account.user();
         String letter = user.isEmpty() ? "?" : user.substring(0, 1).toUpperCase(Locale.ROOT);
         // аватар: пульсирующее кольцо + вращающийся сектор (avaPulse / avaSpin)
         float avaP = 0.5F + 0.5F * (float)Math.sin(this.time * 1.75F);
         Draw.circle(dx, fy + 5.0F, 9.0F, Theme.CHIP);
         Draw.circle(dx, fy + 5.0F, 10.0F + 2.0F * avaP, Colors.withAlpha(-1, Math.round(16.0F + 14.0F * avaP)));
         Draw.circle(dx, fy + 5.0F, 9.0F, Colors.withAlpha(Theme.ACCENT_A, 51));
         // вращающийся сектор-дуга: 6 точек по кругу со сдвигом фазы
         for (int ai = 0; ai < 6; ai++) {
            float ang = this.time * 1.25F + ai * 0.32F;
            float ar = 9.6F;
            float aa = 0.10F + 0.55F * (1.0F - ai / 6.0F);
            Draw.circle(dx + (float)Math.cos(ang) * ar, fy + 5.0F + (float)Math.sin(ang) * ar, 1.15F, Colors.withAlpha(-1, Math.round(200.0F * aa)));
         }

         Draw.textCentered(letter, dx, fy + 5.0F - 4.5F, Theme.TEXT, true);
         if (lblA > 0.01F) {
            float fp = Draw.alpha(lblA);
            Draw.text(Draw.fit(user, 110.0F, true), 40.0F, fy - 1.0F, Theme.TEXT, true);
            String sub;
            if (this.client == null || this.client.world == null) {
               sub = "v1.10.0 · 1.21.11";
            } else if (this.client.isInSingleplayer()) {
               sub = I18n.t("Singleplayer");
            } else {
               sub = this.client.getCurrentServerEntry() != null ? this.client.getCurrentServerEntry().address : I18n.t("Multiplayer");
            }

            Draw.text(Draw.fit(sub, 110.0F, false), 40.0F, fy + 11.0F, Theme.TEXT_FAINT, false);
            Draw.restore(fp);
         }
      }
   }

   private void drawHeader() {
      float tx = this.side + 18.0F;
      String label = this.selected == null ? I18n.t("All") : I18n.t(this.selected.label);
      Identifier tIcon = this.selected == null ? ALL_ICON : icon(this.selected.icon);
      // плавная смена заголовка при переходе между категориями (head h1 .swap)
      float headK = Ease.outCubic(Ease.clamp(this.contentA.get(), 0.0F, 1.0F));
      float headOff = (1.0F - headK) * -4.0F;
      Draw.icon(tIcon, tx, 13.0F + headOff * 0.75F, 14.0F, 64, Colors.scaleAlpha(Theme.TEXT_DIM, 0.35F + 0.65F * headK));
      float titleX = tx + 20.0F;
      Draw.text(label, titleX, 14.0F + headOff, Colors.scaleAlpha(Theme.TEXT, 0.35F + 0.65F * headK), true);
      float lw = Draw.width(label, true);

      // пилюля-счётчик «включено / всего» в текущей категории — как в эталоне
      int catOn = 0;
      int catAll = 0;

      for (ClickGuiScreen.CardView cvw : this.visible) {
         catAll++;
         if (cvw.m.enabled) {
            catOn++;
         }
      }

      String cntStr = catOn + " / " + catAll;
      float cntW = Draw.widthTabular(cntStr, false);
      float pillW = cntW + 14.0F;
      float pillX = titleX + lw + 14.0F;
      float pillY = 13.0F;
      float pop = Ease.outCubic(Ease.clamp(this.countPop.get(), 0.0F, 1.0F));
      float popK = 1.0F + 0.10F * (float)Math.sin(pop * Math.PI);
      float pcx = pillX + pillW * 0.5F;
      float pcy = pillY + 7.0F;
      Draw.rrect(pcx - pillW * popK * 0.5F, pcy - 7.0F * popK, pillW * popK, 14.0F * popK, Theme.R_SM, Theme.TRACK);
      if (!this.lowFx) {
         Fx.topEdge(pcx - pillW * popK * 0.5F, pcy - 7.0F * popK, pillW * popK, -1, 18);
      }
      // полоса «сколько включено» внутри пилюли (.count .bar i)
      if (catAll > 0) {
         float frac = Ease.clamp((float)catOn / catAll, 0.0F, 1.0F);
         float bw2 = pillW * popK - 8.0F;
         Draw.rrect(pcx - bw2 * 0.5F, pcy + 5.0F * popK, bw2, 2.0F, 1.0F, Colors.withAlpha(-1, 26));
         Draw.rrect(pcx - bw2 * 0.5F, pcy + 5.0F * popK, Math.max(1.0F, bw2 * frac), 2.0F, 1.0F, Colors.withAlpha(-1, 215));
      }

      Draw.textTabular(cntStr, pcx - cntW * 0.5F, pcy - 4.5F, Theme.TEXT_DIM, false);
      Draw.hGrad(this.side + 1.5F, 48.5F, this.winW - this.side - 3.0F, 1.0F,
         Colors.withAlpha(Theme.CARD_BORDER, 255), Colors.withAlpha(Theme.CARD_BORDER, 40));
      float sy = 12.0F;
      float textY = sy + 8.5F;
      float cbw = 28.0F;
      float cbx = this.winW - 44.0F;
      float lbw = 34.0F;
      float lbx = cbx - 40.0F;
      float tbw = 28.0F;
      float tbx = lbx - 34.0F;
      float pbw = 28.0F;
      float pbx = tbx - 34.0F;
      float fbw = 28.0F;
      float fbx = pbx - 34.0F;
      String pingStr = this.getPing() + I18n.t(" ms");
      float pingW = Draw.width(pingStr, false);
      float pingX = fbx - 14.0F - pingW;
      // живая точка перед пингом (liveBlink)
      float blink = 0.5F + 0.5F * (float)Math.sin(this.time * 2.4F);
      Draw.circle(pingX - 8.0F, textY + 5.0F, 2.5F, Colors.withAlpha(-1, Math.round(230.0F - 150.0F * blink)));
      Draw.circle(pingX - 8.0F, textY + 5.0F, 2.5F + 2.0F * blink, Colors.withAlpha(-1, Math.round(40.0F * (1.0F - blink))));
      Draw.textTabular(pingStr, pingX, textY + 1.0F, Theme.TEXT_FAINT, false);
      float leftLim = titleX + lw + 24.0F;
      float rightLim = pingX - 20.0F;
      float sw = Math.max(150.0F, Math.min(240.0F, rightLim - leftLim));
      float sx = leftLim + Math.max(0.0F, (rightLim - leftLim - sw) * 0.5F);
      if (sx + sw > rightLim) {
         sx = Math.max(leftLim, rightLim - sw);
      }

      this.searchBtnHov.set(!this.searchMenuOpen && this.hover(sx, sy, sw, 26.0F) ? 1.0F : 0.0F);
      float sh = Math.max(this.searchBtnHov.get(), this.searchMenuA.get());
      if (!this.lowFx && sh > 0.03F) {
         Fx.glow(sx, sy, sw, 26.0F, Theme.R_MD, -1, Math.round(20.0F * sh));
      }

      Theme.box(sx, sy, sw, 26.0F, Theme.R_MD, 1.2F, Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, sh * 0.8F), Colors.lerp(Theme.TRACK, Theme.CARD_HOVER, sh * 0.6F));
      if (!this.lowFx) {
         Fx.topEdge(sx, sy, sw, -1, Math.round(14.0F + 34.0F * sh));
      }
      Draw.icon(SEARCH, sx + 9.0F, sy + 7.0F, 12.0F, 64, Colors.lerp(Theme.TEXT_FAINT, Theme.TEXT, sh));
      float kpw = Draw.width("Tab", false) + 10.0F;
      Draw.text(Draw.fit(I18n.t("Search"), sw - 40.0F - kpw, false), sx + 26.0F, textY, Colors.lerp(Theme.TEXT_FAINT, Theme.TEXT_DIM, sh), false);
      float kpx = sx + sw - kpw - 5.0F;
      Draw.rrect(kpx, sy + 6.0F, kpw, 14.0F, 3.5F, Theme.CARD_HOVER);
      Draw.textCentered("Tab", kpx + kpw / 2.0F, sy + 8.5F, Theme.TEXT_FAINT, false);
      if (!this.searchMenuOpen) {
         this.reg(sx, sy, sw, 26.0F, (btn, px, py) -> this.openSearchMenu(), null);
      }

      this.foldHov.set(!this.searchMenuOpen && this.hover(cbx, sy, cbw, 26.0F) ? 1.0F : 0.0F);
      float cfh = this.foldHov.get();
      Theme.box(cbx, sy, cbw, 26.0F, 5.0F, 1.5F, Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, cfh * 0.7F), Colors.lerp(Theme.TRACK, Theme.CARD_HOVER, cfh));
      Draw.icon(COLLAPSE_ALL, cbx + (cbw - 13.0F) / 2.0F, sy + 6.5F, 13.0F, 64, Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, 0.35F + cfh * 0.65F));
      if (!this.searchMenuOpen) {
         this.reg(cbx, sy, cbw, 26.0F, (btn, px, py) -> this.toggleCollapseAll(), null);
      }

      this.langHov.set(!this.searchMenuOpen && this.hover(lbx, sy, lbw, 26.0F) ? 1.0F : 0.0F);
      float lh = this.langHov.get();
      Theme.box(lbx, sy, lbw, 26.0F, 5.0F, 1.5F, Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, lh * 0.7F), Colors.lerp(Theme.TRACK, Theme.CARD_HOVER, lh));
      Draw.textCentered(I18n.lang().code, lbx + lbw / 2.0F, sy + 8.5F, Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, lh), true);
      if (!this.searchMenuOpen) {
         this.reg(lbx, sy, lbw, 26.0F, (btn, px, py) -> this.toggleLang(), null);
      }

      this.themeHov.set(!this.searchMenuOpen && this.hover(tbx, sy, tbw, 26.0F) ? 1.0F : 0.0F);
      float th = this.themeHov.get();
      float ta = this.themeA.get();
      Theme.box(tbx, sy, tbw, 26.0F, 5.0F, 1.5F, Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, th * 0.7F), Colors.lerp(Theme.TRACK, Theme.CARD_HOVER, th));
      int ic = Colors.lerp(Theme.TEXT_DIM, Theme.accent(0.2F), 0.4F + th * 0.6F);
      float ccx = tbx + tbw / 2.0F;
      float ccy = sy + 13.0F;
      Draw.iconRot(MOON, ccx, ccy, 13.0F, 64, -ta * 1.6F, Colors.scaleAlpha(ic, 1.0F - ta));
      Draw.iconRot(SUN, ccx, ccy, 14.0F, 64, (1.0F - ta) * 1.6F, Colors.scaleAlpha(ic, ta));
      if (!this.searchMenuOpen) {
         this.reg(tbx, sy, tbw, 26.0F, (btn, px, py) -> this.toggleTheme(), null);
      }

      this.palHov.set(!this.searchMenuOpen && this.hover(pbx, sy, pbw, 26.0F) ? 1.0F : 0.0F);
      float ph = this.palHov.get();
      Theme.box(pbx, sy, pbw, 26.0F, 5.0F, 1.5F, Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, ph * 0.85F), Colors.lerp(Theme.TRACK, Theme.CARD_HOVER, ph));
      Draw.circle(pbx + pbw * 0.5F, sy + 13.0F, 5.2F + ph * 0.7F, Theme.ACCENT_A);
      Draw.circle(pbx + pbw * 0.5F, sy + 13.0F, 2.2F, Theme.PANEL);
      if (!this.searchMenuOpen) {
         this.reg(pbx, sy, pbw, 26.0F, (btn, px, py) -> {
            int sz = Modules.ACCENT_PALETTE.options.size();
            Modules.ACCENT_PALETTE.index = (Modules.ACCENT_PALETTE.index + (btn == 1 ? sz - 1 : 1)) % sz;
            Theme.sync();
            Notifications.info(I18n.t("Accent"), I18n.t(Modules.ACCENT_PALETTE.current()));
            this.touch();
         }, null);
      }

      this.favHov.set(!this.searchMenuOpen && this.hover(fbx, sy, fbw, 26.0F) ? 1.0F : 0.0F);
      float fh = this.favHov.get();
      float fo = this.tabSel[Category.FAVORITES.ordinal() + 1].get();
      Theme.box(
         fbx,
         sy,
         fbw,
         26.0F,
         5.0F,
         1.5F,
         Colors.lerp(Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, fh * 0.7F), Theme.ACCENT_A, fo),
         Colors.lerp(Colors.lerp(Theme.TRACK, Theme.CARD_HOVER, fh), Theme.ACCENT_A, fo)
      );
      float fcx = fbx + fbw / 2.0F;
      float fcy = sy + 13.0F;
      int fic = Colors.lerp(Theme.TEXT_DIM, Theme.accent(0.2F), 0.4F + fh * 0.6F);
      Draw.icon(STAR_O, fcx - 6.5F, fcy - 6.5F, 13.0F, 64, Colors.scaleAlpha(fic, 1.0F - fo));
      Draw.icon(STAR, fcx - 6.5F, fcy - 6.5F, 13.0F, 64, Colors.scaleAlpha(Theme.ON_ACCENT, fo));
      if (!this.searchMenuOpen) {
         this.reg(fbx, sy, fbw, 26.0F, (btn, px, py) -> this.toggleFavTab(), null);
      }
   }

   private void drawSearchMenu() {
      float ma = this.searchMenuA.get();
      if (!(ma < 0.02F)) {
         float e = Ease.outCubic(ma);
         boolean live = this.searchMenuOpen && ma > 0.5F;
         // фон под модалкой: не «серая плёнка», а глубокая чернота + лёгкое размытие краёв
         Draw.fill(0.0F, 0.0F, this.winW, this.winH, Colors.withAlpha(0, Math.round((UiState.light ? 80 : 176) * e)));
         if (!this.lowFx) {
            Fx.vFade(0.0F, 0.0F, this.winW, this.winH * 0.18F, 0xFF000000, Math.round(120.0F * e), 0, 6);
         }
         if (live) {
            this.reg(0.0F, 0.0F, this.winW, this.winH, (btn, px, py) -> this.closeSearchMenu(), null);
         }

         float mw = Math.min(460.0F, this.winW - 44.0F);
         float mh = Math.min(344.0F, this.winH - 44.0F);
         float mx = (this.winW - mw) * 0.5F;
         float my = (this.winH - mh) * 0.5F + (1.0F - e) * 14.0F;
         float prev = Draw.alpha(e);
         if (!this.lowFx) {
            Fx.shadow(mx, my, mw, mh, Theme.R_LG, 0xFF000000, Math.round(190.0F * e));
         } else {
            Draw.rrect(mx - 5.0F, my - 3.0F, mw + 10.0F, mh + 10.0F, Theme.R_LG, Colors.withAlpha(0, UiState.light ? 38 : 100));
         }

         Theme.box(mx, my, mw, mh, Theme.R_LG, 1.2F, Colors.lerp(Theme.CARD_BORDER, -1, 0.08F), Theme.BODY);
         if (!this.lowFx) {
            Fx.topEdge(mx, my, mw, -1, Math.round(44.0F * e));
         }
         if (live) {
            this.reg(mx, my, mw, mh, (btn, px, py) -> this.focus = this.searchF, null);
         }

         float inX = mx + 12.0F;
         float inY = my + 12.0F;
         float inW = mw - 24.0F;
         float inH = 32.0F;
         if (!this.lowFx) {
            Fx.glow(inX, inY, inW, inH, Theme.R_MD, -1, Math.round(24.0F * e));
         }

         Theme.box(inX, inY, inW, inH, Theme.R_MD, 1.2F, Colors.withAlpha(Theme.ACCENT_A, Math.round(200.0F * e)), Theme.TRACK);
         Draw.icon(SEARCH, inX + 10.0F, inY + 9.5F, 13.0F, 64, Theme.TEXT);
         float closeX = inX + inW - 24.0F;
         boolean closeHov = live && this.hover(closeX - 2.0F, inY + 4.0F, 22.0F, 24.0F);
         Draw.rrect(closeX - 2.0F, inY + 5.0F, 20.0F, 22.0F, Theme.R_MD, closeHov ? Theme.CARD_HOVER : Theme.CHIP);
         Draw.textCentered("×", closeX + 8.0F, inY + (inH - 9.0F) * 0.5F, closeHov ? Theme.TEXT : Theme.TEXT_DIM, true);
         if (live) {
            this.reg(closeX - 2.0F, inY + 4.0F, 22.0F, 24.0F, (btn, px, py) -> this.closeSearchMenu(), null);
         }

         float textY = inY + (inH - 9.0F) * 0.5F;
         String shown = this.searchF.text();
         float maxTxtW = inW - 62.0F;
         // хвост строки, если запрос длиннее поля — иначе набранное уезжало за край и «не было видно»
         if (!shown.isEmpty()) {
            String tail = shown;

            while (tail.length() > 1 && Draw.width(tail, false) > maxTxtW) {
               tail = tail.substring(1);
            }

            shown = tail;
         }

         while (!shown.isEmpty() && Draw.width(shown, false) > maxTxtW) {
            shown = shown.substring(1);
         }

         if (this.searchF.isEmpty()) {
            Draw.text(Draw.fit(I18n.t("Type module or setting name..."), maxTxtW, false), inX + 30.0F, textY, Theme.TEXT_FAINT, false);
         } else {
            Draw.text(shown, inX + 30.0F, textY, Theme.TEXT, false);
         }

         if (this.focus == this.searchF && ((int)(this.time * 2.2F) & 1) == 0) {
            Draw.fill(inX + 30.0F + Draw.width(shown, false) + 1.0F, inY + 9.0F, 1.2F, 14.0F, Theme.accent(0.4F));
         }

         Category[] filterCats = new Category[]{null, Category.COMBAT, Category.MOVEMENT, Category.PLAYER, Category.RENDER, Category.VISUAL, Category.CLIENT};
         float chipY = inY + inH + 10.0F;
         float chipX = mx + 12.0F;

         for (Category fc : filterCats) {
            String lbl = fc == null ? I18n.t("All") : I18n.t(fc.label);
            float cw = Draw.width(lbl, false) + 16.0F;
            if (chipX + cw > mx + mw - 12.0F) {
               break;
            }

            boolean active = this.searchFilterCat == fc;
            boolean hov = live && this.hover(chipX, chipY, cw, 20.0F);
            Draw.rrect(chipX, chipY, cw, 20.0F, 6.0F, active ? Theme.ACCENT_A : (hov ? Theme.CARD_HOVER : Theme.TRACK));
            Draw.textCentered(lbl, chipX + cw * 0.5F, chipY + 5.5F, active ? Theme.ON_ACCENT : (hov ? Theme.TEXT : Theme.TEXT_DIM), active);
            if (live) {
               Category picked = fc;
               this.reg(chipX, chipY, cw, 20.0F, (btn, px, py) -> {
                  this.searchFilterCat = picked;
                  this.searchScroll = this.searchScrollTarget = 0.0F;
                  this.searchDirty = true;
               }, null);
            }

            chipX += cw + 5.0F;
         }

         float listY = chipY + 28.0F;
         float footH = 24.0F;
         float listH = mh - (listY - my) - footH - 4.0F;
         Draw.fill(mx + 12.0F, listY - 4.0F, mw - 24.0F, 1.0F, Theme.LINE);
         int rows = this.searchHits.size();
         float rowH = 38.0F;
         float totalH = rows * rowH;
         float maxS = Math.max(0.0F, totalH - listH);
         this.searchScrollTarget = Ease.clamp(this.searchScrollTarget, 0.0F, maxS);
         this.searchScroll = Ease.clamp(this.searchScroll, 0.0F, maxS);
         Draw.clip(mx + 8.0F, listY, mw - 16.0F, listH);
         if (rows == 0) {
            Draw.textCentered(I18n.t("Nothing found"), mx + mw * 0.5F, listY + listH * 0.42F, Theme.TEXT_DIM, true);
            Draw.textCentered(I18n.t("Try a different name"), mx + mw * 0.5F, listY + listH * 0.42F + 15.0F, Theme.TEXT_FAINT, false);
         } else {
            float ry = listY - this.searchScroll;

            for (int i = 0; i < rows; i++) {
               ClickGuiScreen.SearchHit hit = this.searchHits.get(i);
               Module m = hit.module();
               ClickGuiScreen.CardView cv = this.cards.get(m);
               // каскад: каждый следующий хит догоняет предыдущий; считается от метки
               // последней пересборки, поэтому при вводе список «переливается», а не прыгает
               float reveal = Ease.outQuint(Ease.clamp((this.time - this.searchStamp - i * 0.016F) / 0.20F, 0.0F, 1.0F));
               ry += (1.0F - reveal) * 7.0F;
               float rowAlpha = 0.15F + 0.85F * reveal;
               if (ry + rowH >= listY && ry <= listY + listH) {
                  boolean hov = live && this.hover(mx + 12.0F, ry, mw - 24.0F, rowH - 4.0F) && this.myL >= listY && this.myL <= listY + listH;
                  if (hov) {
                     this.searchCursor = i;
                  }

                  boolean sel = i == this.searchCursor;
                  float rowPrev = Draw.alpha(rowAlpha);
                  if (sel && !this.lowFx) {
                     Fx.glow(mx + 12.0F, ry, mw - 24.0F, rowH - 4.0F, Theme.R_MD, -1, 16);
                  }

                  Draw.rrect(mx + 12.0F, ry, mw - 24.0F, rowH - 4.0F, Theme.R_MD, sel ? Theme.CARD_HOVER : Colors.withAlpha(Theme.CARD, 210));
                  if (sel) {
                     Theme.outline(mx + 12.0F, ry, mw - 24.0F, rowH - 4.0F, Theme.R_MD, Colors.withAlpha(Theme.ACCENT_A, 130));
                  }

                  if (!this.lowFx) {
                     Fx.topEdge(mx + 12.0F, ry, mw - 24.0F, -1, sel ? 30 : 12);
                  }

                  Draw.icon(icon(m.category.icon), mx + 22.0F, ry + 11.0F, 12.0F, 64, m.enabled ? Theme.ACCENT : Theme.TEXT_FAINT);
                  float tsw = 28.0F;
                  float tsh = 15.0F;
                  float tsx = mx + mw - 22.0F - tsw;
                  float tsy = ry + (rowH - 4.0F - tsh) * 0.5F;
                  float en = Ease.inOutCubic(cv != null ? cv.enabled.get() : (m.enabled ? 1.0F : 0.0F));
                  Draw.rrect(tsx, tsy, tsw, tsh, 4.5F, Colors.lerp(Theme.TRACK_OFF, Theme.accent(0.15F), en));
                  Draw.rrect(tsx + 2.5F + en * 13.0F, tsy + 2.5F, 10.0F, 10.0F, 3.0F, Colors.lerp(Theme.KNOB_OFF, Theme.ON_ACCENT, en));
                  float jx = tsx - 26.0F;
                  Draw.rrect(jx, ry + 7.0F, 20.0F, 20.0F, 6.0F, Theme.TRACK);
                  Draw.icon(CHEVRON, jx + 6.0F, ry + 13.0F, 8.0F, 64, Theme.TEXT_DIM);
                  float rightEdge = jx - 6.0F;
                  if (m.key != -1) {
                     String kl = Keys.label(m.key);
                     float kw = Math.max(20.0F, Draw.width(kl, true) + 10.0F);
                     float kx = rightEdge - kw;
                     Draw.rrect(kx, ry + 9.0F, kw, 16.0F, 5.0F, Theme.CHIP);
                     Draw.textCentered(kl, kx + kw * 0.5F, ry + 12.5F, Theme.TEXT_DIM, true);
                     rightEdge = kx - 6.0F;
                  }

                  float titleX = mx + 42.0F;
                  String sub = hit.matchedSetting() != null ? I18n.t(m.category.label) + " · " + hit.matchedSetting() : I18n.t(m.category.label);
                  Draw.textBold(m.name, titleX, ry + 6.5F, m.enabled ? Draw.pureWhite(Theme.TEXT) : Theme.TEXT_DIM, true);
                  Draw.text(Draw.fit(sub, Math.max(40.0F, rightEdge - titleX), false), titleX, ry + 19.0F, Theme.TEXT_FAINT, false);
                  Draw.restore(rowPrev);
                  if (live && ry >= listY - 8.0F && ry + rowH - 4.0F <= listY + listH + 8.0F) {
                     this.reg(mx + 12.0F, Math.max(listY, ry), jx - (mx + 14.0F), rowH - 4.0F, (btn, px, py) -> {
                        if (cv != null) {
                           this.toggle(cv);
                        } else {
                           m.enabled = !m.enabled;
                           Notifications.moduleToggled(m);
                           AmbienceRecovery.onModuleToggled();
                           this.touch();
                        }
                     }, null);
                     this.reg(jx, Math.max(listY, ry), 22.0F, rowH - 4.0F, (btn, px, py) -> this.jumpToModule(m), null);
                     this.reg(tsx - 4.0F, Math.max(listY, ry), tsw + 10.0F, rowH - 4.0F, (btn, px, py) -> {
                        if (cv != null) {
                           this.toggle(cv);
                        } else {
                           m.enabled = !m.enabled;
                           Notifications.moduleToggled(m);
                           AmbienceRecovery.onModuleToggled();
                           this.touch();
                        }
                     }, null);
                  }
               }

               ry += rowH;
            }
         }

         Draw.unclip();
         float fy = my + mh - footH;
         Draw.fill(mx + 12.0F, fy, mw - 24.0F, 1.0F, Theme.LINE);
         Draw.text(Draw.fit(I18n.t("Tap to toggle  Click arrow to open"), mw - 64.0F, false), mx + 14.0F, fy + (footH - 9.0F) * 0.5F, Theme.TEXT_FAINT, false);
         String cnt = rows + "";
         Draw.text(cnt, mx + mw - 14.0F - Draw.width(cnt, true), fy + (footH - 9.0F) * 0.5F, Theme.TEXT_DIM, true);
         Draw.restore(prev);
      }
   }

   private static boolean isCompactGrid(Module m) {
      return m == Modules.NO_RENDER;
   }

   private float rowHeight(Setting s, ClickGuiScreen.SView sv) {
      // единый вертикальный ритм: подпись + элемент + одинаковый отступ
      if (s instanceof Setting.Bool) {
         return Theme.ROW_BOOL;
      } else if (s instanceof Setting.Slider) {
         return Theme.ROW_SLIDER;
      } else if (s instanceof Setting.Mode mo) {
         return mo.dropdown ? Theme.ROW_MODE + sv.open.get() * (mo.options.size() * 17.0F + 4.0F) : Theme.ROW_BOOL;
      } else {
         return Theme.ROW_BOOL;
      }
   }

   private float settingsHeight(ClickGuiScreen.CardView v) {
      if (v.hDirty || v.dropT > 0.0F) {
         if (isCompactGrid(v.m)) {
            int rows = (v.m.settings.size() + 1) / 2;
            v.setH = 6.0F + rows * 23.0F + 4.0F;
         } else {
            float h = 6.0F;

            for (Setting st : v.m.settings) {
               h += this.rowHeight(st, v.of(st)) + 5.0F;
            }

            v.setH = h;
         }

         v.hDirty = false;
      }

      return v.setH;
   }

   private float cardHeight(ClickGuiScreen.CardView v) {
      return v.m.settings.isEmpty() ? Theme.CARD_H : Theme.CARD_H + this.settingsHeight(v) * v.expand.get();
   }

   private void drawContent() {
      this.vx = this.side;
      this.vy = 50.0F;
      this.vw = this.winW - this.side;
      this.vh = this.winH - 50 - 4;
      float scrollDraw = this.scroll;
      float slide = (1.0F - Ease.outExpo(this.contentA.get())) * 10.0F;
      boolean page = this.selected != null && this.selected.isPage();
      float maxScroll;
      if (page) {
         maxScroll = Math.max(0.0F, this.contentH - this.vh);
         this.scrollTarget = Ease.clamp(this.scrollTarget, 0.0F, maxScroll);
         Draw.clip(this.vx, this.vy, this.vw, this.vh);
         this.inContent = true;
         float used = this.pages
            .draw(this.selected, this.vx + 10.0F, this.vy + 10.0F - scrollDraw + slide, Math.min(this.vw - 20.0F, 540.0F), this.frameDt, this.vy, this.vh);
         this.contentH = used + 20.0F;
         this.inContent = false;
         // скелетон: световая полоса, пробегающая по контенту после смены категории
         float sa = this.skeletonA.get();
         if (sa > 0.01F) {
            float bw = Math.max(140.0F, this.vw * 0.35F);
            float bx = this.vx - bw + (this.vw + bw * 2.0F) * (1.0F - sa);
            Draw.clip(this.vx, this.vy, this.vw, this.vh);
            Draw.hGrad(bx, this.vy, bw, this.vh,
               Colors.withAlpha(Theme.ON_PILL, 0),
               Colors.withAlpha(Theme.ON_PILL, Math.round(18.0F * sa)));
            Draw.unclip();
         }

         Draw.unclip();
      } else {
         // колонки по фактической ширине: карточка не уже 232 px, значит ровные 3/2/1
         int cols = this.vw >= 740.0F ? 3 : (this.vw >= 480.0F ? 2 : 1);
         if (this.colY.length != cols) {
            this.colY = new float[cols];
         }

         Arrays.fill(this.colY, 10.0F);
         float colW = (this.vw - 10 * (cols + 1)) / cols;
         float follow = 1.0F - (float)Math.exp(-16.0F * this.frameDt);
         int order = 0;

         for (int n = 0; n < this.visible.size(); n++) {
            ClickGuiScreen.CardView v = this.visible.get(n);
            int c = n % cols;
            float tx = this.vx + 10.0F + c * (colW + 10.0F);
            float ty = this.colY[c];
            v.h = this.cardHeight(v);
            if (!v.placed) {
               v.x = tx;
               v.y = ty;
               v.placed = true;
            } else {
               v.x = tx;
               v.y = v.y + (ty - v.y) * follow;
            }

            v.delay = Math.min(order++, 10) * 0.03F;
            this.colY[c] = this.colY[c] + (v.h + 10.0F);
         }

         float tallest = 0.0F;

         for (float y : this.colY) {
            tallest = Math.max(tallest, y);
         }

         this.contentH = tallest;
         maxScroll = Math.max(0.0F, this.contentH - this.vh);
         this.scrollTarget = Ease.clamp(this.scrollTarget, 0.0F, maxScroll);
         Draw.clip(this.vx, this.vy, this.vw, this.vh);
         this.inContent = true;

         for (int n = 0; n < this.visible.size(); n++) {
            ClickGuiScreen.CardView v = this.visible.get(n);
            // выезд «из глубины»: чуть ниже, чуть мельче и прозрачнее — три свойства
            // разом дают ощущение, что карточка влетает, а не просто проявляется
            float ia = Ease.outQuint((v.introT - v.delay) / 0.30F);
            if (!(ia <= 0.0F)) {
               float cy = this.vy + v.y - scrollDraw + (1.0F - ia) * 16.0F + slide;
               if (!(cy > this.vy + this.vh - 2.0F) && !(cy + v.h < this.vy + 2.0F)) {
                  float prev = Draw.alpha(ia);
                  float scale = this.lowFx ? 1.0F : 0.965F + 0.035F * ia;
                  if (!this.lowFx && Math.abs(scale - 1.0F) > 0.0005F) {
                     // Draw.pushTransform сам пересчитывает координаты, поэтому карточка
                     // рисуется в обычных координатах — без «обратной» арифметики
                     Draw.pushTransform(v.x + colW * 0.5F, cy + Theme.CARD_H * 0.5F, scale);
                     this.drawCard(v, v.x, cy, colW, !this.searchMenuOpen && ia > 0.7F);
                     Draw.popTransform();
                  } else {
                     this.drawCard(v, v.x, cy, colW, !this.searchMenuOpen && ia > 0.7F);
                  }

                  Draw.restore(prev);
               }
            }
         }

         this.inContent = false;
         // скелетон: световая полоса, пробегающая по контенту после смены категории
         float sa = this.skeletonA.get();
         if (sa > 0.01F) {
            float bw = Math.max(140.0F, this.vw * 0.35F);
            float bx = this.vx - bw + (this.vw + bw * 2.0F) * (1.0F - sa);
            Draw.clip(this.vx, this.vy, this.vw, this.vh);
            Draw.hGrad(bx, this.vy, bw, this.vh,
               Colors.withAlpha(Theme.ON_PILL, 0),
               Colors.withAlpha(Theme.ON_PILL, Math.round(18.0F * sa)));
            Draw.unclip();
         }

         Draw.unclip();
         if (this.visible.isEmpty()) {
            boolean fav = this.selected == Category.FAVORITES;
            Draw.icon(fav ? STAR : SEARCH, this.vx + this.vw / 2.0F - 14.0F, this.vy + this.vh / 2.0F - 40.0F, 28.0F, 64, Theme.TEXT_FAINT);
            Draw.textCentered(
               I18n.t(fav ? "No favorites yet" : "Nothing found"), this.vx + this.vw / 2.0F, this.vy + this.vh / 2.0F - 2.0F, Theme.TEXT_DIM, true
            );
            Draw.textCentered(
               Draw.fit(I18n.t(fav ? "Tap the star on a module to pin it here" : "Try a different name"), this.vw - 24.0F, false),
               this.vx + this.vw / 2.0F,
               this.vy + this.vh / 2.0F + 14.0F,
               Theme.TEXT_FAINT,
               false
            );
         }
      }

      // линия прогресса прокрутки под шапкой (sprog)
      if (maxScroll > 1.0F) {
         float pr = Ease.clamp(this.scroll / maxScroll, 0.0F, 1.0F);
         float pa2 = Ease.clamp(pr * 4.0F, 0.0F, 1.0F) * 0.9F;
         if (pa2 > 0.02F) {
            Draw.hGrad(this.vx, this.vy - 1.0F, Math.max(2.0F, this.vw * pr), 1.0F,
               Colors.withAlpha(-1, Math.round(165.0F * pa2)), Colors.withAlpha(-1, Math.round(38.0F * pa2)));
            Draw.fill(this.vx + this.vw * pr - 1.0F, this.vy - 1.0F, 1.0F, 1.0F, Colors.withAlpha(-1, Math.round(200.0F * pa2)));
         }
      }

      // затухание у краёв прокрутки: контент «тает», а не обрезается ножом.
      // Верхняя маска включается только когда есть что прокручивать вверх.
      if (!this.lowFx) {
         if (this.scroll > 1.0F) {
            Fx.vFade(this.vx, this.vy, this.vw, 12.0F, 0xFF000000, 190, 0, 6);
         }
         if (maxScroll - this.scroll > 1.0F) {
            Fx.vFade(this.vx, this.vy + this.vh - 14.0F, this.vw, 14.0F, 0xFF000000, 0, 210, 7);
         }
      }

      if (maxScroll > 1.0F && this.barA > 0.01F) {
         float ba = Math.min(1.0F, this.barA * 1.5F);
         float th = Math.max(24.0F, this.vh * this.vh / this.contentH);
         float ty = this.vy + (this.vh - th) * (this.scroll / maxScroll);
         // дорожка еле проступает, ползунок — белый с мягким ореолом
         Draw.rrect(this.winW - 7.0F, this.vy, 2.0F, this.vh, 1.0F, Colors.scaleAlpha(Theme.TRACK, Math.round(140.0F * ba)));
         if (!this.lowFx) {
            Fx.glow(this.winW - 7.0F, ty, 2.0F, th, 1.0F, -1, Math.round(26.0F * ba));
         }

         Draw.rrect(this.winW - 7.0F, ty, 2.0F, th, 1.0F, Colors.scaleAlpha(Theme.TEXT, Math.round(215.0F * ba)));
      }
   }

   /** Клик-волна внутри элемента, как ripple в макете. */
   private void startRipple(float px, float py) {
      this.rippleX = px;
      this.rippleY = py;
      this.rippleT = 0.0F;
   }

   private void toggle(ClickGuiScreen.CardView v) {
      if (v.m == Modules.PANIC) {
         PanicFeature.activate(this.client);
         return;
      }

      v.m.enabled = !v.m.enabled;
      this.countPop.snap(0.0F);
      this.countPop.set(1.0F);
      if (v.m.enabled) {
         this.justOn.snap(1.0F);
         this.lastToggled = v.m.name;
      }
      AmbienceRecovery.onModuleToggled();
      v.enabled.set(v.m.enabled ? 1.0F : 0.0F);
      v.knob.to(v.m.enabled ? 1.0F : 0.0F);
      if (v.m.name.equals("HUD")) {
         this.applyScale();
      }

      Notifications.moduleToggled(v.m);
      this.searchDirty = true;
      this.touch();
   }

   private static boolean accentTooCloseToPill() {
      int a = Theme.ACCENT_A;
      int p = Theme.PILL;
      int ar = a >>> 16 & 0xFF;
      int ag = a >>> 8 & 0xFF;
      int ab = a & 0xFF;
      int pr = p >>> 16 & 0xFF;
      int pg = p >>> 8 & 0xFF;
      int pb = p & 0xFF;
      int lumA = (ar * 299 + ag * 587 + ab * 114) / 1000;
      int lumP = (pr * 299 + pg * 587 + pb * 114) / 1000;
      return Math.abs(lumA - lumP) < 62;
   }

   private static int cardAccent(float en) {
      return accentTooCloseToPill() ? Colors.lerp(Theme.ACCENT_A, Theme.ON_PILL, en) : Theme.ACCENT_A;
   }

   private static int cardAccentFill(float en, float t) {
      int base = Theme.accent(t);
      return accentTooCloseToPill() ? Colors.lerp(base, Theme.ON_PILL, en) : base;
   }

   private static int cardOnAccent(float en) {
      return accentTooCloseToPill() ? Colors.lerp(Theme.ON_ACCENT, Theme.PILL, en) : Theme.ON_ACCENT;
   }

   /**
    * Карточка модуля — ровно как в эталоне v10:
    * [иконка] [имя]            [⌨ чип бинда] [звезда] [тумблер]
    * Клик по карточке — вкл/выкл, ПКМ или иконка — раскрыть настройки.
    */
   private void drawCard(ClickGuiScreen.CardView v, float cx, float cy, float cw, boolean live) {
      Module m = v.m;
      float e = v.expand.get();
      float en = v.enabled.get();
      float h = v.h;
      boolean hasSettings = !m.settings.isEmpty();
      float want = m.enabled ? 1.0F : 0.0F;
      if (v.enabled.target() != want) {
         v.enabled.set(want);
         v.knob.to(want);
      }

      v.hover.set(live && this.hover(cx, cy, cw, Theme.CARD_H) ? 1.0F : 0.0F);
      float hv = v.hover.get();
      // реальный подъём на наведении: карточка «всплывает» на 1.2 px и отбрасывает тень.
      // Хитбокс при этом остаётся на месте — иначе курсор у края начинал мигать.
      if (!this.lowFx && hv > 0.004F) {
         Fx.shadow(cx, cy - 1.2F * hv, cw, h, Theme.R_SM, 0xFF000000, Math.round(120.0F * hv));
      }

      cy -= 1.2F * hv;
      int borderCol = Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, Math.min(1.0F, en * 0.55F + hv * 0.16F));
      // эталон v13: включённая карточка НЕ заливается белым — она тёмная
      int fillOn = UiState.light ? -855049 : 0xFF151515;
      int fillCol = Colors.lerp(Colors.lerp(Theme.CARD, Theme.CARD_HOVER, hv), fillOn, en);
      // мягкое свечение вокруг активной карточки
      if (!this.lowFx && en > 0.02F && hv > 0.02F) {
         Fx.glow(cx, cy, cw, h, Theme.R_SM, -1, Math.round(18.0F * en * hv));
      }

      Theme.box(cx, cy, cw, h, Theme.R_SM, 1.2F, borderCol, fillCol);
      // кромки рисуем только там, где они читаются: у включённой и у наведённой карточки.
      // На 78 модулях это экономит сотни прямоугольников на кадр.
      float edgeA = Math.max(en, hv * 0.55F);
      if (!this.lowFx && edgeA > 0.02F) {
         Fx.topEdge(cx, cy, cw, -1, Math.round(14.0F + 96.0F * edgeA));
         Fx.bottomEdge(cx, cy + h - 1.0F, cw, Math.round(12.0F + 42.0F * edgeA));
      }

      // бегущий блик по верхней грани: пока идёт edgeRun (после клика) — гоняем блик,
      // иначе просто подсветка от наведения. Раньше edgeRun затухал, но блик не «бежал».
      if (hv > 0.02F) {
         float run = this.edgeRun > 0.0F ? 1.0F - this.edgeRun : 0.35F + 0.65F * (1.0F - hv);
         float bx = cx + cw * run - cw * 0.25F;
         Draw.clip(cx + 2.0F, cy, cw - 4.0F, 2.0F);
         Draw.hGrad(bx, cy + 0.6F, cw * 0.5F, 1.2F, Colors.withAlpha(-1, 0), Colors.withAlpha(-1, Math.round(84.0F * hv)));
         Draw.unclip();
      }

      // блик по верхней грани на включённой карточке
      if (en > 0.02F) {
         Draw.hGrad(cx + 6.0F, cy + 0.8F, cw - 12.0F, 1.0F,
            Colors.withAlpha(-1, 0), Colors.withAlpha(-1, Math.round(90.0F * en)));
      }

      // уголок-акцент в правом верхнем углу включённой карточки (cornerIn)
      if (en > 0.05F) {
         float ca = Math.min(1.0F, en * 1.4F) * 0.85F;
         for (int ci = 0; ci < 9; ci++) {
            float cw2 = 14.0F - ci;
            Draw.fill(cx + cw - 14.0F + ci, cy + 1.0F + ci * 1.0F, cw2, 1.0F, Colors.withAlpha(-1, Math.round(120.0F * ca)));
         }
      }

      // волна от центра при включении (justOn)
      float jo = Ease.outCubic(Ease.clamp(this.justOn.get(), 0.0F, 1.0F));
      if (jo > 0.01F && this.lastToggled != null && this.lastToggled.equals(v.m.name)) {
         float rw = cw * (0.4F + jo * 1.2F);
         Draw.clip(cx + 1.0F, cy + 1.0F, cw - 2.0F, Theme.CARD_H);
         Draw.circle(cx + cw * 0.5F, cy + 17.0F, rw * 0.5F, Colors.withAlpha(-1, Math.round(56.0F * (1.0F - jo))));
         Draw.unclip();
      }

      // клик-волна (ripple) внутри карточки
      if (this.rippleT < 1.0F) {
         float rt = this.rippleT;
         float rr = 8.0F + rt * Math.max(cw, Theme.CARD_H) * 0.55F;
         float ra = (1.0F - rt) * 0.35F;
         int rc = Colors.withAlpha(Theme.ON_PILL, Math.round(ra * 255.0F));
         Draw.clip(cx + 1.0F, cy + 1.0F, cw - 2.0F, Theme.CARD_H);
         Draw.circle(this.rippleX, this.rippleY, rr, rc);
         Draw.unclip();
      }

      // полоска слева у включённой карточки — как в эталоне v10
      if (en > 0.02F) {
         float a = Math.min(1.0F, en * 1.2F);
         Draw.rrect(cx + 1.4F, cy + 9.0F, 2.0F, 16.0F, 1.0F, Colors.scaleAlpha(UiState.light ? -15724268 : -1, a));
      }

      float midY = cy + Theme.CARD_H * 0.5F;
      if (live && this.hover(cx, cy, cw, Theme.CARD_H)) {
         this.hoveredModule = m;
      }

      // вся карточка: ЛКМ — включить/выключить, ПКМ — раскрыть настройки
      if (live) {
         this.reg(cx, cy, cw, Theme.CARD_H, (btn, px, py) -> {
            this.startRipple((float)px, (float)py);
            if (btn == 0) {
               this.toggle(v);
            } else if (hasSettings) {
               this.toggleOpen(v);
            }
         }, null);
      }

      // кнопка раскрытия: шеврон, поворачивается на 90° при открытии (как в эталоне)
      float oa0 = Ease.outCubic(Ease.clamp(e, 0.0F, 1.0F));
      if (hasSettings) {
         int chCol = Colors.lerp(Colors.lerp(Theme.TEXT_FAINT, Theme.TEXT, hv * 0.8F), UiState.light ? -15724268 : -1, en * 0.9F);
         Draw.iconRot(CHEVRON, cx + 12.0F, midY, 8.0F, 64, (float) (Math.PI / 2) * oa0, chCol);
      }

      // иконка модуля (fade на месте раскрытия)
      Identifier catIcon = icon(m.category.icon);
      int iconCol = Colors.lerp(Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, hv), UiState.light ? -15724268 : -1, en);
      // pop иконки при включении: scale .55 + rotate -12° -> 1.18 + 3° -> 1 (iconPop)
      float ip = this.lastToggled != null && this.lastToggled.equals(v.m.name) ? Ease.outCubic(Ease.clamp(this.justOn.get(), 0.0F, 1.0F)) : 1.0F;
      float isz = 13.0F * (0.55F + (1.18F - 0.55F) * Ease.outBack(Ease.clamp(ip * 1.6F, 0.0F, 1.0F)) - 0.18F * Ease.clamp((ip - 0.6F) / 0.4F, 0.0F, 1.0F));
      float irot = ip < 1.0F ? (float)Math.toRadians(-12.0 + 15.0 * ip) : 0.0F;
      if (ip < 0.999F) {
         Draw.iconRot(catIcon, cx + 15.5F, midY, isz, 64, irot, Colors.scaleAlpha(iconCol, 0.4F + 0.6F * ip));
      } else {
         if (!this.lowFx && en > 0.05F) {
         Draw.circle(cx + 15.5F, midY, 9.0F, Colors.withAlpha(-1, Math.round(20.0F * en)));
      }

      Draw.icon(catIcon, cx + 9.0F, midY - 6.5F, 13.0F, 64, iconCol);
      }
      if (hasSettings && live) {
         this.reg(cx + 2.0F, cy, 24.0F, Theme.CARD_H, (btn, px, py) -> this.toggleOpen(v), null);
      }

      // справа: тумблер, звезда, чип бинда
      float sw = 28.0F;
      float sh = 15.0F;
      float sx = cx + cw - sw - 9.0F;
      float sy = midY - sh / 2.0F;
      boolean isBinding = this.bindingModule == m;
      boolean hasKey = m.key != -1;
      String bindTxt = hasKey ? Keys.label(m.key) : I18n.t("None");
      float glyph = 9.5F;
      float chipW = isBinding ? 26.0F : glyph + 4.0F + Draw.width(bindTxt, false) + 12.0F;
      float chipH = 15.0F;
      float starSize = 12.0F;
      float starX = sx - starSize - 7.0F;
      float chipX = starX - chipW - 7.0F;
      float nameX = cx + 27.0F;
      float nameMax = Math.max(24.0F, chipX - nameX - 6.0F);

      // имя: включён — чистый белый + bold, выключен — приглушённый, но читаемый
      // на залитой светлой карточке имя делаем ТЁМНЫМ — иначе белое на белом
      int nameOn = UiState.light ? -15724268 : -1;
      int nameCol = Colors.lerp(Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, hv * 0.55F), nameOn, en);
      String shownName = Draw.fit(m.name, nameMax, true);
      // на наведение имя сдвигается на 1 px — этого достаточно, чтобы строка «отозвалась»
      Draw.textBold(shownName, nameX + hv * 1.0F, midY - 4.5F, nameCol, true);

      // звезда избранного
      v.fav.set(UiState.isFav(m) ? 1.0F : 0.0F);
      float fv = v.fav.get();
      boolean wasFav = m.name.equals(this.lastFavName);
      // искра вокруг звезды в момент добавления в избранное (sparkBurst)
      float sf = wasFav ? Ease.clamp(this.justFav.get(), 0.0F, 1.0F) : 1.0F;
      if (sf < 0.999F) {
         Draw.circle(starX + starSize * 0.5F, midY, 3.0F + 9.0F * sf, Colors.withAlpha(-1, Math.round(140.0F * (1.0F - sf))));
      }
      int starOff = Colors.lerp(Theme.TEXT_FAINT, Theme.TEXT_DIM, hv);
      starOff = Colors.lerp(starOff, UiState.light ? -15724268 : -1, en * 0.7F);
      Draw.icon(STAR_O, starX, midY - starSize / 2.0F, starSize, 64, Colors.scaleAlpha(starOff, 1.0F - fv));
      // звезда «проворачивается» при добавлении в избранное
      float spin = (1.0F - fv) * -1.4F;
      Draw.iconRot(STAR, starX + starSize / 2.0F, midY, starSize, 64, spin, Colors.scaleAlpha(Theme.ACCENT_A, fv));
      if (live) {
         this.reg(starX - 4.0F, cy, starSize + 8.0F, Theme.CARD_H, (btn, px, py) -> this.toggleFav(v), null);
      }

      // чип бинда: иконка клавиши + метка, как в эталоне
      float chipY = midY - chipH / 2.0F;
      boolean chipHov = live && this.hover(chipX, chipY, chipW, chipH);
      int onPillChip = Colors.withAlpha(Theme.ON_PILL, chipHov ? 42 : 24);
      // на ВКЛЮЧЁННОЙ карточке чип не должен растворяться: держим тёмную плашку
      // и светлый текст, как в эталоне (иначе «None» исчезает на белой карточке)
      int chipBgOn = Colors.withAlpha(UiState.light ? -15724268 : -3381759, 236);
      int chipBg = isBinding
         ? cardAccent(en)
         : en > 0.5F
            ? Colors.lerp(chipHov ? Theme.CARD_HOVER : Theme.TRACK, chipBgOn, en)
            : (chipHov ? Theme.CARD_HOVER : Theme.TRACK);
      int chipTxt = isBinding
         ? cardOnAccent(en)
         : en > 0.5F
            ? Colors.lerp(hasKey ? Theme.TEXT : Theme.TEXT_DIM, Theme.ON_ACCENT, en)
            : (hasKey ? Theme.TEXT : Theme.TEXT_DIM);
      Theme.box(chipX, chipY, chipW, chipH, 4.0F, 1.2F, Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, chipHov ? 0.5F : 0.0F), chipBg);
      if (isBinding) {
         float dcx = chipX + chipW * 0.5F;

         for (int di = -1; di <= 1; di++) {
            float dotAlpha = 0.45F + 0.55F * (0.5F + 0.5F * (float)Math.sin(this.time * 7.0F - di * 1.1F));
            Draw.circle(dcx + di * 4.2F, midY, 1.2F, Colors.scaleAlpha(chipTxt, dotAlpha));
         }
      } else {
         Draw.icon(KEY_GLYPH, chipX + 5.0F, midY - glyph / 2.0F, glyph, 64, chipTxt);
         Draw.text(bindTxt, chipX + 5.0F + glyph + 3.5F, midY - 4.5F, chipTxt, false);
      }

      if (live) {
         this.reg(chipX, chipY - 1.0F, chipW, chipH + 2.0F, (btn, px, py) -> {
            if (btn == 1) {
               m.key = -1;
               if (this.bindingModule == m) {
                  this.bindingModule = null;
               }

               this.touch();
            } else {
               this.startBinding(m);
            }
         }, null);
      }

      // тумблер
      float k = Ease.inOutCubic(Ease.clamp(v.knob.get(), 0.0F, 1.0F));
      Draw.rrect(sx, sy, sw, sh, Theme.R_SM, Colors.lerp(Theme.TRACK_OFF, -1, en));
      if (!this.lowFx) {
         // тонкая кромка внутри дорожки: тумблер перестаёт быть плоским
         Fx.topEdge(sx, sy + 0.4F, sw, -1, Math.round(10.0F + 22.0F * en));
      }
      // кольцо-волна при включении (ringOut)
      float rp = this.lastToggled != null && this.lastToggled.equals(v.m.name) ? Ease.clamp(this.justOn.get(), 0.0F, 1.0F) : 1.0F;
      if (rp < 0.999F) {
         float rr = 1.0F + 0.35F * rp;
         float rw2 = sw * rr;
         float rh2 = sh * rr;
         Draw.rrect(sx - (rw2 - sw) * 0.5F, sy - (rh2 - sh) * 0.5F, rw2, rh2, 4.5F * rr,
            Colors.withAlpha(-1, Math.round(150.0F * (1.0F - rp))));
      }

      // бегунок: при включении он «перетекает» и на середине пути слегка вытягивается
      float ks = Ease.smooth(Ease.clamp(v.knob.get(), 0.0F, 1.0F));
      float stretch = 1.0F + 0.45F * Ease.pulse(Ease.clamp(v.knob.get(), 0.0F, 1.0F)) * (1.0F - Math.abs(ks - 0.5F) * 2.0F);
      float kw = 10.6F * stretch;
      float kx = sx + 2.2F + ks * (sw - 10.6F - 4.4F) - (kw - 10.6F) * 0.5F;
      if (!this.lowFx && ks > 0.01F) {
         Draw.circle(sx + sw * 0.5F, sy + sh * 0.5F, 7.0F + 3.0F * ks, Colors.withAlpha(-1, Math.round(18.0F * ks)));
      }

      Draw.rrect(kx, sy + 2.2F, kw, 10.6F, 3.2F, Colors.lerp(Theme.KNOB_OFF, -1, en));
      if (!this.lowFx && ks > 0.02F) {
         // блик на бегунке — он читается как настоящая «кнопка», а не как квадратик
         Draw.fill(kx + 2.0F, sy + 3.0F, Math.max(1.0F, kw - 4.0F), 2.0F, Colors.withAlpha(-16777216, 26));
      }

      // настройки
      if (hasSettings && e > 0.02F) {
         float ea = Ease.clamp(e * 1.3F - 0.2F, 0.0F, 1.0F);
         boolean clipped = e < 0.995F;
         if (clipped) {
            Draw.clip(cx + 1.0F, cy + Theme.CARD_H, cw - 2.0F, Math.max(0.0F, h - Theme.CARD_H - 1.0F));
         }

         float prev = Draw.alpha(ea);
         int sepCol = Colors.lerp(Theme.LINE, Colors.withAlpha(Theme.ON_PILL, 36), en);
         Draw.fill(cx + 10.0F, cy + Theme.CARD_H - 1.0F, cw - 20.0F, 1.0F, sepCol);
         float ry = cy + Theme.CARD_H + 6.0F - (1.0F - e) * 6.0F;
         boolean interactive = live && e > 0.6F;
         int rowIdx = 0;
         this.curCard = v;
         if (!isCompactGrid(m)) {
            for (Setting st : m.settings) {
               ClickGuiScreen.SView sv = v.of(st);
               float rh = this.rowHeight(st, sv);
               if (ry + rh >= this.vy && ry <= this.vy + this.vh) {
                  // каскад: каждая следующая строка догоняет предыдущую на 18 мс.
                  // Один и тот же приём, что у карточек категории, поэтому раскрытие
                  // читается как единая волна сверху вниз.
                  float rowA = Ease.outCubic(Ease.clamp((e - rowIdx * 0.018F) * 2.4F, 0.0F, 1.0F));
                  if (rowA > 0.001F) {
                     float pv = Draw.alpha(ea * rowA);
                     this.drawSetting(m, st, sv, cx + 12.0F, ry + (1.0F - rowA) * 4.0F, cw - 24.0F, rh, interactive, en);
                     Draw.restore(pv);
                  }
               }

               ry += rh + Theme.ROW_GAP;
               rowIdx++;
            }
         } else {
            float cellGap = 8.0F;
            float cellW = (cw - 24.0F - cellGap) / 2.0F;

            for (int i = 0; i < m.settings.size(); i += 2) {
               if (ry + 22.0F >= this.vy && ry <= this.vy + this.vh) {
                  for (int col = 0; col < 2 && i + col < m.settings.size(); col++) {
                     Setting st = m.settings.get(i + col);
                     ClickGuiScreen.SView sv = v.of(st);
                     float sxCell = cx + 12.0F + col * (cellW + cellGap);
                     this.drawCompactBool((Setting.Bool)st, sv, sxCell, ry, cellW, 20.0F, interactive, en);
                  }
               }

               ry += 23.0F;
            }
         }

         Draw.restore(prev);
         if (clipped) {
            Draw.unclip();
         }
      }
   }

   public boolean isTyping() {
      return this.focus != null || this.bindingModule != null;
   }

   private void drawCompactBool(Setting.Bool bo, ClickGuiScreen.SView sv, float x, float y, float w, float rh, boolean live, float en) {
      sv.hover.set(live && this.hover(x - 2.0F, y - 1.0F, w + 4.0F, rh + 2.0F) ? 1.0F : 0.0F);
      sv.pop.set(bo.value ? 1.0F : 0.0F);
      float rawPop = Ease.clamp(sv.pop.get(), 0.0F, 1.0F);
      float pp = Ease.outCubic(rawPop);
      float hv = sv.hover.get();
      int hovTint = Colors.lerp(Theme.HOVER_TINT, Colors.withAlpha(Theme.ON_PILL, 24), en);
      if (hv > 0.02F) {
         Draw.rrect(x - 2.0F, y - 1.0F, w + 4.0F, rh + 2.0F, 5.0F, Colors.scaleAlpha(hovTint, hv));
      }

      int txtPrimary = Colors.lerp(Theme.TEXT, Theme.ON_PILL, en);
      int txtDim = Colors.lerp(Theme.TEXT_DIM, Colors.withAlpha(Theme.ON_PILL, 208), en);
      int accCol = cardAccent(en);
      int accFill = cardAccentFill(en, 0.1F);
      int onAcc = cardOnAccent(en);
      int boxOffBorder = Colors.lerp(Theme.TRACK_OFF, Colors.withAlpha(Theme.ON_PILL, 72), en);
      int boxOffFill = Colors.lerp(Theme.TRACK, Colors.withAlpha(Theme.ON_PILL, 26), en);
      Draw.text(
         Draw.fit(I18n.t(bo.name), w - 18.0F, false),
         x + 2.0F,
         y + (rh - 9.0F) * 0.5F,
         Colors.lerp(txtDim, txtPrimary, Math.max(hv, pp * 0.65F)),
         false
      );
      float bx = x + w - 13.0F;
      float by = y + (rh - 13.0F) * 0.5F;
      Draw.rrect(bx, by, 13.0F, 13.0F, 3.5F, Colors.lerp(boxOffBorder, accCol, pp));
      Draw.rrect(bx + 1.0F, by + 1.0F, 11.0F, 11.0F, 2.5F, Colors.lerp(boxOffFill, accFill, pp));
      if (pp > 0.02F) {
         float cs = 9.0F;
         Draw.icon(CHECK, bx + (13.0F - cs) * 0.5F, by + (13.0F - cs) * 0.5F, cs, 64, Colors.scaleAlpha(onAcc, pp));
      }

      if (live) {
         this.reg(x - 2.0F, y - 1.0F, w + 4.0F, rh + 2.0F, (btn, px, py) -> {
            bo.value = !bo.value;
            this.touch();
         }, null);
      }
   }

   private String valueText(Setting.Slider sl, ClickGuiScreen.SView sv) {
      if (sv.valText == null || sv.valSrc != sl.value || sv.valLang != I18n.lang()) {
         sv.valText = sl.display();
         sv.valSrc = sl.value;
         sv.valLang = I18n.lang();
      }

      return sv.valText;
   }

   /**
    * Строка настройки в один уровень, как в эталоне v10:
    * слева подпись, справа контрол (сегменты / значение / тумблер).
    */
   private void drawSetting(Module ownerMod, Setting s, ClickGuiScreen.SView sv, float x, float y, float w, float rh, boolean live, float en) {
      int onFill = UiState.light ? -15724268 : -1;
      int onFillSoft = UiState.light ? -14211289 : -1;
      int txtPrimary = Colors.lerp(Theme.TEXT, onFill, en);
      int txtDim = Colors.lerp(Theme.TEXT_DIM, Colors.withAlpha(onFillSoft, 205), en);
      int trackCol = Colors.lerp(Theme.TRACK, Colors.withAlpha(onFill, 30), en);
      int trackOffCol = Colors.lerp(Theme.TRACK_OFF, Colors.withAlpha(onFill, 72), en);
      int borderCol = Colors.lerp(Theme.CARD_BORDER, Colors.withAlpha(onFill, 68), en);
      int accCol = cardAccent(en);
      int accFill = cardAccentFill(en, 0.1F);
      int onAcc = cardOnAccent(en);
      float midY = y + rh * 0.5F;
      float rowH = 18.0F;
      // мягкая подсветка строки при наведении + «сдвиг текста» как в макете
      float rowHov = sv.hover.get();
      if (rowHov > 0.02F) {
         Draw.rrect(x - 4.0F, y, w + 8.0F, rh, Theme.R_SM, Colors.withAlpha(-1, Math.round(10.0F * rowHov)));
         if (!this.lowFx) {
            Fx.topEdge(x - 4.0F, y, w + 8.0F, -1, Math.round(8.0F * rowHov));
         }
      }

      if (s instanceof Setting.Bool bo) {
         sv.hover.set(live && this.hover(x - 4.0F, y, w + 8.0F, rh) ? 1.0F : 0.0F);
         sv.pop.set(bo.value ? 1.0F : 0.0F);
         float pp = Ease.outCubic(Ease.clamp(sv.pop.get(), 0.0F, 1.0F));
         float hv = sv.hover.get();
         String lbl = Draw.fit(I18n.t(bo.name), w - 30.0F, false);
         Draw.text(lbl, x + 2.0F, midY - 4.5F, Colors.lerp(txtDim, txtPrimary, Math.max(hv, pp * 0.55F)), false);
         float tw = 26.0F;
         float th = 14.0F;
         float tx = x + w - tw;
         float tyy = midY - th * 0.5F;
         Draw.rrect(tx, tyy, tw, th, 7.0F, Colors.lerp(trackOffCol, -1, pp));
         if (!this.lowFx) {
            Fx.topEdge(tx, tyy, tw, -1, Math.round(12.0F + 20.0F * pp));
         }

         float raw = Ease.clamp(sv.pop.get(), 0.0F, 1.0F);
         float bulge = 1.0F + 0.5F * Ease.pulse(raw) * (1.0F - Math.abs(raw - 0.5F) * 2.0F);
         float kr = 5.0F * bulge;
         float kcx = tx + 7.0F + pp * 12.0F;
         if (!this.lowFx && pp > 0.02F) {
            Draw.circle(kcx, midY, kr + 2.6F, Colors.withAlpha(onAcc, Math.round(26.0F * pp)));
         }

         Draw.circle(kcx, midY, kr, Colors.lerp(Theme.KNOB_OFF, onAcc, pp));
         if (live) {
            this.reg(x - 4.0F, y, w + 8.0F, rh, (btn, px, py) -> {
               bo.value = !bo.value;
               this.touch();
            }, null);
         }
      } else if (s instanceof Setting.Slider sl) {
         boolean drag = this.draggedSetting == sl;
         sv.hover.set((!live || !this.hover(x - 6.0F, y, w + 12.0F, rh)) && !drag ? 0.0F : 1.0F);
         sv.disp.set(sl.fraction());
         float hv = sv.hover.get();
         float d = Ease.clamp(sv.disp.get(), 0.0F, 1.0F);
         String val = this.valueText(sl, sv);
         float valW = Draw.width(val, false);
         String lbl = Draw.fit(I18n.t(sl.name), w - valW - 16.0F, false);
         Draw.text(lbl, x + 2.0F, midY - 4.5F, Colors.lerp(txtDim, txtPrimary, hv * 0.8F), false);
         Draw.rollingText(ownerMod.name + ":" + sl.name, val, sl.value, x + w, midY - 4.5F, txtPrimary, true, true);
         float trW = 62.0F;
         float trX = x + w - trW;
         float trY = midY + 6.0F;
         Draw.rrect(trX, trY, trW, 3.0F, 1.5F, trackCol);
         // заливка с градиентом: левый край чуть тусклее — полоса «течёт» вправо
         Draw.hGrad(trX, trY, Math.max(3.0F, trW * d), 3.0F, Colors.scaleAlpha(accFill, 150), accFill);
         if (hv > 0.02F) {
            Draw.circle(trX + trW * d, trY + 1.5F, 6.0F + hv * 2.0F, Colors.withAlpha(accCol, Math.round(38.0F * hv)));
         }

         Draw.circle(trX + trW * d, trY + 1.5F, 3.4F + hv * 0.6F, accCol);
         if (!this.lowFx && hv > 0.02F) {
            // «спутник» значения над ползунком, когда его тянут
            int tp = Colors.scaleAlpha(accCol, Math.round(200.0F * hv));
            Draw.fill(trX + trW * d - 0.5F, trY - 3.0F - 4.0F * hv, 1.0F, 3.0F, tp);
         }
         if (live) {
            this.reg(x - 6.0F, y, w + 12.0F, rh, (btn, px, py) -> {
               this.draggedSetting = sl;
               this.slide(sl, trX, trW, px);
            }, (px, py) -> this.slide(sl, trX, trW, px));
         }
      } else if (s instanceof Setting.Mode mo && !mo.dropdown) {
         float bh = 18.0F;
         float by = midY - bh * 0.5F;
         int n = mo.options.size();
         float total = 0.0F;
         // переиспользуемый буфер: раньше new float[] создавался каждый кадр на каждый Mode
         if (this.segW.length < n) {
            this.segW = new float[n];
         }
         float[] aw = this.segW;

         for (int i = 0; i < n; i++) {
            aw[i] = Draw.width(I18n.t(mo.options.get(i)), false) + 14.0F;
            total += aw[i];
         }

         float[] ax = new float[n];
         float cx2 = x + w - total;

         for (int i = 0; i < n; i++) {
            ax[i] = cx2;
            cx2 += aw[i];
         }

         String lbl = Draw.fit(I18n.t(mo.name), Math.max(30.0F, x + w - total - x - 10.0F), false);
         Draw.text(lbl, x + 2.0F, midY - 4.5F, txtDim, false);
         Draw.rrect(x + w - total, by, total, bh, Theme.R_SM, trackCol);
         if (!this.lowFx) {
            Fx.topEdge(x + w - total, by, total, -1, 12);
         }
         sv.pill.to(mo.index);
         float pp = Ease.clamp(sv.pill.get(), 0.0F, n - 1);
         int i0 = Math.min(n - 1, (int)Math.floor(pp));
         int i1 = Math.min(n - 1, i0 + 1);
         float frac = pp - i0;
         float px2 = Ease.lerp(ax[i0], ax[i1], frac);
         float pw2 = Ease.lerp(aw[i0], aw[i1], frac);
         // активный сегмент: почти белая заливка с короткой тенью — самый яркий акцент строки
         if (!this.lowFx) {
            Fx.shadow(px2 + 1.5F, by + 1.5F, pw2 - 3.0F, bh - 3.0F, Theme.R_XS, 0xFF000000, 60);
         }

         Draw.rrect(px2 + 1.5F, by + 1.5F, pw2 - 3.0F, bh - 3.0F, Theme.R_XS, Colors.lerp(Theme.PILL, Theme.ON_PILL, en));

         for (int i = 0; i < n; i++) {
            int idx = i;
            float near = Ease.clamp(1.0F - Math.abs(pp - i), 0.0F, 1.0F);
            Draw.textCentered(
               Draw.fit(I18n.t(mo.options.get(i)), aw[i] - 4.0F, false),
               ax[i] + aw[i] * 0.5F,
               midY - 4.5F,
               Colors.lerp(txtDim, Colors.lerp(Theme.ON_PILL, Theme.PILL, en), near),
               false
            );
            if (live) {
               this.reg(ax[i], by, aw[i], bh, (btn, px, py) -> {
                  mo.index = idx;
                  this.touch();
               }, null);
            }
         }
      } else if (s instanceof Setting.Mode mo) {
         float bh = 18.0F;
         float by = midY - bh * 0.5F;
         float oa = sv.open.get();
         float bw = Math.max(60.0F, Draw.width(I18n.t(mo.current()), false) + 24.0F);
         float bx = x + w - bw;
         sv.hover.set(live && this.hover(bx, by, bw, bh) ? 1.0F : 0.0F);
         Draw.text(Draw.fit(I18n.t(mo.name), w - bw - 12.0F, false), x + 2.0F, midY - 4.5F, txtDim, false);
         Theme.box(bx, by, bw, bh, Theme.R_SM, 1.1F, Colors.lerp(borderCol, accCol, Math.max(oa * 0.8F, sv.hover.get() * 0.3F)), trackCol);
         Draw.text(Draw.fit(I18n.t(mo.current()), bw - 20.0F, false), bx + 7.0F, midY - 4.5F, txtPrimary, false);
         Draw.iconRot(CHEVRON, bx + bw - 9.0F, midY, 7.0F, 64, (float) (Math.PI / 2) * (1.0F - oa * 2.0F), txtDim);
         ClickGuiScreen.CardView owner = this.curCard;
         if (live) {
            this.reg(bx, by, bw, bh, (btn, px, py) -> {
               sv.open.set(sv.open.target() > 0.5F ? 0.0F : 1.0F);
               markDrop(owner);
            }, null);
         }

         if (oa > 0.02F) {
            int n = mo.options.size();
            float ly = by + bh + 3.0F;
            boolean dclip = oa < 0.995F;
            if (dclip) {
               Draw.clip(bx, ly, bw, (n * 17.0F + 2.0F) * oa);
            }

            int dropHover = Colors.lerp(Theme.LINE, Colors.withAlpha(Theme.ON_PILL, 28), en);

            for (int i = 0; i < n; i++) {
               int idx = i;
               float ia = Ease.clamp(oa * 1.6F - i * 0.12F, 0.0F, 1.0F);
               float iy = ly + i * 17.0F;
               boolean ih = live && oa > 0.6F && this.hover(bx, iy, bw, 17.0F);
               boolean sel = i == mo.index;
               float prev = Draw.alpha(ia);
               Draw.rrect(bx, iy, bw, 16.0F, 4.0F, ih ? dropHover : Colors.withAlpha(Theme.PANEL, 240));
               Draw.text(
                  Draw.fit(I18n.t(mo.options.get(i)), bw - 12.0F, sel),
                  bx + 6.0F,
                  iy + 4.0F,
                  sel ? txtPrimary : (ih ? txtPrimary : txtDim),
                  sel
               );
               Draw.restore(prev);
               if (live && oa > 0.6F) {
                  this.reg(bx, iy, bw, 17.0F, (btn, px, py) -> {
                     mo.index = idx;
                     sv.open.set(0.0F);
                     markDrop(owner);
                     this.touch();
                  }, null);
               }
            }

            if (dclip) {
               Draw.unclip();
            }
         }
      } else if (s instanceof Setting.Button bt) {
         // Кнопка настройки: раньше не рисовалась вообще, хотя поля «Reset layout»
         // и «Disable all modules» торчали в списке как мёртвые строки.
         float bh = 20.0F;
         float by = midY - bh * 0.5F;
         float bw = Math.max(70.0F, Draw.width(I18n.t(bt.name), false) + 20.0F);
         float bx = x + w - bw;
         boolean hov = live && this.hover(bx, by, bw, bh);
         Theme.box(bx, by, bw, bh, 5.0F, 1.2F,
            Colors.lerp(borderCol, Theme.ACCENT_A, hov ? 0.7F : 0.0F),
            Colors.lerp(trackCol, Theme.CARD_HOVER, hov ? 1.0F : 0.0F));
         Draw.textCentered(Draw.fit(I18n.t(bt.name), bw - 8.0F, hov), bx + bw * 0.5F, midY - 4.5F,
            hov ? txtPrimary : txtDim, hov);
         if (live) {
            final Setting.Button btnRef = bt;
            this.reg(bx, by, bw, bh, (b, px, py) -> {
               if (btnRef == Modules.RESET_HUD) {
                  Modules.resetHudLayout();
               } else if (btnRef == Modules.PANIC_OFF) {
                  Modules.panicOff();
               }
               this.touch();
            }, null);
         }
      } else {
         Draw.text(Draw.fit(I18n.t(s.name), w - 12.0F, false), x + 2.0F, midY - 4.5F, txtDim, false);
      }
   }

   private void slide(Setting.Slider sl, float x, float w, double px) {
      float t = Ease.clamp((float)((px - x) / w), 0.0F, 1.0F);
      sl.set(sl.min + t * (sl.max - sl.min));
      this.touch();
   }

   boolean hover(float x, float y, float w, float h) {
      if (!(this.openT < 0.5F) && !this.closing) {
         return !this.inContent || !(this.mxL < this.vx) && !(this.mxL >= this.vx + this.vw) && !(this.myL < this.vy) && !(this.myL >= this.vy + this.vh)
            ? this.mxL >= x && this.mxL < x + w && this.myL >= y && this.myL < y + h
            : false;
      } else {
         return false;
      }
   }

   void reg(float x, float y, float w, float h, ClickGuiScreen.Act act, ClickGuiScreen.Drag drag) {
      if (this.inContent) {
         float x1 = Math.max(x, this.vx);
         float y1 = Math.max(y, this.vy);
         float x2 = Math.min(x + w, this.vx + this.vw);
         float y2 = Math.min(y + h, this.vy + this.vh);
         if (x2 <= x1 || y2 <= y1) {
            return;
         }

         x = x1;
         y = y1;
         w = x2 - x1;
         h = y2 - y1;
      }

      if (this.hitN == this.pool.length) {
         this.pool = Arrays.copyOf(this.pool, this.hitN * 2);
      }

      ClickGuiScreen.Hit hit = this.pool[this.hitN];
      if (hit == null) {
         this.pool[this.hitN] = hit = new ClickGuiScreen.Hit();
      }

      hit.x = x;
      hit.y = y;
      hit.w = w;
      hit.h = h;
      hit.act = act;
      hit.drag = drag;
      this.hitN++;
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (!(this.openT < 0.6F) && !this.closing) {
         double mx = (click.x() - this.wx) / Draw.S;
         double my = (click.y() - this.oyNow) / Draw.S;
         if (!(mx < 0.0) && !(my < 0.0) && !(mx > this.winW) && !(my > this.winH)) {
            this.bindingModule = null;
            if (!this.searchMenuOpen) {
               this.focus = null;
            }

            for (int i = this.hitN - 1; i >= 0; i--) {
               ClickGuiScreen.Hit hit = this.pool[i];
               if (hit.has(mx, my)) {
                  dev.zentrix.core.UiSounds.click();
                  if (hit.drag != null) {
                     this.activeDrag = hit.drag;
                  }

                  hit.act.run(click.button(), mx, my);
                  return true;
               }
            }

            return true;
         } else {
            if (this.searchMenuOpen) {
               this.closeSearchMenu();
            } else {
               this.beginClose();
            }

            return true;
         }
      } else {
         return true;
      }
   }

   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      if (this.activeDrag != null) {
         float curS = Draw.S;
         this.activeDrag.to((click.x() - this.wx) / curS, (click.y() - this.oyNow) / curS);
         // Если масштаб поменялся прямо во время перетаскивания, окно пересчитываем
         // только когда размер реально изменился, иначе координаты уезжают.
         if (this.draggedSetting == Modules.HUD_SCALE && Math.abs(Draw.S - curS) > 1.0E-4F) {
            double fx = (click.x() - this.wx) / Draw.S;
            double fy = (click.y() - this.oyNow) / Draw.S;
            this.relayout();
            this.activeDrag.to(fx, fy);
         }

         return true;
      } else {
         return false;
      }
   }

   public boolean mouseReleased(Click click) {
      Setting dragged = this.draggedSetting;
      this.activeDrag = null;
      this.draggedSetting = null;
      if (dragged == Modules.HUD_SCALE) {
         this.applyScale();
         this.relayout();
      }

      return true;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.searchMenuOpen) {
         this.searchScrollTarget -= (float)verticalAmount * 36.0F;
         return true;
      }

      if ((mouseX - this.wx) / Draw.S > this.side) {
         this.scrollTarget -= (float)verticalAmount * 48.0F;
         this.barA = 1.0F;
      }

      return true;
   }

   public boolean keyPressed(KeyInput input) {
      int key = input.key();
      if (this.bindingModule != null) {
         if (key != 256 && key != 261 && key != 259) {
            this.bindingModule.key = key;
         } else {
            this.bindingModule.key = -1;
         }

         this.bindingModule = null;
         this.touch();
         return true;
      } else if (key == 70 && input.hasCtrl()) {
         if (this.searchMenuOpen) {
            this.closeSearchMenu();
         } else {
            this.openSearchMenu();
         }

         return true;
      } else if (key == 256) {
         if (this.searchMenuOpen) {
            this.closeSearchMenu();
         } else if (this.focus != null) {
            this.focus = null;
         } else {
            this.beginClose();
         }

         return true;
      } else if (this.searchMenuOpen) {
         if (key == 259) {
            this.searchF.backspace();
            return true;
         }

         if (key == 264 && !this.searchHits.isEmpty()) {
            this.searchCursor = (this.searchCursor + 1) % this.searchHits.size();
            return true;
         }

         if (key == 265 && !this.searchHits.isEmpty()) {
            this.searchCursor = (this.searchCursor - 1 + this.searchHits.size()) % this.searchHits.size();
            return true;
         }

         if (key == 258 && !this.searchHits.isEmpty()) {
            Module m = this.searchHits.get(this.searchCursor).module();
            ClickGuiScreen.CardView cv = this.cards.get(m);
            if (cv != null) {
               this.toggle(cv);
            }

            return true;
         } else if ((key == 257 || key == 335) && !this.searchHits.isEmpty()) {
            this.jumpToModule(this.searchHits.get(this.searchCursor).module());
            return true;
         } else {
            return true;
         }
      } else if (this.focus == null) {
         if (key == 258) {
            this.openSearchMenu();
            return true;
         } else if (key == 344) {
            this.beginClose();
            return true;
         } else {
            return false;
         }
      } else {
         if (key == 259) {
            this.focus.backspace();
         } else if (key == 257 || key == 335) {
            Runnable submit = this.focus.onEnter;
            if (submit != null) {
               submit.run();
            } else {
               this.focus = null;
            }
         }

         return true;
      }
   }

   public boolean charTyped(CharInput input) {
      if (this.bindingModule != null) {
         return true;
      } else if (this.focus != null && input.isValidChar()) {
         TextField f = this.focus;
         input.asString().codePoints().forEach(cp -> f.insert(cp));
         return true;
      } else {
         return false;
      }
   }

   private void onQueryChanged() {
      this.searchScroll = this.searchScrollTarget = 0.0F;
      this.searchDirty = true;
      this.searchCursor = 0;
   }

   interface Act {
      void run(int var1, double var2, double var4);
   }

   private static final class CardView {
      final Module m;
      final Anim hover = new Anim(0.0F, 14.0F);
      final Anim expand = new Anim(1.0F, 11.0F);
      final Anim enabled = new Anim(0.0F, 14.0F);
      final Spring knob = new Spring(0.0F, 360.0F, 24.0F);
      final Map<Setting, ClickGuiScreen.SView> views = new IdentityHashMap<>();
      final Anim fav = new Anim(0.0F, 14.0F);
      float x;
      float y;
      float h;
      float delay;
      float introT;
      float highlightFlash;
      boolean placed;
      float setH;
      float dropT;
      boolean hDirty = true;

      CardView(Module m) {
         this.m = m;
         this.enabled.snap(m.enabled ? 1.0F : 0.0F);
         this.knob.snap(m.enabled ? 1.0F : 0.0F);
         this.expand.snap(UiState.isOpen(m) ? 1.0F : 0.0F);
         this.fav.snap(UiState.isFav(m) ? 1.0F : 0.0F);
      }

      ClickGuiScreen.SView of(Setting s) {
         return this.views.computeIfAbsent(s, k -> {
            ClickGuiScreen.SView v = new ClickGuiScreen.SView();
            if (k instanceof Setting.Slider sl) {
               v.disp.snap(sl.fraction());
            }

            if (k instanceof Setting.Bool bo) {
               v.pop.snap(bo.value ? 1.0F : 0.0F);
            }

            if (k instanceof Setting.Mode mo) {
               v.pill.snap(mo.index);
            }

            return v;
         });
      }

      void step(float dt) {
         this.hover.step(dt);
         this.expand.step(dt);
         this.enabled.step(dt);
         this.knob.step(dt);
         this.fav.step(dt);
         if (this.dropT > 0.0F) {
            this.dropT -= dt;
            if (this.dropT <= 0.0F) {
               this.hDirty = true;
            }
         }

         if (this.highlightFlash > 0.0F) {
            this.highlightFlash = Math.max(0.0F, this.highlightFlash - dt * 1.6F);
         }

         this.introT += dt;

         for (ClickGuiScreen.SView s : this.views.values()) {
            s.step(dt);
         }
      }
   }

   interface Drag {
      void to(double var1, double var3);
   }

   private static final class Hit {
      float x;
      float y;
      float w;
      float h;
      ClickGuiScreen.Act act;
      ClickGuiScreen.Drag drag;

      boolean has(double px, double py) {
         return px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + this.h;
      }
   }

   private record Row(String title, Category cat, boolean all, boolean openSearch) {
      static ClickGuiScreen.Row header(String t) {
         return new ClickGuiScreen.Row(t, null, false, false);
      }

      static ClickGuiScreen.Row everything() {
         return new ClickGuiScreen.Row(null, null, true, false);
      }

      static ClickGuiScreen.Row of(Category c) {
         return new ClickGuiScreen.Row(null, c, false, false);
      }

      static ClickGuiScreen.Row search() {
         return new ClickGuiScreen.Row(null, null, false, true);
      }

      boolean isTitle() {
         return this.title != null;
      }
   }

   private static final class SView {
      final Anim hover = new Anim(0.0F, 14.0F);
      final Anim open = new Anim(0.0F, 13.0F);
      final Anim disp = new Anim(0.0F, 20.0F);
      final Anim pop = new Anim(0.0F, 16.0F);
      final Spring pill = new Spring(0.0F, 320.0F, 24.0F);
      float flash;
      String valText;
      float valSrc = Float.NaN;
      I18n.Lang valLang;

      void step(float dt) {
         this.hover.step(dt);
         this.open.step(dt);
         this.disp.step(dt);
         this.pill.step(dt);
         this.pop.step(dt);
         if (this.flash > 0.0F) {
            this.flash = Math.max(0.0F, this.flash - dt * 3.0F);
         }
      }
   }

   private record SearchHit(Module module, String matchedSetting) {
   }
}
