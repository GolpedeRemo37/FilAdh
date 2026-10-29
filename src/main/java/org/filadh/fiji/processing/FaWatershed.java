package org.filadh.fiji.processing;

import java.util.ArrayList;
import java.util.Arrays;

public final class FaWatershed {
   private FaWatershed() {
   }

   public static int[] markerWatershed(boolean[] var0, int var1, int var2, int var3, int var4) {
      int var5 = var1 * var2;
      int[] var6 = new int[var5];
      boolean var7 = false;

      for (boolean var11 : var0) {
         if (var11) {
            var7 = true;
            break;
         }
      }

      if (!var7) {
         return var6;
      } else {
         int var12 = Math.max(1, var3);
         double[] var13 = edt(var0, var1, var2);
         int[] var14 = peakMarkers(var13, var0, var1, var2, var12);
         flood(var13, var14, var0, var1, var2, var6);
         return filterAndRelabel(var6, Math.max(0, var4));
      }
   }

   static double[] edt(boolean[] var0, int var1, int var2) {
      double[] var3 = new double[Math.max(var1, var2)];
      double[] var4 = new double[var1 * var2];

      for (int var5 = 0; var5 < var1 * var2; var5++) {
         var4[var5] = var0[var5] ? 1.0E20 : 0.0;
      }

      double[] var12 = new double[var2];
      double[] var6 = new double[Math.max(var1, var2)];
      int[] var7 = new int[Math.max(var1, var2)];
      double[] var8 = new double[Math.max(var1, var2) + 1];

      for (int var9 = 0; var9 < var1; var9++) {
         for (int var10 = 0; var10 < var2; var10++) {
            var12[var10] = var4[var10 * var1 + var9];
         }

         dt1(var12, var2, var6, var7, var8);

         for (int var14 = 0; var14 < var2; var14++) {
            var4[var14 * var1 + var9] = var6[var14];
         }
      }

      double[] var13 = new double[var1];

      for (int var15 = 0; var15 < var2; var15++) {
         System.arraycopy(var4, var15 * var1, var13, 0, var1);
         dt1(var13, var1, var6, var7, var8);

         for (int var11 = 0; var11 < var1; var11++) {
            var4[var15 * var1 + var11] = Math.sqrt(var6[var11]);
         }
      }

      return var4;
   }

   private static void dt1(double[] var0, int var1, double[] var2, int[] var3, double[] var4) {
      int var5 = 0;
      var3[0] = 0;
      var4[0] = Double.NEGATIVE_INFINITY;
      var4[1] = Double.POSITIVE_INFINITY;

      for (int var6 = 1; var6 < var1; var6++) {
         double var7;
         for (var7 = (var0[var6] + (double)var6 * var6 - (var0[var3[var5]] + (double)var3[var5] * var3[var5])) / (2.0 * var6 - 2.0 * var3[var5]);
            var7 <= var4[var5];
            var7 = (var0[var6] + (double)var6 * var6 - (var0[var3[var5]] + (double)var3[var5] * var3[var5])) / (2.0 * var6 - 2.0 * var3[var5])
         ) {
            var5--;
         }

         var3[++var5] = var6;
         var4[var5] = var7;
         var4[var5 + 1] = Double.POSITIVE_INFINITY;
      }

      var5 = 0;

      for (int var10 = 0; var10 < var1; var10++) {
         while (var4[var5 + 1] < var10) {
            var5++;
         }

         double var11 = var10 - var3[var5];
         var2[var10] = var11 * var11 + var0[var3[var5]];
      }
   }

