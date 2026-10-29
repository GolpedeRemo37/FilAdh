package org.filadh.fiji.processing;

import ij.ImagePlus;
import ij.gui.Overlay;
import ij.gui.PolygonRoi;
import ij.gui.Roi;
import ij.gui.Wand;
import ij.plugin.filter.EDM;
import ij.process.ByteProcessor;
import ij.process.ColorProcessor;
import ij.process.FloatProcessor;
import ij.process.ImageProcessor;
import ij.process.LUT;
import ij.process.ShortProcessor;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

public final class ImageOps {
   private ImageOps() {
   }

   public static int padSize(int var0) {
      return (var0 + 15) / 16 * 16;
   }

   private static ImageProcessor requireProcessor(ImagePlus var0, String var1) {
      if (var0 == null) {
         throw new IllegalArgumentException(var1 + " image is null");
      } else {
         ImageProcessor var2 = var0.getProcessor();
         if (var2 == null && var0.getStack() != null && var0.getStackSize() > 0) {
            int var3 = Math.max(1, Math.min(var0.getCurrentSlice(), var0.getStackSize()));
            var2 = var0.getStack().getProcessor(var3);
         }

         if (var2 == null) {
            throw new IllegalStateException(var1 + " image has no ImageProcessor: " + var0.getTitle());
         } else {
            return var2;
         }
      }
   }

   private static int reflectIndex(int var0, int var1) {
      if (var1 <= 1) {
         return 0;
      } else {
         while (var0 < 0 || var0 >= var1) {
            if (var0 < 0) {
               var0 = -var0;
            }

            if (var0 >= var1) {
               var0 = 2 * var1 - var0 - 2;
            }
         }

         return var0;
      }
   }

   public static float[] normalizedPadded(ImagePlus var0, int var1, int var2, boolean var3) {
      if (var1 > 0 && var2 > 0) {
         int var4 = var0.getWidth();
         int var5 = var0.getHeight();
         if (var4 > 0 && var5 > 0) {
            FloatProcessor var6 = requireProcessor(var0, "Normalization input").convertToFloatProcessor();
            float[] var7 = (float[])var6.getPixels();
            if (var7 != null && var7.length >= var4 * var5) {
               float var8 = Float.POSITIVE_INFINITY;
               float var9 = Float.NEGATIVE_INFINITY;

               for (float var13 : var7) {
                  if (Float.isFinite(var13)) {
                     var8 = Math.min(var8, var13);
                     var9 = Math.max(var9, var13);
                  }
               }

               if (!(var9 > var8)) {
                  var8 = 0.0F;
                  var9 = 1.0F;
               }

               float var19 = 1.0F / (var9 - var8 + 1.0E-8F);
               float[] var20 = new float[var1 * var2];

               for (int var21 = 0; var21 < var2; var21++) {
                  int var22 = var3 ? reflectIndex(var21, var5) : Math.min(var5 - 1, var21);
                  int var14 = var22 * var4;
                  int var15 = var21 * var1;

                  for (int var16 = 0; var16 < var1; var16++) {
                     int var17 = var3 ? reflectIndex(var16, var4) : Math.min(var4 - 1, var16);
                     float var18 = var7[var14 + var17];
                     if (!Float.isFinite(var18)) {
                        var18 = var8;
                     }

                     var20[var15 + var16] = Math.max(0.0F, Math.min(1.0F, (var18 - var8) * var19));
                  }
               }

               return var20;
            } else {
               throw new IllegalStateException("Image processor contains insufficient pixel data: " + var0.getTitle());
            }
         } else {
            throw new IllegalStateException("Image has invalid dimensions: " + var0.getTitle());
         }
      } else {
         throw new IllegalArgumentException("Padded dimensions must be positive");
      }
   }

   public static float[] binaryPadded(ImagePlus var0, int var1, int var2) {
      if (var0 == null) {
         throw new IllegalArgumentException("Binary image is null");
      } else if (var1 > 0 && var2 > 0) {
         int var3 = var0.getWidth();
         int var4 = var0.getHeight();
         if (var3 > 0 && var4 > 0) {
            ImageProcessor var5 = requireProcessor(var0, "Binary input");
            float[] var6 = new float[var1 * var2];

            for (int var7 = 0; var7 < var2; var7++) {
               int var8 = Math.min(var4 - 1, var7);
               int var9 = var7 * var1;

               for (int var10 = 0; var10 < var1; var10++) {
                  int var11 = Math.min(var3 - 1, var10);
                  var6[var9 + var10] = var5.getf(var11, var8) > 0.0F ? 1.0F : 0.0F;
               }
            }

            return var6;
         } else {
            throw new IllegalStateException("Binary image has invalid dimensions: " + var0.getTitle());
         }
      } else {
         throw new IllegalArgumentException("Padded dimensions must be positive");
      }
   }

