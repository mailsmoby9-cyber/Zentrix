package dev.zentrix.ui;

import dev.zentrix.core.Config;
import dev.zentrix.core.I18n;
import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ZentrixPauseScreen extends Screen {
   private static final Identifier LOGO = Identifier.of("zentrix", "textures/gui/logo.png");
   private static final Identifier IC_PLAY = Identifier.of("zentrix", "textures/gui/icons/play.png");
   private static final Identifier IC_CLIENT = Identifier.of("zentrix", "textures/gui/icons/client.png");
   private static final Identifier IC_SETTINGS = Identifier.of("zentrix", "textures/gui/icons/settings.png");
   private static final Identifier IC_TROPHY = Identifier.of("zentrix", "textures/gui/icons/trophy.png");
   private static final Identifier IC_GLOBE = Identifier.of("zentrix", "textures/gui/icons/globe.png");
   private static final Identifier IC_POWER = Identifier.of("zentrix", "textures/gui/icons/power.png");
   private static final Identifier IC_SUN = Identifier.of("zentrix", "textures/gui/icons/sun.png");
   private static final Identifier IC_MOON = Identifier.of("zentrix", "textures/gui/icons/moon.png");
   private static final Identifier IC_WORLD = Identifier.of("zentrix", "textures/gui/icons/world.png");
   private final float[] hover = new float[8];
   private float openAnim = 0.0F;
   private long lastNs = 0L;
   private final float[][] rects = new float[8][4];

   public ZentrixPauseScreen() {
      super(Text.literal("Game Menu"));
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
      this.openAnim = anim ? Math.min(1.0F, this.openAnim + dt * 3.0F) : 1.0F;
      MenuThemeRenderer.renderBackdrop(ctx, this.width, this.height, true, mouseX, mouseY);
      Theme.sync();
      float prevS = Draw.S;
      Draw.setScale(1.0F);
      Draw.begin(ctx, this.textRenderer);
      Draw.origin(0.0F, 0.0F);
      Draw.lowFx(!anim);
      boolean singleplayer = this.client != null && this.client.isInSingleplayer();
      float panelW = Math.min(284.0F, this.width - 28.0F);
      float pad = 14.0F;
      float fullW = panelW - pad * 2.0F;
      float gap = 6.5F;
      float halfW = (fullW - gap) * 0.5F;
      float rowH = 30.0F;
      float headerH = 54.0F;
      float panelH = headerH + rowH * 5.0F + gap * 4.0F + 18.0F;
      float px = (this.width - panelW) * 0.5F;
      float py = (this.height - panelH) * 0.5F;
      float p = Ease.outExpo(this.openAnim);
      float slideY = (1.0F - p) * 10.0F;
      float prevA = Draw.alpha(p);
      Draw.rrect(px - 4.0F, py + slideY - 2.0F, panelW + 8.0F, panelH + 8.0F, 10.0F, Colors.withAlpha(-16777216, UiState.light ? 24 : 78));
      Theme.box(px, py + slideY, panelW, panelH, 8.0F, 1.5F, Theme.CARD_BORDER, Theme.PANEL);
      Draw.hGrad(
         px + 12.0F, py + slideY + 1.4F, panelW - 24.0F, 1.3F, Colors.withAlpha(Theme.ACCENT_B, 24), Colors.withAlpha(Theme.ACCENT_A, UiState.light ? 82 : 98)
      );
      Draw.icon(LOGO, px + pad, py + slideY + 14.0F, 15.0F, 256, Theme.ACCENT_A);
      Draw.text(I18n.t("Game Menu"), px + pad + 21.0F, py + slideY + 16.5F, Theme.TEXT, true);
      int fps = this.client != null ? this.client.getCurrentFps() : 0;
      int ping = this.getPing();
      String statTag = fps + " fps" + (singleplayer ? "" : " · " + ping + " ms");
      float swTag = Draw.widthTabular(statTag, false);
      Draw.textTabular(statTag, px + panelW - pad - swTag, py + slideY + 17.0F, Theme.TEXT_FAINT, false);
      String worldLbl = singleplayer
         ? I18n.t("Singleplayer")
         : (this.client != null && this.client.getCurrentServerEntry() != null ? this.client.getCurrentServerEntry().address : I18n.t("Multiplayer"));
      String sub = Draw.fit(worldLbl, fullW - 70.0F, false) + " · " + Modules.enabledCount() + " ON";
      Draw.text(sub, px + pad, py + slideY + 34.0F, Theme.TEXT_MUTED, false);
      Draw.fill(px + pad, py + slideY + headerH - 7.0F, fullW, 1.1F, Theme.CARD_BORDER);
      float y0 = py + slideY + headerH;
      this.setRect(0, px + pad, y0, fullW, rowH);
      this.setRect(1, px + pad, y0 + (rowH + gap), fullW, rowH);
      this.setRect(2, px + pad, y0 + (rowH + gap) * 2.0F, halfW, rowH);
      this.setRect(3, px + pad + halfW + gap, y0 + (rowH + gap) * 2.0F, halfW, rowH);
      this.setRect(4, px + pad, y0 + (rowH + gap) * 3.0F, halfW, rowH);
      this.setRect(5, px + pad + halfW + gap, y0 + (rowH + gap) * 3.0F, halfW, rowH);
      float quitW = fullW - 78.0F - gap;
      this.setRect(7, px + pad, y0 + (rowH + gap) * 4.0F, quitW, rowH);
      this.setRect(6, px + pad + quitW + gap, y0 + (rowH + gap) * 4.0F, 78.0F, rowH);
      String[] labels = new String[]{
         I18n.t("Back to Game"),
         I18n.t("Client GUI"),
         I18n.t("Advancements"),
         I18n.t("Statistics"),
         I18n.t("Options"),
         singleplayer ? I18n.t("Open to LAN") : I18n.t(Modules.ACCENT_PALETTE.current()),
         UiState.light ? I18n.t("Light") : I18n.t("Dark"),
         singleplayer ? I18n.t("Save & Quit") : I18n.t("Disconnect")
      };
      Identifier[] icons = new Identifier[]{
         IC_PLAY, IC_CLIENT, IC_TROPHY, IC_WORLD, IC_SETTINGS, singleplayer ? IC_GLOBE : null, UiState.light ? IC_SUN : IC_MOON, IC_POWER
      };

      for (int i = 0; i < 8; i++) {
         float[] r = this.rects[i];
         boolean hov = hit(mouseX, mouseY, r[0], r[1], r[2], r[3]);
         this.hover[i] = anim ? Ease.step(this.hover[i], hov ? 1.0F : 0.0F, dt * 15.0F) : (hov ? 1.0F : 0.0F);
         float hv = this.hover[i];
         boolean danger = i == 7;
         boolean primary = i == 0;
         int bg = primary ? Colors.lerp(Theme.CARD_HOVER, Theme.ACCENT_A, hv * 0.2F) : Colors.lerp(Theme.CARD, Theme.CARD_HOVER, hv);
         int border = danger
            ? Colors.lerp(Theme.CARD_BORDER, -495247, hv * 0.85F)
            : Colors.lerp(primary ? Colors.withAlpha(Theme.ACCENT_A, 96) : Theme.CARD_BORDER, Theme.ACCENT_A, hv * 0.78F);
         Theme.box(r[0], r[1], r[2], r[3], 5.0F, 1.3F, border, bg);
         if (hv > 0.02F) {
            float barH = (r[3] - 8.0F) * hv;
            int barCol = danger ? -495247 : Theme.ACCENT_A;
            Draw.rrect(r[0] + 2.3F, r[1] + (r[3] - barH) * 0.5F, 2.0F, barH, 1.0F, Colors.withAlpha(barCol, Math.round(hv * 235.0F)));
         }

         int txtCol = danger ? Colors.lerp(Theme.TEXT_DIM, -495247, hv) : Colors.lerp(Theme.TEXT_DIM, Theme.TEXT, primary ? 0.65F + hv * 0.35F : hv);
         int icCol = danger ? Colors.lerp(Theme.TEXT_MUTED, -495247, hv) : Colors.lerp(Theme.TEXT_MUTED, Theme.ACCENT_A, 0.35F + hv * 0.65F);
         float icSz = 11.0F;
         String lbl = Draw.fit(labels[i], r[2] - 28.0F, primary);
         float tw = Draw.width(lbl, primary);
         if (i == 5 && !singleplayer) {
            float sx = r[0] + (r[2] - (12.0F + tw)) * 0.5F;
            Draw.circle(sx + 3.5F, r[1] + r[3] * 0.5F, 3.3F, Theme.ACCENT_A);
            Draw.text(lbl, sx + 12.0F, r[1] + (r[3] - 9.0F) * 0.5F, txtCol, false);
         } else {
            float sx = r[0] + (r[2] - (icSz + 6.0F + tw)) * 0.5F;
            Draw.icon(icons[i], sx, r[1] + (r[3] - icSz) * 0.5F, icSz, 64, icCol);
            Draw.text(lbl, sx + icSz + 6.0F, r[1] + (r[3] - 9.0F) * 0.5F, txtCol, primary);
         }
      }

      Draw.restore(prevA);
      Draw.setScale(prevS);
   }

   private int getPing() {
      if (this.client != null && this.client.getNetworkHandler() != null && this.client.player != null) {
         PlayerListEntry e = this.client.getNetworkHandler().getPlayerListEntry(this.client.player.getUuid());
         return e != null ? Math.max(0, e.getLatency()) : 0;
      } else {
         return 0;
      }
   }

   private void setRect(int idx, float x, float y, float w, float h) {
      this.rects[idx][0] = x;
      this.rects[idx][1] = y;
      this.rects[idx][2] = w;
      this.rects[idx][3] = h;
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() == 0 && this.client != null) {
         double mx = click.x();
         double my = click.y();
         boolean singleplayer = this.client.isInSingleplayer();

         for (int i = 0; i < 8; i++) {
            float[] r = this.rects[i];
            if (hit(mx, my, r[0], r[1], r[2], r[3])) {
               switch (i) {
                  case 0:
                     this.client.setScreen(null);
                     this.client.mouse.lockCursor();
                     break;
                  case 1:
                     this.client.setScreen(new ClickGuiScreen(this));
                     break;
                  case 2:
                     if (this.client.player != null) {
                        this.client.setScreen(new AdvancementsScreen(this.client.player.networkHandler.getAdvancementHandler(), this));
                     }
                     break;
                  case 3:
                     if (this.client.player != null) {
                        this.client.setScreen(new StatsScreen(this, this.client.player.getStatHandler()));
                     }
                     break;
                  case 4:
                     this.client.setScreen(new OptionsScreen(this, this.client.options));
                     break;
                  case 5:
                     if (singleplayer) {
                        this.client.setScreen(new OpenToLanScreen(this));
                     } else {
                        Modules.ACCENT_PALETTE.index = (Modules.ACCENT_PALETTE.index + 1) % Modules.ACCENT_PALETTE.options.size();
                        Theme.sync();
                        Config.save();
                     }
                     break;
                  case 6:
                     UiState.light = !UiState.light;
                     Theme.sync();
                     Config.save();
                     break;
                  case 7:
                     // Full vanilla quit flow: disconnect(Text) closes the connection (the
                     // integrated server then saves and stops), shows the saving screen and
                     // finally the title screen. Calling disconnectWithSavingScreen() alone
                     // left the client waiting on the server forever ("Saving world..." hang).
                     this.client.disconnect(ClientWorld.QUITTING_MULTIPLAYER_TEXT);
               }

               return true;
            }
         }

         return super.mouseClicked(click, doubled);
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