   static int[] peakMarkers(double[] var0, boolean[] var1, int var2, int var3, int var4) {
      int var5 = var2;
      int var6 = var3;
      int var7 = -1;
      int var8 = -1;
      double var9 = Double.POSITIVE_INFINITY;

      for (int var11 = 0; var11 < var3; var11++) {
         for (int var12 = 0; var12 < var2; var12++) {
            int var13 = var11 * var2 + var12;
            var9 = Math.min(var9, var0[var13]);
            if (var1[var13]) {
               var5 = Math.min(var5, var12);
               var6 = Math.min(var6, var11);
               var7 = Math.max(var7, var12);
               var8 = Math.max(var8, var11);
            }
         }
      }

      int var34 = var7 - var5 + 1;
      int var35 = var8 - var6 + 1;
      double var36 = -Double.MAX_VALUE;
      double[] var15 = new double[var34 * var35];
      boolean[] var16 = new boolean[var34 * var35];

      for (int var17 = 0; var17 < var35; var17++) {
         for (int var18 = 0; var18 < var34; var18++) {
            int var19 = (var17 + var6) * var2 + var18 + var5;
            var16[var17 * var34 + var18] = var1[var19];
            var15[var17 * var34 + var18] = var1[var19] ? var0[var19] : var36;
         }
      }

      double[] var37 = maxFilterNearest(var15, var34, var35, var4);
      boolean[] var38 = new boolean[var34 * var35];
      boolean var39 = true;

      for (int var20 = 0; var20 < var15.length; var20++) {
         var38[var20] = var15[var20] == var37[var20];
         if (var16[var20] && !var38[var20]) {
            var39 = false;
         }
      }

      if (var39) {
         Arrays.fill(var38, false);
         boolean[] var40 = opening(var16, var34, var35);

         for (int var21 = 0; var21 < var38.length; var21++) {
            var38[var21] = var16[var21] ^ var40[var21];
         }
      }

      ArrayList<Integer> var41 = new ArrayList<>();

      for (int var42 = 0; var42 < var15.length; var42++) {
         if (var38[var42] && var15[var42] > var9) {
            var41.add(var42);
         }
      }

      Integer[] var43 = var41.toArray(new Integer[0]);
      Arrays.sort(var43, (var1x, var2x) -> Double.compare(var15[var2x], var15[var1x]));
      int[] var22 = new int[var2 * var3];
      int[] var23 = new int[var34 * var35];
      int var24 = 0;
      Integer[] var25 = var43;
      int var26 = var43.length;

      for (int var27 = 0; var27 < var26; var27++) {
         int var28 = var25[var27];
         int var29 = var28 / var34;
         int var30 = var28 % var34;
         boolean var31 = false;

         for (int var32 = Math.max(0, var29 - var4 + 1); var32 <= Math.min(var35 - 1, var29 + var4 - 1) && !var31; var32++) {
            for (int var33 = Math.max(0, var30 - var4 + 1); var33 <= Math.min(var34 - 1, var30 + var4 - 1); var33++) {
               if (var23[var32 * var34 + var33] != 0) {
                  var31 = true;
                  break;
               }
            }
         }

         if (!var31) {
            var23[var28] = ++var24;
            var22[(var29 + var6) * var2 + var30 + var5] = var24;
         }
      }

      if (var24 == 0) {
         connected4(var1, var2, var3, var22);
      }

      return var22;
   }

   private static double[] maxFilterNearest(double[] var0, int var1, int var2, int var3) {
      double[] var4 = new double[var0.length];
      double[] var5 = new double[var0.length];

      for (int var6 = 0; var6 < var2; var6++) {
         for (int var7 = 0; var7 < var1; var7++) {
            double var8 = -Double.MAX_VALUE;

            for (int var10 = var7 - var3; var10 <= var7 + var3; var10++) {
               int var11 = Math.min(var1 - 1, Math.max(0, var10));
               var8 = Math.max(var8, var0[var6 * var1 + var11]);
            }

            var4[var6 * var1 + var7] = var8;
         }
      }

      for (int var12 = 0; var12 < var1; var12++) {
         for (int var13 = 0; var13 < var2; var13++) {
            double var14 = -Double.MAX_VALUE;

            for (int var15 = var13 - var3; var15 <= var13 + var3; var15++) {
               int var16 = Math.min(var2 - 1, Math.max(0, var15));
               var14 = Math.max(var14, var4[var16 * var1 + var12]);
            }

            var5[var13 * var1 + var12] = var14;
         }
      }

      return var5;
   }

   private static boolean[] opening(boolean[] var0, int var1, int var2) {
      boolean[] var3 = new boolean[var0.length];

      for (int var4 = 0; var4 < var2; var4++) {
         for (int var5 = 0; var5 < var1; var5++) {
            int var6 = var4 * var1 + var5;
            var3[var6] = var0[var6]
               && var5 > 0
               && var0[var6 - 1]
               && var5 < var1 - 1
               && var0[var6 + 1]
               && var4 > 0
               && var0[var6 - var1]
               && var4 < var2 - 1
               && var0[var6 + var1];
         }
      }

      boolean[] var8 = new boolean[var0.length];

      for (int var9 = 0; var9 < var2; var9++) {
         for (int var10 = 0; var10 < var1; var10++) {
            int var7 = var9 * var1 + var10;
            var8[var7] = var3[var7]
               || var10 > 0 && var3[var7 - 1]
               || var10 < var1 - 1 && var3[var7 + 1]
               || var9 > 0 && var3[var7 - var1]
               || var9 < var2 - 1 && var3[var7 + var1];
         }
      }

      return var8;
   }

   private static void connected4(boolean[] var0, int var1, int var2, int[] var3) {
      int var4 = 0;
      int[] var5 = new int[var1 * var2];

      for (int var6 = 0; var6 < var1 * var2; var6++) {
         if (var0[var6] && var3[var6] == 0) {
            var4++;
            int var7 = 0;
            var5[var7++] = var6;
            var3[var6] = var4;

            while (var7 > 0) {
               int var8 = var5[--var7];
               int var9 = var8 % var1;
               int[] var10 = new int[]{var8 - var1, var8 - 1, var8 + 1, var8 + var1};
               boolean[] var11 = new boolean[]{var8 >= var1, var9 > 0, var9 < var1 - 1, var8 + var1 < var1 * var2};

               for (int var12 = 0; var12 < 4; var12++) {
                  if (var11[var12] && var0[var10[var12]] && var3[var10[var12]] == 0) {
                     var3[var10[var12]] = var4;
                     var5[var7++] = var10[var12];
                  }
               }
            }
         }
      }
   }

