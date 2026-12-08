package dev.zentrix.ui;

import dev.zentrix.core.Account;
import dev.zentrix.core.Auth;
import dev.zentrix.core.Config;
import dev.zentrix.core.I18n;
import dev.zentrix.core.Modules;
import dev.zentrix.core.Session;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class AuthScreen extends Screen {
   private static final Identifier LOGO = Identifier.of("zentrix", "textures/gui/logo.png");
   private static final Identifier PLAY = Identifier.of("zentrix", "textures/gui/icons/play.png");
   private static final Identifier AUTH_BG = Identifier.of("zentrix", "textures/gui/auth_bg.png");
   private static final Identifier AUTH_GLOW = Identifier.of("zentrix", "textures/gui/auth_glow.png");
   private static final int WHITE = -1;
   private static final String[] DOTS = new String[]{".", "..", "..."};
   private final AuthScreen.Mode mode;
   private final TextField user = new TextField(16, TextField.NAME, false);
   private final TextField pass = new TextField(32, TextField.ANY, true);
   private final TextField invite = new TextField(16, TextField.ANY, true);
   private TextField focus;
   private float time;
   private float intro;
   private float shake;
   private float errT;
   private float leaveT;
   private float press;
   private float dw;
   private float dh;
   private double mxL;
   private double myL;
   private boolean leaving;
   private Screen next;
   private CompletableFuture<Auth.Check> pendingReg;
   private CompletableFuture<Boolean> pendingVerify;
   private String error = "";
   private long lastNs = System.nanoTime();
   private Dust dust;
   private final Anim buttonHov = new Anim(0.0F, 14.0F);
   private final Anim langHov = new Anim(0.0F, 16.0F);
   private String cachedName = "";
   private int nameTotalCp;
   private int lastShownCp = -1;
   private String lastTyped = "";
   private final float[] rUser = new float[4];
   private final float[] rPass = new float[4];
   private final float[] rInvite = new float[4];
   private final float[] rButton = new float[4];
   private final float[] rLang = new float[4];

   private AuthScreen(AuthScreen.Mode mode) {
      super(Text.literal("zentrix"));
      Draw.setScale(Modules.hudScale());
      this.mode = mode;
      if (mode == AuthScreen.Mode.REGISTER) {
         this.focus = this.user;
      } else if (mode == AuthScreen.Mode.VERIFY) {
         this.focus = this.pass;
      }
   }

   public static AuthScreen register() {
      return new AuthScreen(AuthScreen.Mode.REGISTER);
   }

   public static AuthScreen verify() {
      return new AuthScreen(AuthScreen.Mode.VERIFY);
   }

   public static AuthScreen welcome() {
      return new AuthScreen(AuthScreen.Mode.WELCOME);
   }

   protected void init() {
      this.dw = this.width / Draw.S;
      this.dh = this.height / Draw.S;
      this.dust = new Dust(70, 11L, this.dw, this.dh);
      this.cachedName = Account.user();
      this.nameTotalCp = this.cachedName.codePointCount(0, this.cachedName.length());
      this.lastShownCp = -1;
      this.lastTyped = "";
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
      float dt = Math.min(0.05F, (float)(now - this.lastNs) / 1.0E9F);
      this.lastNs = now;
      this.time += dt;
      this.intro += dt;
      this.shake = Math.max(0.0F, this.shake - dt * 2.2F);
      this.errT = Math.max(0.0F, this.errT - dt);
      this.press = Math.max(0.0F, this.press - dt * 3.0F);
      if (this.leaving) {
         this.leaveT += dt;
         if (this.leaveT >= 0.5F) {
            this.client.setScreen((Screen)(this.next != null ? this.next : new TitleScreen()));
            return;
         }
      }

      if (this.pendingReg != null && this.pendingReg.isDone()) {
         Auth.Check done = this.pendingReg.getNow(Auth.Check.SAVE);
         this.pendingReg = null;
         this.handleRegister(done);
      }

      if (this.pendingVerify != null && this.pendingVerify.isDone()) {
         boolean ok = this.pendingVerify.getNow(Boolean.FALSE);
         this.pendingVerify = null;
         this.handleVerify(ok);
      }

      Theme.update(0.0F);
      Draw.begin(ctx, this.textRenderer);
      Draw.lowFx(false);
      this.dw = this.width / Draw.S;
      this.dh = this.height / Draw.S;
      this.mxL = mouseX / Draw.S;
      this.myL = mouseY / Draw.S;
      this.dust.step(dt, this.time, this.dw, this.dh);
      this.drawBackground();
      float fade = this.leaving ? 1.0F - Ease.inOutCubic(this.leaveT / 0.5F) : Ease.outCubic(this.intro / 0.8F);
      float prev = Draw.alpha(fade);
      switch (this.mode) {
         case REGISTER:
            this.drawRegister(dt);
            break;
         case VERIFY:
            this.drawVerify(dt);
            break;
         case WELCOME:
            this.drawWelcome(dt);
      }

      this.drawLangButton(dt);
      Draw.restore(prev);
   }

   private void drawBackground() {
      int w = this.width;
      int h = this.height;
      Draw.texPx(AUTH_BG, 0, 0, w, h, 4, 256, -1);
      float pulse = 0.5F + 0.5F * (float)Math.sin(this.time * 1.3F);
      float rx = w * 0.62F * (0.96F + 0.04F * pulse);
      float ry = rx * 0.72F;
      int gw = Math.max(2, Math.round(rx * 2.0F));
      int gh = Math.max(2, Math.round(ry * 2.0F));
      Draw.texPx(AUTH_GLOW, Math.round(w * 0.5F - gw * 0.5F), Math.round(h * 0.4F - gh * 0.5F), gw, gh, 256, 256, -1);

      for (int i = 0; i < this.dust.n; i++) {
         float a = this.dust.alpha(i, this.dh);
         if (a > 0.01F) {
            Draw.fill(this.dust.x(i), this.dust.y(i), this.dust.size(i), this.dust.size(i), Colors.scaleAlpha(-1, 0.55F * a));
         }
      }
   }

   private void drawLogo(float cx, float cy, float size) {
      float bob = (float)Math.sin(this.time * 1.5F) * 2.5F;
      float pulse = 0.5F + 0.5F * (float)Math.sin(this.time * 2.2F);
      cy += bob;
      Draw.ellipse(cx, cy, size * 1.0F, size * 1.0F, Colors.withAlpha(-1, 14 + (int)(pulse * 16.0F)));
      Draw.ellipse(cx, cy, size * 0.72F, size * 0.72F, Colors.withAlpha(-1, 18));
      Draw.icon(LOGO, cx - size / 2.0F, cy - size / 2.0F, size, 256, Colors.scaleAlpha(-1, 0.9F + pulse * 0.1F));
      float r = size * 0.64F;
      float baseAng = this.time * 1.3F;

      for (int k = 0; k < 3; k++) {
         float kAng = baseAng + k * (float) (Math.PI * 2.0 / 3.0);

         for (int t = 0; t < 4; t++) {
            float ang = kAng - t * 0.14F;
            Draw.fill(cx + (float)Math.cos(ang) * r - 1.0F, cy + (float)Math.sin(ang) * r - 1.0F, 2.0F, 2.0F, Colors.withAlpha(-1, 192 - t * 56));
         }
      }
   }

   private float stag(int i) {
      return Ease.outCubic((this.intro - 0.1F * i) / 0.6F);
   }

   private void drawRegister(float dt) {
      float pw = Math.min(300.0F, this.dw - 24.0F);
      float x = (this.dw - pw) / 2.0F;
      float titleH = 40.0F;
      float c1H = 112.0F;
      float gap1 = 10.0F;
      float c2H = 64.0F;
      float gap2 = 8.0F;
      float msgH = 12.0F;
      float gap3 = 6.0F;
      float btnH = 34.0F;
      float logoH = 62.0F;
      float total = titleH + c1H + gap1 + c2H + gap2 + msgH + gap3 + btnH;
      boolean showLogo = this.dh >= total + logoH + 20.0F;
      if (showLogo) {
         total += logoH;
      }

      float y = Math.max(6.0F, (this.dh - total) / 2.0F);
      float sx = (float)Math.sin(this.time * 50.0F) * 7.0F * this.shake * this.shake;
      if (showLogo) {
         float s = this.stag(0);
         float p = Draw.alpha(s);
         this.drawLogo(this.dw / 2.0F, y + 26.0F - (1.0F - s) * 10.0F, 46.0F);
         Draw.restore(p);
         y += logoH;
      }

      float s1 = this.stag(1);
      float p1 = Draw.alpha(s1);
      float ty = y + (1.0F - s1) * 14.0F;
      Draw.textScaled(I18n.t("Registration"), this.dw / 2.0F + sx, ty, -1, true, 1.6F);
      Draw.textCentered(I18n.t("Create your zentrix account"), this.dw / 2.0F + sx, ty + 24.0F, Theme.TEXT_FAINT, false);
      Draw.restore(p1);
      y += titleH;
      float s2 = this.stag(2);
      float p2 = Draw.alpha(s2);
      float cy1 = y + (1.0F - s2) * 18.0F;
      float cx = x + sx;
      this.panel(cx, cy1, pw, c1H, false);
      Draw.text(I18n.t("Username"), cx + 14.0F, cy1 + 12.0F, Theme.TEXT_DIM, true);
      this.field(this.user, "Username", this.rUser, cx + 12.0F, cy1 + 26.0F, pw - 24.0F, 28.0F, dt);
      Draw.text(I18n.t("Password"), cx + 14.0F, cy1 + 64.0F, Theme.TEXT_DIM, true);
      this.field(this.pass, "Password", this.rPass, cx + 12.0F, cy1 + 78.0F, pw - 24.0F, 28.0F, dt);
      Draw.restore(p2);
      y += c1H + gap1;
      float s3 = this.stag(4);
      float p3 = Draw.alpha(s3);
      float cy2 = y + (1.0F - s3) * 26.0F;
      this.panel(cx, cy2, pw, c2H, true);
      Draw.text(I18n.t("Invitation"), cx + 18.0F, cy2 + 12.0F, Theme.TEXT_DIM, true);
      this.field(this.invite, "Invitation code", this.rInvite, cx + 12.0F, cy2 + 26.0F, pw - 24.0F, 28.0F, dt);
      Draw.restore(p3);
      y += c2H + gap2;
      if (!this.error.isEmpty() && this.errT > 0.0F) {
         Draw.textCentered(
            Draw.fit(I18n.t(this.error), pw, true), this.dw / 2.0F + sx, y, Colors.scaleAlpha(-1, Ease.clamp(this.errT / 0.6F, 0.0F, 1.0F)), true
         );
      }

      y += msgH + gap3;
      float s4 = this.stag(5);
      float p4 = Draw.alpha(s4);
      String btnLabel = this.pendingReg != null ? DOTS[(int)(this.time * 3.0F) % 3] : I18n.t("Create account");
      this.bigButton(btnLabel, x, y + (1.0F - s4) * 14.0F, pw, btnH, this.rButton, 1.0F, false, dt);
      Draw.restore(p4);
   }

   private void drawVerify(float dt) {
      float pw = Math.min(300.0F, this.dw - 24.0F);
      float x = (this.dw - pw) / 2.0F;
      float logoH = 66.0F;
      float titleH = 42.0F;
      float cardH = 96.0F;
      float gap1 = 10.0F;
      float msgH = 12.0F;
      float gap2 = 8.0F;
      float btnH = 36.0F;
      float total = titleH + cardH + gap1 + msgH + gap2 + btnH;
      boolean showLogo = this.dh >= total + logoH + 20.0F;
      if (showLogo) {
         total += logoH;
      }

      float y = Math.max(8.0F, (this.dh - total) / 2.0F);
      float sx = (float)Math.sin(this.time * 50.0F) * 7.0F * this.shake * this.shake;
      if (showLogo) {
         float s = this.stag(0);
         float p = Draw.alpha(s);
         this.drawLogo(this.dw / 2.0F, y + 28.0F - (1.0F - s) * 10.0F, 48.0F);
         Draw.restore(p);
         y += logoH;
      }

      float s1 = this.stag(1);
      float p1 = Draw.alpha(s1);
      float ty = y + (1.0F - s1) * 14.0F;
      Draw.textScaled(I18n.t("Verify password"), this.dw / 2.0F + sx, ty, -1, true, 1.55F);
      Draw.textCentered(I18n.t("Enter your registration password"), this.dw / 2.0F + sx, ty + 24.0F, Theme.TEXT_FAINT, false);
      Draw.restore(p1);
      y += titleH;
      float s2 = this.stag(2);
      float p2 = Draw.alpha(s2);
      float cy1 = y + (1.0F - s2) * 18.0F;
      float cx = x + sx;
      this.panel(cx, cy1, pw, cardH, true);
      Draw.text(I18n.t("Account"), cx + 18.0F, cy1 + 12.0F, Theme.TEXT_FAINT, false);
      Draw.text(
         Draw.fit(Account.user(), pw - 110.0F, true), cx + pw - 14.0F - Draw.width(Draw.fit(Account.user(), pw - 110.0F, true), true), cy1 + 12.0F, -1, true
      );
      Draw.fill(cx + 14.0F, cy1 + 28.0F, pw - 28.0F, 1.0F, Theme.DIVIDER);
      Draw.text(I18n.t("Password"), cx + 18.0F, cy1 + 38.0F, Theme.TEXT_DIM, true);
      this.field(this.pass, "Password", this.rPass, cx + 14.0F, cy1 + 54.0F, pw - 28.0F, 28.0F, dt);
      Draw.restore(p2);
      y += cardH + gap1;
      if (!this.error.isEmpty() && this.errT > 0.0F) {
         Draw.textCentered(
            Draw.fit(I18n.t(this.error), pw, true), this.dw / 2.0F + sx, y, Colors.scaleAlpha(-1, Ease.clamp(this.errT / 0.6F, 0.0F, 1.0F)), true
         );
      }

      y += msgH + gap2;
      float s3 = this.stag(3);
      float p3 = Draw.alpha(s3);
      String btnLabel = this.pendingVerify != null ? DOTS[(int)(this.time * 3.0F) % 3] : I18n.t("Continue");
      this.bigButton(btnLabel, x, y + (1.0F - s3) * 14.0F, pw, btnH, this.rButton, 1.0F, false, dt);
      Draw.restore(p3);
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

   private void field(TextField f, String placeholderKey, float[] rect, float x, float y, float w, float h, float dt) {
      rect[0] = x;
      rect[1] = y;
      rect[2] = w;
      rect[3] = h;
      f.draw(x, y, w, h, I18n.t(placeholderKey), this.focus == f, this.time, dt);
   }

   private void drawWelcome(float dt) {
      float cx = this.dw / 2.0F;
      String name = this.cachedName;
      float total = 258.0F;
      float y = Math.max(6.0F, (this.dh - total) / 2.0F);
      float s0 = this.stag(0);
      float p0 = Draw.alpha(s0);
      float pop = Ease.outBack(Ease.clamp(this.intro / 0.9F, 0.0F, 1.0F));
      this.drawLogo(cx, y + 36.0F, 68.0F * (0.7F + 0.3F * pop));
      Draw.restore(p0);
      y += 88.0F;
      float s1 = this.stag(2);
      float p1 = Draw.alpha(s1);
      Draw.textScaled(I18n.t("Welcome back"), cx, y + (1.0F - s1) * 14.0F, -1, true, 2.0F);
      Draw.restore(p1);
      y += 40.0F;
      float baseNameW = Math.max(1.0F, Draw.width(name, true));
      float k = Math.min(2.6F, Math.max(1.0F, (this.dw - 40.0F) / baseNameW));
      float fullW = baseNameW * k;
      int shown = (int)Ease.clamp((this.intro - 0.9F) * 14.0F, 0.0F, this.nameTotalCp);
      if (shown != this.lastShownCp) {
         this.lastShownCp = shown;
         this.lastTyped = shown <= 0 ? "" : name.substring(0, name.offsetByCodePoints(0, shown));
      }

      String typed = this.lastTyped;
      float pulse = 0.5F + 0.5F * (float)Math.sin(this.time * 2.4F);
      float s2 = Ease.outCubic((this.intro - 0.8F) / 0.4F);
      float p2 = Draw.alpha(s2);
      Draw.ellipse(cx, y + 14.0F, fullW / 2.0F + 30.0F, 22.0F, Colors.withAlpha(-1, 10 + (int)(pulse * 8.0F)));
      float tw = typed.isEmpty() ? 0.0F : Draw.width(typed, true) * k;
      if (!typed.isEmpty()) {
         Draw.textScaled(typed, cx - fullW / 2.0F + tw / 2.0F, y, -1, true, k);
      }

      if (shown < this.nameTotalCp || (int)(this.time * 2.0F) % 2 == 0) {
         Draw.fill(cx - fullW / 2.0F + tw + 2.0F, y + 1.0F, 1.5F, 8.5F * k, Colors.withAlpha(-1, shown < this.nameTotalCp ? 224 : 112));
      }

      Draw.hGrad(cx - fullW / 2.0F, y + 8.5F * k + 6.0F, fullW * Ease.outCubic((this.intro - 1.0F) / 0.9F), 2.0F, Theme.ACCENT_B, -1);
      Draw.restore(p2);
      y += 50.0F;
      float s3 = Ease.outCubic((this.intro - 1.1F) / 0.5F);
      float p3 = Draw.alpha(s3);
      Draw.textCentered("zentrix dlc", cx, y, Theme.TEXT_FAINT, true);
      Draw.restore(p3);
      y += 36.0F;
      float s4 = Ease.outBack((this.intro - 1.3F) / 0.6F);
      float p4 = Draw.alpha(Ease.clamp(s4, 0.0F, 1.0F));
      this.bigButton(I18n.t("Start"), cx - 80.0F, y + (1.0F - Ease.clamp(s4, 0.0F, 1.0F)) * 14.0F, 160.0F, 42.0F, this.rButton, 1.25F, true, dt);
      Draw.restore(p4);
   }

   private void bigButton(String label, float x, float y, float w, float h, float[] rect, float textK, boolean halo, float dt) {
      rect[0] = x;
      rect[1] = y;
      rect[2] = w;
      rect[3] = h;
      this.buttonHov.set(in(rect, this.mxL, this.myL) && !this.leaving ? 1.0F : 0.0F);
      this.buttonHov.step(dt);
      float hv = this.buttonHov.get();
      float pulse = 0.5F + 0.5F * (float)Math.sin(this.time * 2.6F);
      float cx = x + w / 2.0F;
      float cy = y + h / 2.0F;
      if (halo) {
         for (int i = 0; i < 2; i++) {
            float ph = (this.time * 0.7F + i * 0.5F) % 1.0F;
            Draw.ellipse(cx, cy, w * (0.55F + 0.45F * ph), h * (0.9F + 0.9F * ph), Colors.withAlpha(-1, Math.round((1.0F - ph) * 30.0F)));
         }
      }

      Draw.ellipse(cx, cy, w * 0.62F, h * 1.3F, Colors.withAlpha(-1, 16 + (int)(pulse * 14.0F) + (int)(hv * 22.0F)));
      float g = hv * 2.0F;
      Draw.rrect(x - g, y - g, w + g * 2.0F, h + g * 2.0F, h / 2.0F + g, Colors.lerp(-1907998, -1, hv));
      Draw.hGrad(x + h / 2.0F, y + 1.0F, w - h, 1.0F, Colors.withAlpha(-1, 0), Colors.withAlpha(-1, 255));
      if (this.press > 0.0F) {
         Draw.rrect(x - g, y - g, w + g * 2.0F, h + g * 2.0F, h / 2.0F + g, Colors.withAlpha(0, Math.round(this.press * 64.0F)));
      }

      if (halo) {
         float tw = Draw.width(label, true) * textK;
         Draw.icon(PLAY, cx - tw / 2.0F - 18.0F, cy - 7.0F, 14.0F, 64, Theme.ON_ACCENT);
         Draw.textScaled(label, cx + 8.0F, cy - 4.5F * textK, Theme.ON_ACCENT, true, textK);
      } else {
         Draw.textScaled(label, cx, cy - 4.5F * textK, Theme.ON_ACCENT, true, textK);
      }
   }

   private void drawLangButton(float dt) {
      float w = 36.0F;
      float h = 22.0F;
      float x = this.dw - w - 14.0F;
      float y = 12.0F;
      this.rLang[0] = x;
      this.rLang[1] = y;
      this.rLang[2] = w;
      this.rLang[3] = h;
      this.langHov.set(in(this.rLang, this.mxL, this.myL) && !this.leaving ? 1.0F : 0.0F);
      this.langHov.step(dt);
      float hv = this.langHov.get();
      Theme.box(x, y, w, h, 5.0F, 1.5F, Colors.lerp(Theme.CARD_BORDER, -1, hv * 0.7F), Colors.lerp(Theme.TRACK, Theme.CARD_HOVER, hv));
      Draw.textCentered(I18n.lang().code, x + w / 2.0F, y + (h - 9.0F) / 2.0F, Colors.lerp(Theme.TEXT_DIM, -1, hv), true);
   }

   private static boolean in(float[] r, double x, double y) {
      return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
   }

   private void fail(String key, TextField f) {
      this.error = key;
      this.errT = 4.0F;
      this.shake = 1.0F;
      this.focus = f;
   }

   private void submitRegister() {
      if (!this.leaving && this.pendingReg == null) {
         String n = this.user.text();
         String p = this.pass.text();
         String i = this.invite.text();
         this.pendingReg = CompletableFuture.<Auth.Check>supplyAsync(() -> Account.register(n, p, i)).exceptionally(e -> Auth.Check.SAVE);
      }
   }

   private void handleRegister(Auth.Check c) {
      switch (c) {
         case OK:
            Session.authenticated = true;
            Config.save();
            this.next = welcome();
            this.leaving = true;
            break;
         case NAME:
            this.fail("Name: 3 to 16 letters, digits or _", this.user);
            break;
         case PASSWORD:
            this.fail("Password: 4 to 32 characters", this.pass);
            break;
         case INVITE:
            this.invite.clear();
            this.fail("Wrong invitation code", this.invite);
            break;
         case SAVE:
            this.fail("Could not save the account", this.user);
      }
   }

   private void submitVerify() {
      if (!this.leaving && this.pendingVerify == null) {
         String p = this.pass.text();
         if (p.isEmpty()) {
            this.fail("Wrong password", this.pass);
         } else {
            this.pendingVerify = CompletableFuture.<Boolean>supplyAsync(() -> Account.verify(p)).exceptionally(e -> Boolean.FALSE);
         }
      }
   }

   private void handleVerify(boolean ok) {
      if (ok) {
         Account.onPasswordVerified();
         Session.authenticated = true;
         this.next = welcome();
         this.leaving = true;
      } else {
         this.pass.clear();
         this.fail("Wrong password", this.pass);
      }
   }

   private void start() {
      if (!this.leaving) {
         Session.authenticated = true;
         this.press = 1.0F;
         this.leaving = true;
      }
   }

   private void toggleLang() {
      I18n.set(I18n.ru() ? I18n.Lang.EN : I18n.Lang.RU);
      this.error = "";
      Config.save();
   }

   private void nextField() {
      if (this.mode == AuthScreen.Mode.VERIFY) {
         this.focus = this.pass;
      } else {
         this.focus = this.focus == this.user ? this.pass : (this.focus == this.pass ? this.invite : this.user);
      }
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (this.leaving) {
         return true;
      }

      double mx = click.x() / Draw.S;
      double my = click.y() / Draw.S;
      if (in(this.rLang, mx, my)) {
         this.toggleLang();
         return true;
      }

      if (this.mode == AuthScreen.Mode.WELCOME) {
         if (in(this.rButton, mx, my)) {
            this.start();
         }

         return true;
      } else if (this.mode == AuthScreen.Mode.VERIFY) {
         if (in(this.rButton, mx, my)) {
            this.press = 1.0F;
            this.submitVerify();
         } else if (in(this.rPass, mx, my)) {
            this.focus = this.pass;
         } else {
            this.focus = null;
         }

         return true;
      } else {
         if (in(this.rButton, mx, my)) {
            this.press = 1.0F;
            this.submitRegister();
         } else if (in(this.rUser, mx, my)) {
            this.focus = this.user;
         } else if (in(this.rPass, mx, my)) {
            this.focus = this.pass;
         } else if (in(this.rInvite, mx, my)) {
            this.focus = this.invite;
         } else {
            this.focus = null;
         }

         return true;
      }
   }

   public boolean keyPressed(KeyInput input) {
      int key = input.key();
      if (this.leaving) {
         return true;
      }

      if (this.mode == AuthScreen.Mode.WELCOME) {
         if (key == 257 || key == 335 || key == 32) {
            this.start();
         }

         return true;
      } else if (this.mode == AuthScreen.Mode.VERIFY) {
         if (key == 259) {
            if (this.focus != null) {
               this.focus.backspace();
            }
         } else if (key == 257 || key == 335) {
            this.press = 1.0F;
            this.submitVerify();
         }

         return true;
      } else {
         if (key == 258) {
            this.nextField();
         } else if (key == 259) {
            if (this.focus != null) {
               this.focus.backspace();
            }
         } else if (key == 257 || key == 335) {
            if (this.focus == this.invite) {
               this.submitRegister();
            } else {
               this.nextField();
            }
         }

         return true;
      }
   }

   public boolean charTyped(CharInput input) {
      if ((this.mode == AuthScreen.Mode.REGISTER || this.mode == AuthScreen.Mode.VERIFY) && !this.leaving && this.focus != null && input.isValidChar()) {
         input.asString().codePoints().forEach(cp -> this.focus.insert(cp));
         return true;
      } else {
         return true;
      }
   }

   public enum Mode {
      REGISTER,
      VERIFY,
      WELCOME;
   }
}
