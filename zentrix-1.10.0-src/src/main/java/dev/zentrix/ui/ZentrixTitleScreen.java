package dev.zentrix.ui;

import dev.zentrix.core.Account;
import dev.zentrix.core.Config;
import dev.zentrix.core.I18n;
import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ZentrixTitleScreen extends Screen {
   private static final Identifier LOGO = Identifier.of("zentrix", "textures/gui/logo.png");
   private static final Identifier IC_PLAY = Identifier.of("zentrix", "textures/gui/icons/play.png");
   private static final Identifier IC_GLOBE = Identifier.of("zentrix", "textures/gui/icons/globe.png");
   private static final Identifier IC_SETTINGS = Identifier.of("zentrix", "textures/gui/icons/settings.png");
   private static final Identifier IC_CLIENT = Identifier.of("zentrix", "textures/gui/icons/client.png");
   private static final Identifier IC_POWER = Identifier.of("zentrix", "textures/gui/icons/power.png");
   private static final Identifier IC_SUN = Identifier.of("zentrix", "textures/gui/icons/sun.png");
   private static final Identifier IC_MOON = Identifier.of("zentrix", "textures/gui/icons/moon.png");
   private static final Identifier IC_USER = Identifier.of("zentrix", "textures/gui/icons/users.png");
   private static final Identifier IC_PALETTE = Identifier.of("zentrix", "textures/gui/icons/palette.png");
   private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm");
   private static final int MAIN_BTNS = 4;
   private static final int CHIP_BTNS = 4;
   private final float[] mainHover = new float[4];
   private final float[] chipHover = new float[4];
   private float openAnim = 0.0F;
   private long lastNs = 0L;
   private float panelX;
   private float panelY;
   private float panelW;
   private float panelH;
   private float btnX;
   private float btnW;
   private float btnH;
   private float btnGap;
   private float btnStartY;
   private float chipY;
   private float chipW;
   private float chipH;
   private float chipGap;
   private float modPillX;
   private float modPillY;
   private float modPillW;
   private float modPillH;

   public ZentrixTitleScreen() {
      super(Text.literal("zentrix dlc"));
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   protected void init() {
      this.openAnim = Modules.animsOn() ? 0.0F : 1.0F;
      this.lastNs = 0L;
   }

   public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
   }

   public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      float dt = this.lastNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - this.lastNs) / 1.0E9F));
      this.lastNs = now;
      boolean anim = Modules.animsOn();
      this.openAnim = anim ? Math.min(1.0F, this.openAnim + dt * 2.5F) : 1.0F;
      MenuThemeRenderer.renderBackdrop(ctx, this.width, this.height, false, mouseX, mouseY);
      Theme.sync();
      float prevS = Draw.S;
      Draw.setScale(1.0F);
      Draw.begin(ctx, this.textRenderer);
      Draw.origin(0.0F, 0.0F);
      Draw.lowFx(!anim);
      this.panelW = Math.min(308.0F, this.width - 32.0F);
      this.btnW = this.panelW - 28.0F;
      this.btnH = 33.0F;
      this.btnGap = 7.0F;
      this.chipH = 26.0F;
      this.chipGap = 5.5F;
      this.chipW = (this.btnW - this.chipGap * 3.0F) / 4.0F;
      float headerH = 78.0F;
      float mainListH = 4.0F * this.btnH + 3.0F * this.btnGap;
      this.panelH = headerH + mainListH + 14.0F + this.chipH + 18.0F;
      this.panelX = (this.width - this.panelW) * 0.5F;
      this.panelY = (this.height - this.panelH) * 0.5F - 6.0F;
      this.btnX = this.panelX + 14.0F;
      this.btnStartY = this.panelY + headerH;
      this.chipY = this.btnStartY + mainListH + 14.0F;
      float cardP = Ease.outExpo(Math.min(1.0F, this.openAnim * 1.4F));
      float slideY = (1.0F - cardP) * 14.0F;
      float prevA = Draw.alpha(cardP);
      Draw.rrect(
         this.panelX - 4.0F, this.panelY + slideY - 2.0F, this.panelW + 8.0F, this.panelH + 8.0F, 11.0F, Colors.withAlpha(-16777216, UiState.light ? 22 : 82)
      );
      Theme.box(this.panelX, this.panelY + slideY, this.panelW, this.panelH, 8.5F, 1.5F, Theme.CARD_BORDER, Theme.PANEL);
      Draw.hGrad(
         this.panelX + 12.0F,
         this.panelY + slideY + 1.4F,
         this.panelW - 24.0F,
         1.3F,
         Colors.withAlpha(Theme.ACCENT_B, 24),
         Colors.withAlpha(Theme.ACCENT_A, UiState.light ? 82 : 98)
      );
      float logoSz = 26.0F;
      float brandY = this.panelY + slideY + 18.0F;
      String title = "zentrix";
      String tag = "dlc";
      float titleW = Draw.width(title, true) * 1.35F;
      float tagW = Draw.width(tag, true) + 10.0F;
      float totalBrandW = logoSz + 9.0F + titleW + 7.0F + tagW;
      float bx = this.panelX + (this.panelW - totalBrandW) * 0.5F;
      Draw.icon(LOGO, bx, brandY, logoSz, 256, Theme.ACCENT_A);
      Draw.textScaled(title, bx + logoSz + 9.0F + titleW * 0.5F, brandY + 4.0F, Theme.TEXT, true, 1.35F);
      float pillX = bx + logoSz + 9.0F + titleW + 7.0F;
      Theme.box(pillX, brandY + 5.0F, tagW, 14.0F, 3.5F, 1.0F, Colors.withAlpha(Theme.ACCENT_A, 88), Theme.CHIP);
      Draw.textCentered(tag, pillX + tagW * 0.5F, brandY + 7.5F, Theme.ACCENT_A, true);
      Draw.textCentered(
         "v1.8.1 · Fabric 1.21.11 · " + Modules.ALL.size() + " " + I18n.t("modules"), this.panelX + this.panelW * 0.5F, brandY + 35.0F, Theme.TEXT_FAINT, false
      );
      Draw.fill(this.btnX, this.panelY + slideY + headerH - 10.0F, this.btnW, 1.1F, Theme.CARD_BORDER);
      String[] labels = new String[]{I18n.t("Singleplayer"), I18n.t("Multiplayer"), I18n.t("Options"), I18n.t("Client GUI")};
      Identifier[] icons = new Identifier[]{IC_PLAY, IC_GLOBE, IC_SETTINGS, IC_CLIENT};

      for (int i = 0; i < 4; i++) {
         float by = this.btnStartY + i * (this.btnH + this.btnGap) + slideY;
         float itemP = Ease.outExpo(Ease.clamp((this.openAnim - 0.06F - i * 0.06F) * 2.3F, 0.0F, 1.0F));
         float itemOffX = (1.0F - itemP) * -10.0F;
         boolean hov = hit(mouseX, mouseY, this.btnX, by, this.btnW, this.btnH);
         this.mainHover[i] = anim ? Ease.step(this.mainHover[i], hov ? 1.0F : 0.0F, dt * 15.0F) : (hov ? 1.0F : 0.0F);
         float hv = this.mainHover[i];
         float ia = Draw.alpha(cardP * itemP);
         int bg = Colors.lerp(Theme.CARD, Theme.CARD_HOVER, hv);
         int border = Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, hv * 0.78F);
         Theme.box(this.btnX + itemOffX, by, this.btnW, this.btnH, 5.5F, 1.35F, border, bg);
         if (hv > 0.02F) {
            float barH = (this.btnH - 8.0F) * hv;
            Draw.rrect(this.btnX + itemOffX + 2.6F, by + (this.btnH - barH) * 0.5F, 2.2F, barH, 1.1F, Colors.withAlpha(Theme.ACCENT_A, Math.round(hv * 240.0F)));
         }

         int icCol = Colors.lerp(Theme.TEXT_MUTED, Theme.ACCENT_A, 0.35F + hv * 0.65F);
         int txtCol = Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, hv);
         Draw.icon(icons[i], this.btnX + itemOffX + 12.0F + hv * 2.0F, by + (this.btnH - 13.0F) * 0.5F, 13.0F, 64, icCol);
         Draw.text(labels[i], this.btnX + itemOffX + 33.0F + hv * 2.0F, by + (this.btnH - 9.0F) * 0.5F, txtCol, true);
         if (hv > 0.05F) {
            int chevCol = Colors.withAlpha(Theme.ACCENT_A, Math.round(hv * 220.0F));
            Draw.text(">", this.btnX + itemOffX + this.btnW - 14.0F + hv * 2.0F, by + (this.btnH - 9.0F) * 0.5F, chevCol, true);
         }

         Draw.restore(ia);
      }

      String themeLbl = UiState.light ? I18n.t("Light") : I18n.t("Dark");
      String palLbl = I18n.t(Modules.ACCENT_PALETTE.current());
      String langLbl = I18n.ru() ? "RU" : "EN";
      String quitLbl = I18n.t("Quit");
      String[] chipLbls = new String[]{themeLbl, palLbl, langLbl, quitLbl};
      Identifier[] chipIcons = new Identifier[]{UiState.light ? IC_SUN : IC_MOON, IC_PALETTE, null, IC_POWER};

      for (int i = 0; i < 4; i++) {
         float cx = this.btnX + i * (this.chipW + this.chipGap);
         float cy = this.chipY + slideY;
         boolean hov = hit(mouseX, mouseY, cx, cy, this.chipW, this.chipH);
         this.chipHover[i] = anim ? Ease.step(this.chipHover[i], hov ? 1.0F : 0.0F, dt * 15.0F) : (hov ? 1.0F : 0.0F);
         float hv = this.chipHover[i];
         int border = i == 3 ? Colors.lerp(Theme.CARD_BORDER, -495247, hv * 0.85F) : Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, hv * 0.72F);
         int bg = Colors.lerp(Theme.CHIP, Theme.CARD_HOVER, hv);
         Theme.box(cx, cy, this.chipW, this.chipH, 4.5F, 1.2F, border, bg);
         int txtCol = i == 3 ? Colors.lerp(Theme.TEXT_DIM, -495247, hv) : Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, hv);
         if (i == 1) {
            float swR = 3.2F;
            String fit = Draw.fit(chipLbls[i], this.chipW - 16.0F, false);
            float tw = Draw.width(fit, false);
            float sx = cx + (this.chipW - (swR * 2.0F + 4.5F + tw)) * 0.5F;
            Draw.circle(sx + swR, cy + this.chipH * 0.5F, swR, Theme.ACCENT_A);
            Draw.text(fit, sx + swR * 2.0F + 4.5F, cy + (this.chipH - 9.0F) * 0.5F, txtCol, false);
         } else if (chipIcons[i] != null) {
            float icSz = 10.0F;
            String fit = Draw.fit(chipLbls[i], this.chipW - 18.0F, false);
            float tw = Draw.width(fit, false);
            float sx = cx + (this.chipW - (icSz + 4.5F + tw)) * 0.5F;
            Draw.icon(chipIcons[i], sx, cy + (this.chipH - icSz) * 0.5F, icSz, 64, txtCol);
            Draw.text(fit, sx + icSz + 4.5F, cy + (this.chipH - 9.0F) * 0.5F, txtCol, false);
         } else {
            Draw.textCentered(chipLbls[i], cx + this.chipW * 0.5F, cy + (this.chipH - 9.0F) * 0.5F, txtCol, true);
         }
      }

      Draw.restore(prevA);
      String user = Account.exists() ? Account.user() : (this.client != null ? this.client.getSession().getUsername() : "Player");
      float ubW = Draw.width(user, true) + 34.0F;
      float ubH = 22.0F;
      float ubX = 12.0F;
      float ubY = this.height - ubH - 12.0F;
      Theme.box(ubX, ubY, ubW, ubH, 4.5F, 1.2F, Theme.CARD_BORDER, Theme.PANEL);
      Draw.circle(ubX + 9.0F, ubY + ubH * 0.5F, 2.5F, -11870592);
      Draw.icon(IC_USER, ubX + 15.0F, ubY + (ubH - 10.0F) * 0.5F, 10.0F, 64, Theme.ACCENT_A);
      Draw.text(user, ubX + 28.0F, ubY + (ubH - 9.0F) * 0.5F, Theme.TEXT, true);
      String actStr = I18n.t("Active") + ": " + Modules.enabledCount() + "/" + Modules.ALL.size();
      this.modPillW = Draw.widthTabular(actStr, false) + 16.0F;
      this.modPillH = ubH;
      this.modPillX = ubX + ubW + 7.0F;
      this.modPillY = ubY;
      boolean modHov = hit(mouseX, mouseY, this.modPillX, this.modPillY, this.modPillW, this.modPillH);
      Theme.box(this.modPillX, this.modPillY, this.modPillW, this.modPillH, 4.5F, 1.2F, modHov ? Theme.ACCENT_A : Theme.CARD_BORDER, Theme.PANEL);
      Draw.textTabular(actStr, this.modPillX + 8.0F, this.modPillY + (this.modPillH - 9.0F) * 0.5F, modHov ? Theme.TEXT : Theme.TEXT_DIM, false);
      String clock = LocalTime.now().format(CLOCK_FMT);
      String foot = "zentrix dlc 1.8.1 · " + clock;
      float fw = Draw.widthTabular(foot, false);
      Draw.textTabular(foot, this.width - fw - 14.0F, this.height - 9.0F - 16.0F, Theme.TEXT_FAINT, false);
      Draw.setScale(prevS);
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() == 0 && this.client != null) {
         double mx = click.x();
         double my = click.y();

         for (int i = 0; i < 4; i++) {
            float by = this.btnStartY + i * (this.btnH + this.btnGap);
            if (hit(mx, my, this.btnX, by, this.btnW, this.btnH)) {
               switch (i) {
                  case 0:
                     this.client.setScreen(new SelectWorldScreen(this));
                     break;
                  case 1:
                     this.client.setScreen(new MultiplayerScreen(this));
                     break;
                  case 2:
                     this.client.setScreen(new OptionsScreen(this, this.client.options));
                     break;
                  case 3:
                     this.client.setScreen(new ClickGuiScreen(this));
               }

               return true;
            }
         }

         for (int i = 0; i < 4; i++) {
            float cx = this.btnX + i * (this.chipW + this.chipGap);
            if (hit(mx, my, cx, this.chipY, this.chipW, this.chipH)) {
               switch (i) {
                  case 0:
                     UiState.light = !UiState.light;
                     Theme.sync();
                     Config.save();
                     break;
                  case 1:
                     Modules.ACCENT_PALETTE.index = (Modules.ACCENT_PALETTE.index + 1) % Modules.ACCENT_PALETTE.options.size();
                     Theme.sync();
                     Config.save();
                     break;
                  case 2:
                     I18n.set(I18n.ru() ? I18n.Lang.EN : I18n.Lang.RU);
                     Config.save();
                     break;
                  case 3:
                     this.client.scheduleStop();
               }

               return true;
            }
         }

         if (hit(mx, my, this.modPillX, this.modPillY, this.modPillW, this.modPillH)) {
            this.client.setScreen(new ClickGuiScreen(this));
            return true;
         } else {
            return super.mouseClicked(click, doubled);
         }
      } else {
         return super.mouseClicked(click, doubled);
      }
   }

   public boolean keyPressed(KeyInput input) {
      if (input.key() == 344 && this.client != null) {
         this.client.setScreen(new ClickGuiScreen(this));
         return true;
      } else {
         return super.keyPressed(input);
      }
   }

   private static boolean hit(double mx, double my, float x, float y, float w, float h) {
      return mx >= x && my >= y && mx <= x + w && my <= y + h;
   }
}