   public static double sigmoid(double var0) {
      if (var0 >= 0.0) {
         double var4 = Math.exp(-var0);
         return 1.0 / (1.0 + var4);
      } else {
         double var2 = Math.exp(var0);
         return var2 / (1.0 + var2);
      }
   }

   public static ImagePlus floatImage(String var0, float[] var1, int var2, int var3) {
      if (var1 == null) {
         throw new IllegalArgumentException("Float image values are null");
      } else if (var2 > 0 && var3 > 0) {
         if (var1.length != var2 * var3) {
            throw new IllegalArgumentException("Float image contains " + var1.length + " values, expected " + var2 * var3);
         } else {
            FloatProcessor var4 = new FloatProcessor(var2, var3, var1);
            var4.setMinAndMax(0.0, 1.0);
            return new ImagePlus(var0, var4);
         }
      } else {
         throw new IllegalArgumentException("Float image dimensions must be positive");
      }
   }

   public static ImagePlus binaryImage(String var0, boolean[] var1, int var2, int var3) {
      if (var1 == null) {
         throw new IllegalArgumentException("Binary mask is null");
      } else if (var2 > 0 && var3 > 0) {
         if (var1.length != var2 * var3) {
            throw new IllegalArgumentException("Binary mask contains " + var1.length + " values, expected " + var2 * var3);
         } else {
            byte[] var4 = new byte[var2 * var3];

            for (int var5 = 0; var5 < var4.length; var5++) {
               var4[var5] = (byte)(var1[var5] ? -1 : 0);
            }

            return new ImagePlus(var0, new ByteProcessor(var2, var3, var4, null));
         }
      } else {
         throw new IllegalArgumentException("Binary image dimensions must be positive");
      }
   }

   public static ImagePlus labelImage(String var0, int[] var1, int var2, int var3) {
      if (var1 == null) {
         throw new IllegalArgumentException("Labels array is null");
      } else if (var2 > 0 && var3 > 0) {
         if (var1.length != var2 * var3) {
            throw new IllegalArgumentException("Labels array contains " + var1.length + " values, expected " + var2 * var3);
         } else {
            short[] var4 = new short[var2 * var3];
            int var5 = 0;

            for (int var6 = 0; var6 < var1.length; var6++) {
               int var7 = Math.max(0, Math.min(65535, var1[var6]));
               var4[var6] = (short)var7;
               var5 = Math.max(var5, var7);
            }

            ShortProcessor var9 = new ShortProcessor(var2, var3, var4, null);
            String var10 = var0 == null ? "Labels" : var0;
            ImagePlus var8 = new ImagePlus(var10 + "_Labels", var9);
            var8.setDisplayRange(0.0, Math.max(1, var5));
            var8.setLut(labelLut());
            return var8;
         }
      } else {
         throw new IllegalArgumentException("Label image dimensions must be positive");
      }
   }

   private static LUT labelLut() {
      byte[] var0 = new byte[256];
      byte[] var1 = new byte[256];
      byte[] var2 = new byte[256];
      var0[0] = 0;
      var1[0] = 0;
      var2[0] = 0;

      for (int var3 = 1; var3 < 256; var3++) {
         float var4 = (float)(var3 * 0.618033988749895 % 1.0);
         int var5 = Color.HSBtoRGB(var4, 0.85F, 1.0F);
         var0[var3] = (byte)(var5 >> 16 & 0xFF);
         var1[var3] = (byte)(var5 >> 8 & 0xFF);
         var2[var3] = (byte)(var5 & 0xFF);
      }

      return new LUT(var0, var1, var2);
   }

   public static ImagePlus orientationImage(String var0, float[] var1, boolean[] var2, boolean[] var3, int var4, int var5) {
      if (var1 != null && var2 != null && var3 != null) {
         int var6 = var4 * var5;
         if (var1.length == var6 && var2.length == var6 && var3.length == var6) {
            int[] var7 = new int[var6];

            for (int var8 = 0; var8 < var7.length; var8++) {
               var7[var8] = var3[var8] && var2[var8] ? Color.HSBtoRGB((float)(var1[var8] / Math.PI), 1.0F, 1.0F) & 16777215 : 0;
            }

            return new ImagePlus(var0, new ColorProcessor(var4, var5, var7));
         } else {
            throw new IllegalArgumentException("Orientation arrays do not match image dimensions");
         }
      } else {
         throw new IllegalArgumentException("Orientation arrays cannot be null");
      }
   }

   public static int maxLabel(int[] var0) {
      if (var0 == null) {
         return 0;
      } else {
         int var1 = 0;

         for (int var5 : var0) {
            var1 = Math.max(var1, var5);
         }

         return var1;
      }
   }

