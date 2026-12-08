package dev.zentrix.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import net.minecraft.client.gl.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RenderPipelines.class)
public interface RenderPipelinesAccessor {
   @Accessor("POSITION_COLOR_SNIPPET")
   static Snippet zentrix$positionColorSnippet() {
      throw new AssertionError();
   }

   @Accessor("POSITION_TEX_COLOR_SNIPPET")
   static Snippet zentrix$positionTexColorSnippet() {
      throw new AssertionError();
   }

   @Invoker("register")
   static RenderPipeline zentrix$register(RenderPipeline pipeline) {
      throw new AssertionError();
   }
}
