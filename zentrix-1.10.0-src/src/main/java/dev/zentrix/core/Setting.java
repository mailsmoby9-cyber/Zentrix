package dev.zentrix.core;

import java.util.List;
import java.util.Locale;

public abstract class Setting {
   public final String name;

   protected Setting(String name) {
      this.name = name;
   }

   public static final class Bool extends Setting {
      public boolean value;

      public Bool(String name, boolean value) {
         super(name);
         this.value = value;
      }
   }

   public static final class Button extends Setting {
      public Button(String name) {
         super(name);
      }
   }

   public static final class Mode extends Setting {
      public final List<String> options;
      public final boolean dropdown;
      public int index;

      public Mode(String name, boolean dropdown, int index, String... options) {
         super(name);
         this.dropdown = dropdown;
         this.options = List.of(options);
         this.index = Math.max(0, Math.min(index, options.length - 1));
      }

      public String current() {
         return this.options.get(this.index);
      }
   }

   public static final class Slider extends Setting {
      public final float min;
      public final float max;
      public final float step;
      public final String unit;
      public float value;

      public Slider(String name, float min, float max, float step, float value, String unit) {
         super(name);
         this.min = min;
         this.max = max;
         this.step = step;
         this.unit = unit;
         this.value = this.snap(value);
      }

      private float snap(float v) {
         float c = Math.max(this.min, Math.min(this.max, v));
         return Math.max(this.min, Math.min(this.max, Math.round((c - this.min) / this.step) * this.step + this.min));
      }

      public void set(float v) {
         this.value = this.snap(v);
      }

      public float fraction() {
         return this.max == this.min ? 0.0F : (this.value - this.min) / (this.max - this.min);
      }

      public String display() {
         String num = this.step >= 1.0F
            ? Integer.toString(Math.round(this.value))
            : String.format(Locale.ROOT, this.step >= 0.1F ? "%.1f" : "%.2f", this.value);
         return I18n.number(num) + I18n.t(this.unit);
      }
   }
}
