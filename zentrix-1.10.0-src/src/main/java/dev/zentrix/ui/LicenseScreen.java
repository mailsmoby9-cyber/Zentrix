package dev.zentrix.ui;

import dev.zentrix.core.License;
import dev.zentrix.core.Session;
import java.util.Locale;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Экран активации: показывает код компьютера и поле для ключа.
 * Если ключ уже есть — показывает сколько осталось.
 */
public final class LicenseScreen extends Screen {
   private static final Identifier LOGO = Identifier.of("zentrix", "textures/gui/logo.png");
   private static final Identifier AUTH_BG = Identifier.of("zentrix", "textures/gui/auth_bg.png");
   private static final Identifier AUTH_GLOW = Identifier.of("zentrix", "textures/gui/auth_glow.png");
   private static final int WHITE = -1;

   private final TextField key = new TextField(40, TextField.ANY, false);
   private TextField focus;
   private float time;
   private float intro;
   private float shake;
   private float errT;
   private float leaveT;
   private boolean leaving;
   private String error = "";
   private long lastNs = System.nanoTime();
   private Dust dust;
   private final Anim buttonHov = new Anim(0.0F, 14.0F);
   private final float[] rKey = new float[4];
   private final float[] rButton = new float[4];
   private final float[] rCopy = new float[4];
   private boolean copied;

   public LicenseScreen() {
      super(Text.literal("zentrix"));
      Draw.setScale(0.85F);
   }

   protected void init() {
      this.dust = new Dust(60, 13L, this.width / Draw.S, this.height / Draw.S);
      this.lastNs = System.nanoTime();
   }

   public boolean shouldPause() {
      return false;
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      float dt = Math.min(0.05F, (float) (now - this.lastNs) / 1.0E9F);
      this.lastNs = now;
      this.time += dt;
      this.intro += dt;
      this.shake = Math.max(0.0F, this.shake - dt * 2.2F);
      this.errT = Math.max(0.0F, this.errT - dt);
      if (this.leaving) {
         this.leaveT += dt;
         if (this.leaveT >= 0.45F) {
            this.client.setScreen(new TitleScreen());
            return;
         }
      }

      Theme.update(0.0F);
      Draw.begin(ctx, this.textRenderer);
      Draw.lowFx(false);
      float dw = this.width / Draw.S;
      float dh = this.height / Draw.S;
      double mxL = mouseX / Draw.S;
      double myL = mouseY / Draw.S;
      this.dust.step(dt, this.time, dw, dh);
      this.drawBackground(ctx);
      float fade = this.leaving ? 1.0F - Ease.inOutCubic(this.leaveT / 0.45F) : Ease.outCubic(this.intro / 0.7F);
      float prev = Draw.alpha(fade);
      this.drawBody(dw, dh, mxL, myL, dt);
      Draw.restore(prev);
   }

   private void drawBackground(DrawContext ctx) {
      int w = this.width;
      int h = this.height;
      float dw = w / Draw.S;
      float dh = h / Draw.S;
      Draw.texPx(AUTH_BG, 0, 0, w, h, 4, 256, -1);
      float pulse = 0.5F + 0.5F * (float) Math.sin(this.time * 1.3F);
      float rx = w * 0.62F * (0.96F + 0.04F * pulse);
      float ry = rx * 0.72F;
      int gw = Math.max(2, Math.round(rx * 2.0F));
      int gh = Math.max(2, Math.round(ry * 2.0F));
      Draw.texPx(AUTH_GLOW, Math.round(w * 0.5F - gw * 0.5F), Math.round(h * 0.4F - gh * 0.5F), gw, gh, 256, 256, -1);
      for (int i = 0; i < this.dust.n; i++) {
         float a = this.dust.alpha(i, dh);
         if (a > 0.01F) {
            Draw.fill(this.dust.x(i), this.dust.y(i), this.dust.size(i), this.dust.size(i), Colors.scaleAlpha(-1, 0.55F * a));
         }
      }
   }