   private static int[] labelBoolean(boolean[] var0, int var1, int var2) {
      int[] var3 = new int[var0.length];
      int var4 = 0;
      ArrayDeque var5 = new ArrayDeque();

      for (int var6 = 0; var6 < var0.length; var6++) {
         if (var0[var6] && var3[var6] == 0) {
            var3[var6] = ++var4;
            var5.add(var6);

            while (!var5.isEmpty()) {
               int var7 = (Integer)var5.removeFirst();
               int var8 = var7 % var1;
               int var9 = var7 / var1;

               for (int var10 = -1; var10 <= 1; var10++) {
                  for (int var11 = -1; var11 <= 1; var11++) {
                     if (var11 != 0 || var10 != 0) {
                        int var13 = var8 + var11;
                        int var14 = var9 + var10;
                        int var12;
                        if (var13 >= 0 && var14 >= 0 && var13 < var1 && var14 < var2 && var0[var12 = var14 * var1 + var13] && var3[var12] == 0) {
                           var3[var12] = var4;
                           var5.add(var12);
                        }
                     }
                  }
               }
            }
         }
      }

      return var3;
   }

   private static float[] edm(boolean[] var0, int var1, int var2) {
      ImagePlus var3 = binaryImage("EDM_input", var0, var1, var2);

      float[] var6;
      try {
         FloatProcessor var4 = new EDM().makeFloatEDM(var3.getProcessor(), 0, false);
         float[] var5 = (float[])((float[])var4.getPixels()).clone();
         var6 = var5;
      } finally {
         var3.changes = false;
         var3.close();
      }

      return var6;
   }

   public static int[] markerWatershed(boolean[] var0, int var1, int var2, int var3, int var4) {
      if (var0 == null) {
         throw new IllegalArgumentException("Watershed mask is null");
      } else if (var0.length != var1 * var2) {
         throw new IllegalArgumentException("Watershed mask does not match image dimensions");
      } else {
         int[] var6 = labelBoolean(var0, var1, var2);
         int var7 = maxLabel(var6);
         float[] var8 = edm(var0, var1, var2);
         ArrayList var9 = new ArrayList(var7 + 1);

         for (int var5 = 0; var5 <= var7; var5++) {
            var9.add(new ArrayList());
         }

         for (int var31 = 0; var31 < var6.length; var31++) {
            if (var6[var31] > 0) {
               ((List)var9.get(var6[var31])).add(var31);
            }
         }

         int[] var10 = new int[var0.length];
         int var11 = 1;

         for (int var12 = 1; var12 <= var7; var12++) {
            List<Integer> var13 = (List<Integer>)var9.get(var12);
            if (var13.size() >= var4) {
               ArrayList<Integer> var14 = new ArrayList<>();
               int var15 = -1;
               float var16 = -1.0F;

               for (int var18 : var13) {
                  float var19 = var8[var18];
                  if (var19 > var16) {
                     var16 = var19;
                     var15 = var18;
                  }

                  int var20 = var18 % var1;
                  int var21 = var18 / var1;
                  boolean var22 = true;

                  for (int var23 = -1; var23 <= 1 && var22; var23++) {
                     for (int var24 = -1; var24 <= 1; var24++) {
                        if (var24 != 0 || var23 != 0) {
                           int var25 = var20 + var24;
                           int var26 = var21 + var23;
                           if (var25 >= 0 && var26 >= 0 && var25 < var1 && var26 < var2 && var8[var26 * var1 + var25] > var19) {
                              var22 = false;
                              break;
                           }
                        }
                     }
                  }

                  if (var22) {
                     var14.add(var18);
                  }
               }

               var14.sort(Comparator.<Integer>comparingDouble(var1x -> var8[var1x]).reversed());
               ArrayList<Integer> var32 = new ArrayList<>();
               int var33 = var3 * var3;

               for (int var35 : var14) {
                  int var37 = var35 % var1;
                  int var39 = var35 / var1;
                  boolean var43 = true;

                  for (int var27 : var32) {
                     int var28 = var37 - var27 % var1;
                     int var51;
                     if (var28 * var28 + (var51 = var39 - var27 / var1) * var51 < var33) {
                        var43 = false;
                        break;
                     }
                  }

                  if (var43) {
                     var32.add(var35);
                  }
               }

               if (var32.isEmpty() && var15 >= 0) {
                  var32.add(var15);
               }

               int[] var36 = new int[var0.length];
               PriorityQueue var38 = new PriorityQueue<>(Comparator.<ImageOps.QueuePixel>comparingDouble(var0x -> var0x.distance).reversed());

               for (int var40 = 0; var40 < var32.size(); var40++) {
                  int var44 = (Integer)var32.get(var40);
                  var36[var44] = var40 + 1;
                  var38.add(new ImageOps.QueuePixel(var44, var40 + 1, var8[var44]));
               }

               while (!var38.isEmpty()) {
                  ImageOps.QueuePixel var41 = (ImageOps.QueuePixel)var38.remove();
                  if (var36[var41.index] == var41.label) {
                     int var45 = var41.index % var1;
                     int var48 = var41.index / var1;

                     for (int var52 = -1; var52 <= 1; var52++) {
                        for (int var56 = -1; var56 <= 1; var56++) {
                           if (var56 != 0 || var52 != 0) {
                              int var29 = var45 + var56;
                              int var30 = var48 + var52;
                              int var58;
                              if (var29 >= 0 && var30 >= 0 && var29 < var1 && var30 < var2 && var6[var58 = var30 * var1 + var29] == var12 && var36[var58] == 0) {
                                 var36[var58] = var41.label;
                                 var38.add(new ImageOps.QueuePixel(var58, var41.label, var8[var58]));
                              }
                           }
                        }
                     }
                  }
               }

               int[] var42 = new int[var32.size() + 1];

               for (int var49 : var13) {
                  if (var36[var49] > 0) {
                     int var53 = var36[var49];
                     var42[var53]++;
                  }
               }

               int[] var50 = new int[var32.size() + 1];

               for (int var54 = 1; var54 < var50.length; var54++) {
                  if (var42[var54] >= var4) {
                     var50[var54] = var11++;
                  }
               }

               for (int var57 : var13) {
                  int var59 = var36[var57];
                  if (var59 > 0 && var50[var59] > 0) {
                     var10[var57] = var50[var59];
                  }
               }
            }
         }

         return var10;
      }
   }

