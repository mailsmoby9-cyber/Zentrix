package dev.zentrix.ui;

public final class Spring {
   private float pos;
   private float vel;
   private float target;
   private float k;
   private float d;

   public Spring(float start, float stiffness, float damping) {
      this.pos = this.target = start;
      this.k = stiffness;
      this.d = damping;
   }

   public void to(float t) {
      this.target = t;
   }

   public void tune(float stiffness, float damping) {
      this.k = stiffness;
      this.d = damping;
   }

   public void snap(float v) {
      this.pos = this.target = v;
      this.vel = 0.0F;
   }

   public float get() {
      return this.pos;
   }

   public void step(float dt) {
      if (this.pos != this.target || this.vel != 0.0F) {
         int n = Math.max(1, (int)Math.ceil(dt / 0.004F));
         float h = dt / n;

         for (int i = 0; i < n; i++) {
            this.vel = this.vel + (this.k * (this.target - this.pos) - this.d * this.vel) * h;
            this.pos = this.pos + this.vel * h;
         }

         if (Math.abs(this.target - this.pos) < 5.0E-4F && Math.abs(this.vel) < 0.005F) {
            this.snap(this.target);
         }
      }
   }
}