   private void drawBody(float dw, float dh, double mxL, double myL, float dt) {
      float pw = Math.min(320.0F, dw - 24.0F);
      float x = (dw - pw) / 2.0F;
      float logoH = 74.0F;
      float titleH = 44.0F;
      float cardH = 108.0F;
      float gap = 10.0F;
      float msgH = 12.0F;
      float btnH = 36.0F;
      float total = titleH + cardH + gap + msgH + gap + btnH;
      boolean showLogo = dh >= total + logoH + 16.0F;
      if (showLogo) {
         total += logoH;
      }
      float y = Math.max(6.0F, (dh - total) / 2.0F);
      float sx = (float) Math.sin(this.time * 50.0F) * 7.0F * this.shake * this.shake;

      if (showLogo) {
         float s = Ease.outCubic(this.intro / 0.6F);
         float p = Draw.alpha(s);
         float bob = (float) Math.sin(this.time * 1.5F) * 2.5F;
         Draw.ellipse(dw / 2.0F, y + 30.0F + bob, 40.0F, 40.0F, Colors.withAlpha(-1, 16));
         Draw.icon(LOGO, dw / 2.0F - 24.0F, y + 6.0F + bob, 48.0F, 256, -1);
         Draw.restore(p);
         y += logoH;
      }

      float s1 = Ease.outCubic((this.intro - 0.1F) / 0.6F);
      float p1 = Draw.alpha(s1);
      Draw.textScaled("Активация", dw / 2.0F + sx, y, -1, true, 1.6F);
      Draw.textCentered("zentrix dlc", dw / 2.0F + sx, y + 24.0F, Theme.TEXT_FAINT, false);
      Draw.restore(p1);
      y += titleH;

      float s2 = Ease.outCubic((this.intro - 0.2F) / 0.6F);
      float p2 = Draw.alpha(s2);
      float cx = x + sx;
      float cy = y + (1.0F - s2) * 16.0F;
      this.panel(cx, cy, pw, cardH, true);
      Draw.text("Код компьютера", cx + 18.0F, cy + 10.0F, Theme.TEXT_FAINT, false);
      String code = License.hwidDashed();
      float tw = Draw.width(code, true) * 1.35F;
      Draw.textScaled(code, cx + pw - 16.0F - tw / 2.0F, cy + 24.0F, -1, true, 1.35F);
      this.rCopy[0] = cx + pw - 66.0F;
      this.rCopy[1] = cy + 40.0F;
      this.rCopy[2] = 54.0F;
      this.rCopy[3] = 18.0F;
      Draw.fill(cx + 14.0F, cy + 50.0F, pw - 28.0F, 1.0F, Theme.DIVIDER);

      if (License.isActivated()) {
         Draw.text("Ключ", cx + 18.0F, cy + 62.0F, Theme.TEXT_FAINT, false);
         int left = License.daysLeft();
         String txt = License.days() >= 3650 ? "бессрочно" : left + " дн.";
         Draw.text(txt, cx + pw - 16.0F - Draw.width(txt, true), cy + 62.0F, WHITE, true);
         Draw.text("осталось", cx + 18.0F, cy + 78.0F, Theme.TEXT_DIM, false);
         String st = License.clockWentBack() ? "часы переведены назад" : "активен";
         Draw.text(st, cx + pw - 16.0F - Draw.width(st, false), cy + 78.0F, Theme.TEXT_DIM, false);
      } else {
         Draw.text("Ключ", cx + 18.0F, cy + 62.0F, Theme.TEXT_DIM, true);
         this.rKey[0] = cx + 14.0F;
         this.rKey[1] = cy + 76.0F;
         this.rKey[2] = pw - 28.0F;
         this.rKey[3] = 24.0F;
         this.key.draw(this.rKey[0], this.rKey[1], this.rKey[2], this.rKey[3], "ZX-XXXX-XXX-XXXXXXX", this.focus == this.key, this.time, dt);
      }
      Draw.restore(p2);
      y += cardH + gap;

      if (!this.error.isEmpty() && this.errT > 0.0F) {
         Draw.textCentered(Draw.fit(this.error, pw, true), dw / 2.0F + sx, y, Colors.scaleAlpha(-1, Ease.clamp(this.errT / 0.6F, 0.0F, 1.0F)), true);
      }
      y += msgH + gap;

      float s3 = Ease.outCubic((this.intro - 0.35F) / 0.6F);
      float p3 = Draw.alpha(s3);
      this.button(License.isActivated() ? "Продолжить" : "Активировать", x, y + (1.0F - s3) * 12.0F, pw, btnH, mxL, myL, dt);
      Draw.restore(p3);

      Draw.textCentered("ключ выдаёт владелец мода", dw / 2.0F, dh - 14.0F, Theme.TEXT_FAINT, false);
   }

