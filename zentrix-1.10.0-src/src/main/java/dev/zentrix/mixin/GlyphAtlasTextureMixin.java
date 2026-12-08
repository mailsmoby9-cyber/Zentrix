package dev.zentrix.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.function.Supplier;
import net.minecraft.client.font.GlyphAtlasTexture;
import net.minecraft.client.font.TextRenderLayerSet;
import net.minecraft.client.texture.AbstractTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GlyphAtlasTexture.class)
public abstract class GlyphAtlasTextureMixin extends AbstractTexture {
   @Inject(method = "<init>", at = @At("TAIL"))
   private void zentrix$linearFontAtlas(Supplier<String> nameSupplier, TextRenderLayerSet textRenderLayers, boolean hasColor, CallbackInfo ci) {
      String name = nameSupplier != null ? nameSupplier.get() : null;
      if (name != null && name.startsWith("zentrix:")) {
         this.sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
      }
   }
}
