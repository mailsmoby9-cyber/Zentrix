package dev.zentrix.ui;

import dev.zentrix.core.I18n;
import dev.zentrix.core.Modules;
import dev.zentrix.feature.AutoSwapFeature;
import dev.zentrix.feature.AutoSwapFeature.CategorySlot;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/**
 * Flexible GTA-style smooth radial weapon wheel for AutoSwap.
 * Dynamically builds sectors from user-enabled categories.
 */
public final class AutoSwapScreen extends Screen {
   private final int triggerKey;
   private final long openNs;
   private final List<CategorySlot> slots;
   private int hoveredIndex = -1;

   public AutoSwapScreen(int triggerKey) {
      super(Text.literal("AutoSwap"));
      this.triggerKey = triggerKey;
      this.openNs = System.nanoTime();
      this.slots = AutoSwapFeature.activeSlots();
   }

   @Override
   public boolean shouldPause() {
      return false;
   }

   @Override
   public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
   }

   @Override
   public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
      MinecraftClient mc = this.client;
      if (mc == null || mc.player == null) {
         this.close();
         return;
      }

      if (Modules.ASW_MODE.index == 0 && this.triggerKey > 0) {
         boolean held = InputUtil.isKeyPressed(mc.getWindow(), this.triggerKey);
         if (!held && System.nanoTime() - this.openNs > 90_000_000L) {
            commitAndClose();
            return;
         }
      }

      Theme.sync();
      float openT = Math.min(1.0F, (System.nanoTime() - this.openNs) / 150_000_000.0F);
      float ease = Modules.animsOn() ? Ease.outExpo(openT) : 1.0F;

      float cx = this.width * 0.5F;
      float cy = this.height * 0.5F;
      int count = this.slots.size();
      float ringR = (count <= 3 ? 46.0F : 54.0F) * (0.78F + 0.22F * ease);
      float nodeR = 20.5F * (0.85F + 0.15F * ease);

      float dx = mouseX - cx;
      float dy = mouseY - cy;
      float dist = (float)Math.hypot(dx, dy);
      if (dist > 14.0F && count > 0) {
         double ang = Math.atan2(dy, dx) + Math.PI * 0.5;
         if (ang < 0.0) {
            ang += Math.PI * 2.0;
         }
         double step = (Math.PI * 2.0) / count;
         this.hoveredIndex = ((int)Math.floor((ang + step * 0.5) / step)) % count;
      } else {
         this.hoveredIndex = -1;
      }

      float prevS = Draw.S;
      Draw.setScale(1.0F);
      Draw.begin(ctx, mc.textRenderer);
      Draw.origin(0.0F, 0.0F);
      float prevA = Draw.alpha(ease);

      Draw.circle(cx, cy, ringR + 28.0F, Colors.withAlpha(Theme.PANEL, 95));
      Draw.circle(cx, cy, 22.0F, Colors.withAlpha(Theme.PANEL, 210));
      String centerLbl = this.hoveredIndex >= 0 && this.hoveredIndex < count
         ? I18n.t(this.slots.get(this.hoveredIndex).label)
         : (Modules.ASW_TARGET.index == 0 ? I18n.t("Offhand") : I18n.t("Mainhand"));
      Draw.textCentered(centerLbl, cx, cy - 4.0F, this.hoveredIndex >= 0 ? Theme.ACCENT_A : Theme.TEXT_DIM, true);

      for (int i = 0; i < count; i++) {
         CategorySlot cat = this.slots.get(i);
         double ang = -Math.PI * 0.5 + (i * Math.PI * 2.0) / count;
         float sx = cx + (float)Math.cos(ang) * ringR;
         float sy = cy + (float)Math.sin(ang) * ringR;
         boolean sel = i == this.hoveredIndex;

         ItemStack preview = AutoSwapFeature.findPreviewStack(mc.player, cat);
         int qty = AutoSwapFeature.countInInventory(mc.player, cat);
         boolean hasItem = !preview.isEmpty() && qty > 0;
         ItemStack drawStack = hasItem ? preview : new ItemStack(cat.fallbackIcon);

         float r = sel ? nodeR + 3.0F : nodeR;
         int bg = sel
            ? Colors.withAlpha(Theme.ACCENT_A, 78)
            : Colors.withAlpha(Theme.PANEL, hasItem ? 215 : 135);
         int border = sel ? Theme.ACCENT_A : (hasItem ? Theme.CARD_BORDER : Colors.withAlpha(Theme.CARD_BORDER, 90));

         Theme.box(sx - r, sy - r, r * 2.0F, r * 2.0F, r * 0.65F, sel ? 1.8F : 1.1F, border, bg);

         ctx.getMatrices().pushMatrix();
         float scale = sel ? 1.15F : 1.0F;
         ctx.getMatrices().translate(sx - 8.0F * scale, sy - 9.0F * scale);
         ctx.getMatrices().scale(scale, scale);
         ctx.drawItem(drawStack, 0, 0);
         ctx.getMatrices().popMatrix();

         if (Modules.ASW_KEEP_OPEN.value) {
            String sub = hasItem ? (qty > 1 ? "x" + qty : I18n.t(cat.label)) : "—";
            int col = sel ? Theme.TEXT : (hasItem ? Theme.TEXT_DIM : Theme.TEXT_FAINT);
            Draw.textCentered(sub, sx, sy + r - 10.0F, col, sel);
         }
      }

      Draw.restore(prevA);
      Draw.setScale(prevS);
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      if (click.button() == 0) {
         commitAndClose();
         return true;
      }

      if (click.button() == 1) {
         this.close();
         return true;
      }

      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean keyPressed(KeyInput input) {
      if (input.key() == 256) {
         this.close();
         return true;
      }

      if (Modules.ASW_MODE.index == 1 && this.triggerKey > 0 && input.key() == this.triggerKey) {
         commitAndClose();
         return true;
      }

      return super.keyPressed(input);
   }

   private void commitAndClose() {
      if (this.hoveredIndex >= 0 && this.hoveredIndex < this.slots.size()) {
         AutoSwapFeature.queueSwap(this.slots.get(this.hoveredIndex));
      }

      this.close();
   }
}