   public static Overlay labelOverlay(int[] var0, int var1, int var2) {
      Overlay var3 = new Overlay();

      for (Roi var7 : labelRois(var0, var1, var2, "Object", Color.YELLOW)) {
         var3.add(var7);
      }

      return var3;
   }

   public static Overlay roiOverlay(Roi[] var0) {
      Overlay var1 = new Overlay();
      if (var0 != null) {
         for (Roi var5 : var0) {
            if (var5 != null) {
               var1.add((Roi)var5.clone());
            }
         }
      }

      return var1;
   }

   public static Roi[] labelRois(int[] var0, int var1, int var2, String var3, Color var4) {
      short[] var5 = new short[var0.length];
      int var6 = 0;
      int[] var7 = new int[Math.max(1, maxLabel(var0) + 1)];
      Arrays.fill(var7, -1);

      for (int var8 = 0; var8 < var0.length; var8++) {
         int var9 = Math.max(0, Math.min(65535, var0[var8]));
         var5[var8] = (short)var9;
         var6 = Math.max(var6, var9);
         if (var9 > 0 && var7[var9] < 0) {
            var7[var9] = var8;
         }
      }

      ShortProcessor var14 = new ShortProcessor(var1, var2, var5, null);
      ArrayList<Roi> var15 = new ArrayList<>();

      for (int var10 = 1; var10 <= var6; var10++) {
         int var11 = var7[var10];
         if (var11 >= 0) {
            Wand var12 = new Wand(var14);
            var12.autoOutline(var11 % var1, var11 / var1, var10, var10, 8);
            if (var12.npoints > 1) {
               PolygonRoi var13 = new PolygonRoi(var12.xpoints, var12.ypoints, var12.npoints, 4);
               var13.setStrokeColor(var4 == null ? Color.YELLOW : var4);
               var13.setStrokeWidth(1.5);
               var13.setName(String.format("%s_%05d", var3 == null ? "Object" : var3, var10));
               var13.setProperty("FilAdh.ObjectID", String.valueOf(var10));
               var15.add(var13);
            }
         }
      }

      return var15.toArray(new Roi[var15.size()]);
   }

   public static LUT classifierLut() {
      byte[] var0 = new byte[256];
      byte[] var1 = new byte[256];
      byte[] var2 = new byte[256];
      Color[] var3 = new Color[]{Color.BLACK, new Color(0, 190, 190), Color.MAGENTA, Color.YELLOW};

      for (int var4 = 0; var4 < var3.length; var4++) {
         var0[var4] = (byte)var3[var4].getRed();
         var1[var4] = (byte)var3[var4].getGreen();
         var2[var4] = (byte)var3[var4].getBlue();
      }

      return new LUT(var0, var1, var2);
   }

   private static final class QueuePixel {
      final int index;
      final int label;
      final float distance;

      QueuePixel(int var1, int var2, float var3) {
         this.index = var1;
         this.label = var2;
         this.distance = var3;
      }
   }
}
