package dev.zentrix.feature;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.GpuBuffer.MappedView;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import dev.zentrix.core.Modules;
import dev.zentrix.core.UiState;
import dev.zentrix.mixin.RenderPipelinesAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.MappableRingBuffer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.BuiltBuffer.DrawParameters;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PredictionsFeature {
   private static final Logger LOGGER = LoggerFactory.getLogger("zentrix");
   private static final byte ARROW = 0;
   private static final byte SNOW = 1;
   private static final byte PEARL = 2;
   private static final int MAX_TRACKS = 24;
   private static final int MAX_STEPS = 140;
   private static final int MAX_PTS = 143;
   private static final double MAX_DIST_SQ = 16384.0;
   private static final float BASE_HALF_WIDTH = 0.0028F;
   private static final int N_RING = 28;
   private static final float[] C = new float[29];
   private static final float[] S = new float[29];
   private static RenderPipeline pipeline;
   private static final int MIN_GPU_BYTES = 65536;
   private static final BufferAllocator ALLOCATOR;
   private static final Vector4f COLOR_MODULATOR;
   private static final Vector3f MODEL_OFFSET;
   private static final Matrix4f TEXTURE_MATRIX;
   private static MappableRingBuffer vertexBuffer;
   private static boolean broken;
   private static final PredictionsFeature.Track[] TRACKS;
   private static final PredictionsFeature.Track PREVIEW;
   private static final Mutable SIM_POS;
   private static final List<LivingEntity> TARGET_SCRATCH;
   private static int trackCount;
   private static BufferBuilder buf;
   private static Matrix4fc pose;
   private static float camRightX;
   private static float camRightY;
   private static float camRightZ;

   private PredictionsFeature() {
   }

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(PredictionsFeature::onTick);
      WorldRenderEvents.BEFORE_TRANSLUCENT.register(PredictionsFeature::onWorldRender);
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> close());
   }

   private static RenderPipeline ensurePipeline() {
      if (pipeline == null) {
         pipeline = RenderPipelinesAccessor.zentrix$register(
            RenderPipeline.builder(new Snippet[]{RenderPipelinesAccessor.zentrix$positionColorSnippet()})
               .withLocation(Identifier.of("zentrix", "pipeline/predictions"))
               .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
               .withCull(false)
               .build()
         );
      }

      return pipeline;
   }

   /**
    * Раньше список живых целей собирался в 128 блоках перебором ВСЕХ сущностей мира
    * до проверки, есть ли вообще снаряды. Теперь радиус жёстко ограничен и список
    * не растёт от ферм/моб-спавнеров.
    */
   private static final double TARGET_RANGE_SQ = 40.0 * 40.0;

   private static void collectLivingTargets(ClientWorld world, ClientPlayerEntity player) {
      TARGET_SCRATCH.clear();

      for (Entity e : world.getEntities()) {
         if (e instanceof LivingEntity lv
            && lv.isAlive()
            && !lv.isSpectator()
            && lv.getType() != EntityType.ARMOR_STAND
            && player.squaredDistanceTo(lv) <= TARGET_RANGE_SQ) {
            TARGET_SCRATCH.add(lv);
            if (TARGET_SCRATCH.size() >= 64) {
               break;
            }
         }
      }
   }

   private static void onTick(MinecraftClient mc) {
      trackCount = 0;
      if (!PanicFeature.isActive() && Modules.PREDICTIONS.on()) {
         ClientWorld world = mc.world;
         if (world != null && mc.player != null) {
            boolean doArrows = Modules.PRED_ARROWS.value;
            boolean doPearls = Modules.PRED_PEARLS.value;
            boolean doSnow = Modules.PRED_SNOWBALLS.value;
            if (doArrows || doPearls || doSnow) {
               collectLivingTargets(world, mc.player);

               for (Entity e : world.getEntities()) {
                  if (trackCount >= 24) {
                     break;
                  }

                  byte kind;
                  if (doArrows && e instanceof PersistentProjectileEntity) {
                     kind = 0;
                  } else if (doPearls && e instanceof EnderPearlEntity) {
                     kind = 2;
                  } else {
                     if (!doSnow || !(e instanceof SnowballEntity)) {
                        continue;
                     }

                     kind = 1;
                  }

                  if (!e.isRemoved() && !e.isOnGround() && !(mc.player.squaredDistanceTo(e) > 16384.0)) {
                     Vec3d vel = e.getVelocity();
                     if (!(vel.lengthSquared() < 1.0E-4)) {
                        PredictionsFeature.Track t = TRACKS[trackCount];
                        t.reset();
                        t.ent = e;
                        t.kind = kind;
                        Entity owner = e instanceof ProjectileEntity p ? p.getOwner() : null;
                        simulate(world, TARGET_SCRATCH, owner, e, e.getX(), e.getY(), e.getZ(), vel.x, vel.y, vel.z, kind, t);
                        if (t.n >= 2) {
                           trackCount++;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean buildHeldPreview(MinecraftClient mc, float pt) {
      PREVIEW.reset();
      ClientPlayerEntity p = mc.player;
      ClientWorld world = mc.world;
      if (p != null && world != null && !p.isSpectator()) {
         ItemStack stack = p.getMainHandStack();
         boolean mainHand = true;
         byte kind = heldKind(stack, p);
         if (kind < 0) {
            stack = p.getOffHandStack();
            mainHand = false;
            kind = heldKind(stack, p);
            if (kind < 0) {
               return false;
            }
         }

         float opacity = 0.94F;
         boolean centeredCrossbow = false;
         float speed;
         if (stack.isOf(Items.BOW)) {
            if (p.isUsingItem() && p.getActiveItem() == stack) {
               int used = stack.getMaxUseTime(p) - p.getItemUseTimeLeft();
               float pull = BowItem.getPullProgress(used);
               if (pull < 0.08F) {
                  pull = 0.08F;
               }

               speed = pull * 3.0F;
            } else {
               speed = 3.0F;
               opacity = 0.62F;
            }
         } else if (stack.isOf(Items.CROSSBOW)) {
            boolean charged = CrossbowItem.isCharged(stack);
            boolean loading = p.isUsingItem() && p.getActiveItem() == stack;
            if (!charged && !loading) {
               return false;
            }

            speed = 3.15F;
            centeredCrossbow = true;
            opacity = charged ? 0.96F : 0.62F;
         } else {
            speed = 1.5F;
         }

         double px = MathHelper.lerp(pt, p.lastX, p.getX());
         double py = MathHelper.lerp(pt, p.lastY, p.getY()) + p.getStandingEyeHeight() - (centeredCrossbow ? 0.085 : 0.1);
         double pz = MathHelper.lerp(pt, p.lastZ, p.getZ());
         float yawRad = (float)Math.toRadians(MathHelper.lerp(pt, p.lastYaw, p.getYaw()));
         float pitchRad = (float)Math.toRadians(MathHelper.lerp(pt, p.lastPitch, p.getPitch()));
         double dirX = -Math.sin(yawRad) * Math.cos(pitchRad);
         double dirY = -Math.sin(pitchRad);
         double dirZ = Math.cos(yawRad) * Math.cos(pitchRad);
         double sx;
         double sy;
         double sz;
         if (centeredCrossbow) {
            sx = px + dirX * 0.22;
            sy = py + dirY * 0.22;
            sz = pz + dirZ * 0.22;
         } else {
            float handSign = mainHand ? 1.0F : -1.0F;
            sx = px - Math.cos(yawRad) * 0.14 * handSign;
            sy = py;
            sz = pz - Math.sin(yawRad) * 0.14 * handSign;
         }

         Vec3d pv = p.getVelocity();
         double vx = dirX * speed + pv.x;
         double vy = dirY * speed + (p.isOnGround() ? 0.0 : pv.y);
         double vz = dirZ * speed + pv.z;
         collectLivingTargets(world, p);
         PREVIEW.kind = kind;
         PREVIEW.preview = true;
         PREVIEW.opacity = opacity;
         simulate(world, TARGET_SCRATCH, p, p, sx, sy, sz, vx, vy, vz, kind, PREVIEW);
         return PREVIEW.n >= 2;
      } else {
         return false;
      }
   }

   private static byte heldKind(ItemStack stack, ClientPlayerEntity p) {
      if (stack.isEmpty()) {
         return -1;
      }

      if (Modules.PRED_PEARLS.value && stack.isOf(Items.ENDER_PEARL)) {
         return 2;
      }

      if (Modules.PRED_SNOWBALLS.value && stack.isOf(Items.SNOWBALL)) {
         return 1;
      }

      if (Modules.PRED_ARROWS.value) {
         if (stack.isOf(Items.BOW)) {
            return 0;
         }

         if (stack.isOf(Items.CROSSBOW) && (CrossbowItem.isCharged(stack) || p.isUsingItem() && p.getActiveItem() == stack)) {
            return 0;
         }
      }

      return -1;
   }

   private static void simulate(
      ClientWorld world,
      List<LivingEntity> targets,
      Entity owner,
      Entity clipEntity,
      double x,
      double y,
      double z,
      double vx,
      double vy,
      double vz,
      byte kind,
      PredictionsFeature.Track out
   ) {
      double gravity = kind == 0 ? 0.05 : 0.03;
      double airDrag = 0.99;
      double waterDrag = kind == 0 ? 0.6 : 0.8;
      out.add(x, y, z);
      Mutable bp = SIM_POS;

      for (int i = 0; i < 140; i++) {
         double nx = x + vx;
         double ny = y + vy;
         double nz = z + vz;
         Vec3d from = new Vec3d(x, y, z);
         Vec3d to = new Vec3d(nx, ny, nz);
         BlockHitResult bhr = world.raycast(new RaycastContext(from, to, ShapeType.COLLIDER, FluidHandling.NONE, clipEntity));
         double bestDistSq = Double.MAX_VALUE;
         Vec3d hitPos = null;
         Direction hitSide = Direction.UP;
         boolean hitEnt = false;
         if (bhr.getType() != Type.MISS) {
            hitPos = bhr.getPos();
            hitSide = bhr.getSide();
            bestDistSq = from.squaredDistanceTo(hitPos);
         }

         double expand = kind == 0 ? 0.25 : 0.2;

         for (int j = 0; j < targets.size(); j++) {
            LivingEntity lv = targets.get(j);
            if (lv != owner && lv.isAlive() && !lv.isSpectator()) {
               Box box = lv.getBoundingBox().expand(expand);
               Optional<Vec3d> hit = box.raycast(from, to);
               if (hit.isPresent()) {
                  double d2 = from.squaredDistanceTo(hit.get());
                  if (d2 < bestDistSq) {
                     bestDistSq = d2;
                     hitPos = hit.get();
                     hitEnt = true;
                  }
               }
            }
         }

         if (hitPos != null) {
            out.add(hitPos.x, hitPos.y, hitPos.z);
            out.hit = true;
            out.hitEntity = hitEnt;
            out.hx = hitPos.x;
            out.hy = hitPos.y;
            out.hz = hitPos.z;
            if (hitEnt) {
               double vLen = Math.sqrt(vx * vx + vy * vy + vz * vz);
               if (vLen > 1.0E-4) {
                  out.nx = (float)(-vx / vLen);
                  out.ny = (float)(-vy / vLen);
                  out.nz = (float)(-vz / vLen);
               } else {
                  out.nx = 0.0F;
                  out.ny = 1.0F;
                  out.nz = 0.0F;
               }
            } else {
               out.nx = hitSide.getOffsetX();
               out.ny = hitSide.getOffsetY();
               out.nz = hitSide.getOffsetZ();
            }

            return;
         }

         x = nx;
         y = ny;
         z = nz;
         out.add(x, y, z);
         if (y < world.getBottomY() - 16) {
            return;
         }

         bp.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
         double drag = world.getFluidState(bp).isIn(FluidTags.WATER) ? waterDrag : airDrag;
         vx *= drag;
         vy = vy * drag - gravity;
         vz *= drag;
      }
   }

   private static void onWorldRender(WorldRenderContext context) {
      if (!PanicFeature.isActive() && Modules.PREDICTIONS.on() && !broken) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.world != null && mc.player != null) {
            float pt = mc.getRenderTickCounter().getTickProgress(false);
            boolean hasPreview = buildHeldPreview(mc, pt);
            if (trackCount != 0 || hasPreview) {
               Vec3d cam = context.worldState().cameraRenderState.pos;
               float yawRad = (float)Math.toRadians(mc.gameRenderer.getCamera().getYaw());
               camRightX = MathHelper.cos(yawRad);
               camRightY = 0.0F;
               camRightZ = MathHelper.sin(yawRad);
               RenderPipeline pipe = ensurePipeline();
               float hw = 0.0052F * Modules.PRED_WIDTH.value;

               try {
                  buf = new BufferBuilder(ALLOCATOR, pipe.getVertexFormatMode(), pipe.getVertexFormat());
                  pose = context.matrices().peek().getPositionMatrix();

                  for (int i = 0; i < trackCount; i++) {
                     drawTrack(TRACKS[i], cam, pt, hw);
                  }

                  if (hasPreview) {
                     drawTrack(PREVIEW, cam, pt, hw);
                  }

                  BuiltBuffer built = buf.endNullable();
                  buf = null;
                  if (built != null) {
                     drawMesh(mc, pipe, built);
                  }
               } catch (RuntimeException e) {
                  LOGGER.error("Predictions render failed, disabling", e);
                  broken = true;
               }
            }
         }
      }
   }

   private static void drawTrack(PredictionsFeature.Track t, Vec3d cam, float pt, float hw) {
      if (t.n >= 2) {
         float cr;
         float cg;
         float cb;
         if (t.hitEntity) {
            cr = 0.22F;
            cg = 0.96F;
            cb = 0.44F;
         } else if (UiState.light) {
            cr = 0.14F;
            cg = 0.15F;
            cb = 0.18F;
         } else {
            cr = 0.94F;
            cg = 0.96F;
            cb = 1.0F;
         }

         float op = t.opacity;
         double sx0 = t.x[0];
         double sy0 = t.y[0];
         double sz0 = t.z[0];
         if (!t.preview && t.ent != null && !t.ent.isRemoved()) {
            sx0 = MathHelper.lerp(pt, t.ent.lastX, t.ent.getX());
            sy0 = MathHelper.lerp(pt, t.ent.lastY, t.ent.getY());
            sz0 = MathHelper.lerp(pt, t.ent.lastZ, t.ent.getZ());
         }

         for (int pass = 0; pass < 2; pass++) {
            float w = pass == 0 ? hw * 2.25F : hw;
            float baseAlpha = (pass == 0 ? 0.26F : 0.98F) * op;
            float ax = (float)(sx0 - cam.x);
            float ay = (float)(sy0 - cam.y);
            float az = (float)(sz0 - cam.z);

            for (int i = 1; i < t.n; i++) {
               float bx = (float)(t.x[i] - cam.x);
               float by = (float)(t.y[i] - cam.y);
               float bz = (float)(t.z[i] - cam.z);
               float prog = (float)i / Math.max(1, t.n - 1);
               float startFade = t.preview && i <= 2 ? i * 0.48F : 1.0F;
               float a = baseAlpha * startFade * (0.62F + 0.38F * (1.0F - prog * 0.22F));
               strip(ax, ay, az, bx, by, bz, w, cr, cg, cb, a);
               ax = bx;
               ay = by;
               az = bz;
            }
         }

         if (t.hit) {
            float hx = (float)(t.hx - cam.x) + t.nx * 0.015F;
            float hy = (float)(t.hy - cam.y) + t.ny * 0.015F;
            float hz = (float)(t.hz - cam.z) + t.nz * 0.015F;
            float ringR = t.hitEntity ? 0.34F : 0.26F;
            float lineThick = Math.max(0.01F, hw * 1.55F);
            circleWithCross(hx, hy, hz, t.nx, t.ny, t.nz, ringR, lineThick, cr, cg, cb, 0.92F * op);
         }
      }
   }

   private static void strip(float ax, float ay, float az, float bx, float by, float bz, float hw, float r, float g, float b, float a) {
      float dx = bx - ax;
      float dy = by - ay;
      float dz = bz - az;
      float dLenSq = dx * dx + dy * dy + dz * dz;
      if (!(dLenSq < 1.0E-8F)) {
         float mx = (ax + bx) * 0.5F;
         float my = (ay + by) * 0.5F;
         float mz = (az + bz) * 0.5F;
         float sx = dy * -mz - dz * -my;
         float sy = dz * -mx - dx * -mz;
         float sz = dx * -my - dy * -mx;
         float sLenSq = sx * sx + sy * sy + sz * sz;
         float mLenSq = mx * mx + my * my + mz * mz;
         if (sLenSq < dLenSq * mLenSq * 0.0025F + 1.0E-7F) {
            sx = dy * camRightZ - dz * camRightY;
            sy = dz * camRightX - dx * camRightZ;
            sz = dx * camRightY - dy * camRightX;
            sLenSq = sx * sx + sy * sy + sz * sz;
            if (sLenSq < 1.0E-7F) {
               sx = camRightX;
               sy = camRightY;
               sz = camRightZ;
               sLenSq = sx * sx + sy * sy + sz * sz;
            }
         }

         float dist = MathHelper.sqrt(mLenSq);
         float scaledHw = hw * MathHelper.clamp(0.72F + dist * 0.038F, 0.72F, 3.6F);
         float inv = scaledHw / MathHelper.sqrt(Math.max(1.0E-8F, sLenSq));
         sx *= inv;
         sy *= inv;
         sz *= inv;
         buf.vertex(pose, ax - sx, ay - sy, az - sz).color(r, g, b, a);
         buf.vertex(pose, ax + sx, ay + sy, az + sz).color(r, g, b, a);
         buf.vertex(pose, bx + sx, by + sy, bz + sz).color(r, g, b, a);
         buf.vertex(pose, bx - sx, by - sy, bz - sz).color(r, g, b, a);
      }
   }

   private static void circleWithCross(float cx, float cy, float cz, float nx, float ny, float nz, float rad, float thick, float r, float g, float b, float a) {
      float ux;
      float uy;
      float uz;
      if (Math.abs(ny) < 0.9F) {
         ux = -nz;
         uy = 0.0F;
         uz = nx;
      } else {
         ux = 1.0F;
         uy = 0.0F;
         uz = 0.0F;
      }

      float uLen = MathHelper.sqrt(ux * ux + uy * uy + uz * uz);
      if (!(uLen < 1.0E-5F)) {
         ux /= uLen;
         uy /= uLen;
         uz /= uLen;
         float vx = ny * uz - nz * uy;
         float vy = nz * ux - nx * uz;
         float vz = nx * uy - ny * ux;
         float rIn = Math.max(0.01F, rad - thick);
         float rOut = rad + thick;

         for (int i = 0; i < 28; i++) {
            float c0 = C[i];
            float s0 = S[i];
            float c1 = C[i + 1];
            float s1 = S[i + 1];
            float dx0 = ux * c0 + vx * s0;
            float dy0 = uy * c0 + vy * s0;
            float dz0 = uz * c0 + vz * s0;
            float dx1 = ux * c1 + vx * s1;
            float dy1 = uy * c1 + vy * s1;
            float dz1 = uz * c1 + vz * s1;
            buf.vertex(pose, cx + dx0 * rIn, cy + dy0 * rIn, cz + dz0 * rIn).color(r, g, b, a);
            buf.vertex(pose, cx + dx0 * rOut, cy + dy0 * rOut, cz + dz0 * rOut).color(r, g, b, a);
            buf.vertex(pose, cx + dx1 * rOut, cy + dy1 * rOut, cz + dz1 * rOut).color(r, g, b, a);
            buf.vertex(pose, cx + dx1 * rIn, cy + dy1 * rIn, cz + dz1 * rIn).color(r, g, b, a);
         }

         float arm = rad * 0.62F;
         float ht = thick * 0.85F;
         emitPlaneBar(cx, cy, cz, ux, uy, uz, vx, vy, vz, arm, ht, r, g, b, a);
         emitPlaneBar(cx, cy, cz, vx, vy, vz, ux, uy, uz, arm, ht, r, g, b, a);
      }
   }

   private static void emitPlaneBar(
      float cx,
      float cy,
      float cz,
      float ax,
      float ay,
      float az,
      float bx,
      float by,
      float bz,
      float halfLen,
      float halfThick,
      float r,
      float g,
      float b,
      float a
   ) {
      buf.vertex(pose, cx - ax * halfLen - bx * halfThick, cy - ay * halfLen - by * halfThick, cz - az * halfLen - bz * halfThick).color(r, g, b, a);
      buf.vertex(pose, cx - ax * halfLen + bx * halfThick, cy - ay * halfLen + by * halfThick, cz - az * halfLen + bz * halfThick).color(r, g, b, a);
      buf.vertex(pose, cx + ax * halfLen + bx * halfThick, cy + ay * halfLen + by * halfThick, cz + az * halfLen + bz * halfThick).color(r, g, b, a);
      buf.vertex(pose, cx + ax * halfLen - bx * halfThick, cy + ay * halfLen - by * halfThick, cz + az * halfLen - bz * halfThick).color(r, g, b, a);
   }

   private static void drawMesh(MinecraftClient mc, RenderPipeline pipe, BuiltBuffer built) {
      BuiltBuffer var3 = built;

      label98: {
         try {
            DrawParameters params = built.getDrawParameters();
            int indexCount = params.indexCount();
            if (indexCount == 0) {
               break label98;
            }

            int bytes = built.getBuffer().remaining();
            if (vertexBuffer == null || vertexBuffer.size() < bytes) {
               if (vertexBuffer != null) {
                  vertexBuffer.close();
               }

               vertexBuffer = new MappableRingBuffer(() -> "zentrix_predictions", 34, Math.max(bytes, 65536));
            }

            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            MappedView view = encoder.mapBuffer(vertexBuffer.getBlocking().slice(0L, bytes), false, true);

            try {
               MemoryUtil.memCopy(built.getBuffer(), view.data());
            } catch (Throwable var20) {
               if (view != null) {
                  try {
                     view.close();
                  } catch (Throwable var18) {
                     var20.addSuppressed(var18);
                  }
               }

               throw var20;
            }

            if (view != null) {
               view.close();
            }

            ShapeIndexBuffer shape = RenderSystem.getSequentialBuffer(params.mode());
            GpuBuffer indexBuf = shape.getIndexBuffer(indexCount);
            IndexType indexType = shape.getIndexType();
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
               .write(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
            Framebuffer fb = mc.getFramebuffer();
            RenderPass pass = encoder.createRenderPass(
               () -> "zentrix_predictions", fb.getColorAttachmentView(), OptionalInt.empty(), fb.getDepthAttachmentView(), OptionalDouble.empty()
            );

            try {
               pass.setPipeline(pipe);
               RenderSystem.bindDefaultUniforms(pass);
               pass.setUniform("DynamicTransforms", transforms);
               pass.setVertexBuffer(0, vertexBuffer.getBlocking());
               pass.setIndexBuffer(indexBuf, indexType);
               pass.drawIndexed(0, 0, indexCount, 1);
            } catch (Throwable var19) {
               if (pass != null) {
                  try {
                     pass.close();
                  } catch (Throwable var17) {
                     var19.addSuppressed(var17);
                  }
               }

               throw var19;
            }

            if (pass != null) {
               pass.close();
            }

            vertexBuffer.rotate();
         } catch (Throwable var21) {
            if (var3 != null) {
               try {
                  var3.close();
               } catch (Throwable var16) {
                  var21.addSuppressed(var16);
               }
            }

            throw var21;
         }

         if (var3 != null) {
            var3.close();
         }

         return;
      }

      if (var3 != null) {
         var3.close();
      }
   }

   private static void close() {
      if (vertexBuffer != null) {
         vertexBuffer.close();
         vertexBuffer = null;
      }
   }

   static {
      for (int i = 0; i <= 28; i++) {
         C[i] = (float)Math.cos(i * Math.PI * 2.0 / 28.0);
         S[i] = (float)Math.sin(i * Math.PI * 2.0 / 28.0);
      }

      ALLOCATOR = new BufferAllocator(65536);
      COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
      MODEL_OFFSET = new Vector3f();
      TEXTURE_MATRIX = new Matrix4f();
      TRACKS = new PredictionsFeature.Track[24];
      PREVIEW = new PredictionsFeature.Track();
      SIM_POS = new Mutable();
      TARGET_SCRATCH = new ArrayList<>(64);

      for (int i = 0; i < 24; i++) {
         TRACKS[i] = new PredictionsFeature.Track();
      }

      camRightX = 1.0F;
      camRightY = 0.0F;
      camRightZ = 0.0F;
   }

   private static final class Track {
      Entity ent;
      byte kind;
      boolean preview;
      float opacity = 1.0F;
      int n;
      boolean hit;
      boolean hitEntity;
      double hx;
      double hy;
      double hz;
      float nx;
      float ny = 1.0F;
      float nz;
      final double[] x = new double[143];
      final double[] y = new double[143];
      final double[] z = new double[143];

      void reset() {
         this.ent = null;
         this.preview = false;
         this.opacity = 1.0F;
         this.n = 0;
         this.hit = false;
         this.hitEntity = false;
         this.nx = 0.0F;
         this.ny = 1.0F;
         this.nz = 0.0F;
      }

      void add(double px, double py, double pz) {
         if (this.n < 143) {
            this.x[this.n] = px;
            this.y[this.n] = py;
            this.z[this.n] = pz;
            this.n++;
         }
      }
   }
}