   private void panel(float x, float y, float w, float h, boolean accentBar) {
      Draw.rrect(x - 4.0F, y - 2.0F, w + 8.0F, h + 8.0F, 14.0F, Colors.withAlpha(0, 48));
      Draw.rrect(x, y, w, h, 12.0F, Theme.CARD_BORDER);
      Draw.rrect(x + 1.0F, y + 1.0F, w - 2.0F, h - 2.0F, 11.0F, Theme.CARD);
      Draw.hGrad(x + 14.0F, y + 1.0F, w - 28.0F, 1.0F, Colors.withAlpha(-1, 0), Colors.withAlpha(-1, 96));
      if (accentBar) {
         Draw.rrect(x + 8.0F, y + 12.0F, 3.0F, h - 24.0F, 1.5F, -1);
      }
   }

   private void button(String label, float x, float y, float w, float h, double mx, double my, float dt) {
      this.rButton[0] = x;
      this.rButton[1] = y;
      this.rButton[2] = w;
      this.rButton[3] = h;
      boolean hov = mx >= x && mx < x + w && my >= y && my < y + h && !this.leaving;
      this.buttonHov.set(hov ? 1.0F : 0.0F);
      this.buttonHov.step(dt);
      float hv = this.buttonHov.get();
      float pulse = 0.5F + 0.5F * (float) Math.sin(this.time * 2.6F);
      float cx = x + w / 2.0F;
      float cy = y + h / 2.0F;
      Draw.ellipse(cx, cy, w * 0.62F, h * 1.3F, Colors.withAlpha(-1, 16 + (int) (pulse * 14.0F) + (int) (hv * 22.0F)));
      float g = hv * 2.0F;
      Draw.rrect(x - g, y - g, w + g * 2.0F, h + g * 2.0F, h / 2.0F + g, Colors.lerp(-1907998, -1, hv));
      Draw.hGrad(x + h / 2.0F, y + 1.0F, w - h, 1.0F, Colors.withAlpha(-1, 0), Colors.withAlpha(-1, 255));
      Draw.textScaled(label, cx, cy - 4.5F, Theme.ON_ACCENT, true, 1.15F);
   }

   private void fail(String msg) {
      this.error = msg;
      this.errT = 4.0F;
      this.shake = 1.0F;
   }

   private void submit() {
      if (this.leaving) {
         return;
      }
      if (License.isActivated() && !License.isExpired()) {
         Session.authenticated = false;
         Session.greeted = false;
         this.leaving = true;
         return;
      }
      String typed = this.key.text().trim();
      if (typed.isEmpty()) {
         this.fail("Вставь ключ");
         this.focus = this.key;
         return;
      }
      String err = License.activate(typed);
      if (err == null) {
         // возвращаем гейт в исходное состояние, чтобы дальше показался вход в аккаунт
         Session.authenticated = false;
         Session.greeted = false;
         this.error = "";
         this.leaving = true;
      } else {
         this.key.clear();
         this.fail(err);
         this.focus = this.key;
      }
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (this.leaving) {
         return true;
      }
      double mx = click.x() / Draw.S;
      double my = click.y() / Draw.S;
      if (in(this.rButton, mx, my)) {
         this.submit();
         return true;
      }
      if (in(this.rCopy, mx, my)) {
         this.client.keyboard.setClipboard(License.hwidDashed());
         this.copied = true;
         return true;
      }
      if (!License.isActivated() && in(this.rKey, mx, my)) {
         this.focus = this.key;
         return true;
      }
      this.focus = null;
      return true;
   }

   public boolean keyPressed(KeyInput input) {
      int k = input.key();
      if (this.leaving) {
         return true;
      }
      if (k == 259) {
         if (this.focus != null) {
            this.focus.backspace();
         }
      } else if (k == 257 || k == 335) {
         this.submit();
      } else if (k == 86 && (input.modifiers() & 2) != 0) {
         String clip = this.client.keyboard.getClipboard();
         if (clip != null && this.focus != null) {
            this.focus.set(clip.trim());
         }
      }
      return true;
   }

   public boolean charTyped(CharInput input) {
      if (!this.leaving && this.focus != null && input.isValidChar()) {
         input.asString().codePoints().forEach(cp -> this.focus.insert(cp));
      }
      return true;
   }

   private static boolean in(float[] r, double x, double y) {
      return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
   }

   private static String upper(String s) {
      return s == null ? "" : s.toUpperCase(Locale.ROOT);
   }
}
