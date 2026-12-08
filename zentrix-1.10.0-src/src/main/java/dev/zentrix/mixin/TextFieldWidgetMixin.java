package dev.zentrix.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.zentrix.core.Modules;
import dev.zentrix.ui.Ease;
import dev.zentrix.ui.MenuThemeRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(TextFieldWidget.class)
public abstract class TextFieldWidgetMixin extends ClickableWidget {
   @Unique
   private float zentrix$focusAnim = 0.0F;
   @Unique
   private long zentrix$lastNs = 0L;

   protected TextFieldWidgetMixin(int x, int y, int width, int height, Text message) {
      super(x, y, width, height, message);
   }

   @Redirect(
      method = "renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"
      )
   )
   private void zentrix$themedTextFieldBg(DrawContext ctx, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
      if (!Modules.customMenusOn()) {
         ctx.drawGuiTexture(pipeline, sprite, x, y, w, h);
      } else {
         long now = System.nanoTime();
         float dt = this.zentrix$lastNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - this.zentrix$lastNs) / 1.0E9F));
         this.zentrix$lastNs = now;
         float target = this.isFocused() ? 1.0F : (this.isHovered() ? 0.45F : 0.0F);
         this.zentrix$focusAnim = Modules.animsOn() ? Ease.step(this.zentrix$focusAnim, target, dt * 14.0F) : target;
         MenuThemeRenderer.drawVanillaTextField(ctx, x, y, w, h, this.isFocused(), this.zentrix$focusAnim, this.alpha);
      }
   }
}
