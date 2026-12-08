package dev.zentrix.mixin;

import dev.zentrix.core.Modules;
import dev.zentrix.ui.Ease;
import dev.zentrix.ui.MenuThemeRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SliderWidget.class)
public abstract class SliderWidgetMixin extends ClickableWidget {
   @Shadow
   protected double value;
   @Unique
   private float zentrix$hover = 0.0F;
   @Unique
   private long zentrix$lastNs = 0L;

   protected SliderWidgetMixin(int x, int y, int width, int height, Text message) {
      super(x, y, width, height, message);
   }

   @Inject(method = "renderWidget(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), cancellable = true)
   private void zentrix$renderClientSlider(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
      if (Modules.customMenusOn()) {
         long now = System.nanoTime();
         float dt = this.zentrix$lastNs == 0L ? 0.016F : Math.min(0.05F, Math.max(0.001F, (float)(now - this.zentrix$lastNs) / 1.0E9F));
         this.zentrix$lastNs = now;
         boolean sel = this.active && (this.isHovered() || this.isFocused());
         this.zentrix$hover = Modules.animsOn() ? Ease.step(this.zentrix$hover, sel ? 1.0F : 0.0F, dt * 15.0F) : (sel ? 1.0F : 0.0F);
         String label = this.getMessage() != null ? this.getMessage().getString() : "";
         MenuThemeRenderer.drawVanillaSlider(
            context, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.value, this.active, this.zentrix$hover, this.alpha, label
         );
         ci.cancel();
      }
   }
}
