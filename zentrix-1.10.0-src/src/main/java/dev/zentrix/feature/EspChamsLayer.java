package dev.zentrix.feature;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import dev.zentrix.mixin.RenderPipelinesAccessor;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Identifier;

/**
 * Cached through-wall entity RenderLayer (True-Skin Chams).
 * Draws players with their real skin & lighting visible straight through walls with zero per-frame allocation.
 */
public final class EspChamsLayer {
   private static RenderPipeline chamsPipeline;
   private static final Map<Identifier, RenderLayer> CACHE = new ConcurrentHashMap<>(64);

   private EspChamsLayer() {
   }

   private static RenderPipeline pipeline() {
      if (chamsPipeline == null) {
         chamsPipeline = RenderPipelinesAccessor.zentrix$register(
            RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
               .withLocation(Identifier.of("zentrix", "pipeline/esp_chams"))
               .withShaderDefine("ALPHA_CUTOUT", 0.1F)
               .withShaderDefine("PER_FACE_LIGHTING")
               .withSampler("Sampler1")
               .withBlend(BlendFunction.TRANSLUCENT)
               .withCull(true)
               .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
               .withDepthWrite(false)
               .build()
         );
      }
      return chamsPipeline;
   }

   public static RenderLayer forTexture(Identifier texture) {
      if (texture == null) {
         return null;
      }

      if (CACHE.size() > 192) {
         CACHE.clear();
      }

      return CACHE.computeIfAbsent(texture, tex -> {
         RenderSetup setup = RenderSetup.builder(pipeline())
            .texture("Sampler0", tex)
            .useLightmap()
            .useOverlay()
            .translucent()
            .build();
         return RenderLayer.of("zentrix_esp_chams", setup);
      });
   }
}
