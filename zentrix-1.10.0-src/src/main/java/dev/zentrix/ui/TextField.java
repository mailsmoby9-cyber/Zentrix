package dev.zentrix.ui;

public final class TextField {
   public static final TextField.Filter ANY = cp -> cp >= 32 && cp != 127;
   public static final TextField.Filter NAME = cp -> Character.isLetterOrDigit(cp) || cp == 95;
   public static final TextField.Filter LABEL = cp -> Character.isLetterOrDigit(cp) || cp == 32 || cp == 45 || cp == 95;
   public static final TextField.Filter NUMBER = cp -> cp >= 48 && cp <= 57 || cp == 45;
   public final int maxLen;
   public final boolean mask;
   private final TextField.Filter filter;
   private String text = "";
   public Runnable onChange;
   public Runnable onEnter;
   public final Anim focus = new Anim(0.0F, 12.0F);

   public TextField(int maxLen, TextField.Filter filter, boolean mask) {
      this.maxLen = maxLen;
      this.filter = filter;
      this.mask = mask;
   }

   public String text() {
      return this.text;
   }

   public boolean isEmpty() {
      return this.text.isEmpty();
   }

   public void set(String s) {
      StringBuilder sb = new StringBuilder();
      int n = 0;
      int i = 0;

      while (i < s.length() && n < this.maxLen) {
         int cp = s.codePointAt(i);
         i += Character.charCount(cp);
         if (this.filter.ok(cp)) {
            sb.appendCodePoint(cp);
            n++;
         }
      }

      this.text = sb.toString();
      this.changed();
   }

   public void clear() {
      if (!this.text.isEmpty()) {
         this.text = "";
         this.changed();
      }
   }

   public boolean insert(int cp) {
      if (this.filter.ok(cp) && this.text.codePointCount(0, this.text.length()) < this.maxLen) {
         this.text = this.text + new String(Character.toChars(cp));
         this.changed();
         return true;
      } else {
         return false;
      }
   }

   public boolean backspace() {
      if (this.text.isEmpty()) {
         return false;
      }

      this.text = this.text.substring(0, this.text.offsetByCodePoints(this.text.length(), -1));
      this.changed();
      return true;
   }

   private void changed() {
      if (this.onChange != null) {
         this.onChange.run();
      }
   }

   public String shown() {
      return !this.mask ? this.text : "•".repeat(this.text.codePointCount(0, this.text.length()));
   }

   public void draw(float x, float y, float w, float h, String placeholder, boolean focused, float time, float dt) {
      this.focus.set(focused ? 1.0F : 0.0F);
      this.focus.step(dt);
      float fa = Ease.outExpo(this.focus.get());
      Theme.box(x, y, w, h, 5.0F, 1.5F, Colors.lerp(Theme.CARD_BORDER, Theme.ACCENT_A, fa * 0.85F), Theme.TRACK);
      float tx = x + 10.0F;
      float ty = y + (h - 9.0F) / 2.0F;
      float room = w - 20.0F;
      String shown = this.shown();
      if (shown.isEmpty()) {
         Draw.text(Draw.fit(placeholder, room, false), tx, ty, Theme.TEXT_FAINT, false);
      } else {
         int start = 0;

         while (start < shown.length() - 1 && Draw.width(shown.substring(start), false) > room - 4.0F) {
            start++;
         }

         String vis = shown.substring(start);
         Draw.text(vis, tx, ty, Theme.TEXT, false);
         tx += Draw.width(vis, false);
      }

      if (fa > 0.01F && (int)(time * 2.0F) % 2 == 0) {
         Draw.fill(tx + 1.0F, y + 6.0F, 1.2F, h - 12.0F, Colors.scaleAlpha(Theme.TEXT, fa));
      }

      if (fa > 0.01F) {
         float sw = (w - 16.0F) * fa;
         Draw.hGrad(x + w / 2.0F - sw / 2.0F, y + h - 3.0F, sw, 1.5F, Theme.ACCENT_A, Theme.ACCENT_B);
      }
   }

   public interface Filter {
      boolean ok(int var1);
   }
}
