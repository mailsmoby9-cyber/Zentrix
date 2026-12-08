package dev.zentrix.ui;

public final class Anim {
   private float value;
   private float target;
   private final float speed;

   public Anim(float start, float speed) {
      this.value = this.target = start;
      this.speed = speed;
   }

   public void set(float t) {
      this.target = t;
   }

   public void snap(float v) {
      this.value = this.target = v;
   }

   public float get() {
      return this.value;
   }

   public float target() {
      return this.target;
   }

   public void step(float dt) {
      if (this.value != this.target) {
         this.value = this.value + (this.target - this.value) * (1.0F - (float)Math.exp(-this.speed * dt));
         if (Math.abs(this.target - this.value) < 4.0E-4F) {
            this.value = this.target;
         }
      }
   }
}