   static void flood(double[] var0, int[] var1, boolean[] var2, int var3, int var4, int[] var5) {
      int var6 = var3 + 2;
      int var7 = var4 + 2;
      int var8 = var6 * var7;
      double[] var9 = new double[var8];
      boolean[] var10 = new boolean[var8];
      int[] var11 = new int[var8];

      for (int var12 = 0; var12 < var4; var12++) {
         for (int var13 = 0; var13 < var3; var13++) {
            int var14 = var12 * var3 + var13;
            int var15 = (var12 + 1) * var6 + var13 + 1;
            var9[var15] = -var0[var14];
            var10[var15] = var2[var14];
            var11[var15] = var1[var14];
         }
      }

      int[] var22 = new int[]{-var6, -1, 1, var6};
      FaWatershed.Heap var23 = new FaWatershed.Heap(Math.max(16, var8 / 4));

      for (int var24 = 0; var24 < var8; var24++) {
         if (var11[var24] != 0) {
            var23.push(var9[var24], 0L, var24);
         }
      }

      long var25 = 1L;

      while (var23.size > 0) {
         int var16 = var23.popIndex();

         for (int var20 : var22) {
            int var21 = var16 + var20;
            if (var10[var21] && var11[var21] == 0) {
               var25++;
               var11[var21] = var11[var16];
               var23.push(var9[var21], var25, var21);
            }
         }
      }

      for (int var26 = 0; var26 < var4; var26++) {
         for (int var27 = 0; var27 < var3; var27++) {
            var5[var26 * var3 + var27] = var11[(var26 + 1) * var6 + var27 + 1];
         }
      }
   }

   static int[] filterAndRelabel(int[] var0, int var1) {
      int var2 = 0;

      for (int var6 : var0) {
         var2 = Math.max(var2, var6);
      }

      int[] var8 = new int[var2 + 1];

      for (int var7 : var0) {
         var8[var7]++;
      }

      int[] var10 = new int[var2 + 1];
      int var12 = 0;

      for (int var14 = 1; var14 <= var2; var14++) {
         if (var8[var14] > 0 && var8[var14] >= var1) {
            var10[var14] = ++var12;
         }
      }

      int[] var15 = new int[var0.length];

      for (int var16 = 0; var16 < var0.length; var16++) {
         var15[var16] = var10[var0[var16]];
      }

      return var15;
   }

   private static final class Heap {
      double[] value;
      long[] age;
      int[] index;
      int size;

      Heap(int var1) {
         this.value = new double[var1];
         this.age = new long[var1];
         this.index = new int[var1];
      }

      private boolean smaller(int var1, int var2) {
         return this.value[var1] != this.value[var2] ? this.value[var1] < this.value[var2] : this.age[var1] < this.age[var2];
      }

      private void swap(int var1, int var2) {
         double var3 = this.value[var1];
         this.value[var1] = this.value[var2];
         this.value[var2] = var3;
         long var5 = this.age[var1];
         this.age[var1] = this.age[var2];
         this.age[var2] = var5;
         int var7 = this.index[var1];
         this.index[var1] = this.index[var2];
         this.index[var2] = var7;
      }

      void push(double var1, long var3, int var5) {
         if (this.size == this.value.length) {
            int var6 = this.value.length * 2;
            this.value = Arrays.copyOf(this.value, var6);
            this.age = Arrays.copyOf(this.age, var6);
            this.index = Arrays.copyOf(this.index, var6);
         }

         int var8 = this.size++;
         this.value[var8] = var1;
         this.age[var8] = var3;
         this.index[var8] = var5;

         while (var8 > 0) {
            int var7 = (var8 - 1) / 2;
            if (this.smaller(var7, var8)) {
               break;
            }

            this.swap(var8, var7);
            var8 = var7;
         }
      }

      int popIndex() {
         int var1 = this.index[0];
         this.size--;
         this.value[0] = this.value[this.size];
         this.age[0] = this.age[this.size];
         this.index[0] = this.index[this.size];
         int var2 = 0;

         while (true) {
            int var3 = 2 * var2 + 1;
            int var4 = 2 * var2 + 2;
            int var5 = var2;
            if (var3 < this.size && this.smaller(var3, var2)) {
               var5 = var3;
            }

            if (var4 < this.size && this.smaller(var4, var5)) {
               var5 = var4;
            }

            if (var5 == var2) {
               return var1;
            }

            this.swap(var2, var5);
            var2 = var5;
         }
      }
   }
}
