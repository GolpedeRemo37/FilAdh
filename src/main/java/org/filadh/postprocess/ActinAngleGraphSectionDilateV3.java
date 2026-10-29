package org.filadh.postprocess;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.Map.Entry;

public final class ActinAngleGraphSectionDilateV3 {
   private static final int[][] N8 = new int[][]{{-1, -1}, {-1, 0}, {-1, 1}, {0, -1}, {0, 1}, {1, -1}, {1, 0}, {1, 1}};
   private static final int[][] N4 = new int[][]{{-1, 0}, {0, -1}, {0, 1}, {1, 0}};
   private static final byte[] ZHANG_SUEN_LUT = new byte[]{
      0,
      0,
      0,
      1,
      0,
      0,
      1,
      3,
      0,
      0,
      3,
      1,
      1,
      0,
      1,
      3,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      2,
      0,
      2,
      0,
      3,
      0,
      3,
      3,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      3,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      2,
      0,
      0,
      0,
      3,
      0,
      2,
      2,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      2,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      2,
      0,
      0,
      0,
      2,
      0,
      0,
      0,
      3,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      3,
      0,
      0,
      0,
      3,
      0,
      2,
      0,
      0,
      0,
      3,
      1,
      0,
      0,
      1,
      3,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      1,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      1,
      3,
      1,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      2,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      2,
      3,
      1,
      3,
      0,
      0,
      1,
      3,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      1,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      2,
      3,
      0,
      1,
      0,
      0,
      0,
      1,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      0,
      3,
      3,
      0,
      1,
      0,
      0,
      0,
      0,
      2,
      2,
      0,
      0,
      2,
      0,
      0,
      0
   };

   private ActinAngleGraphSectionDilateV3() {
   }

   public static ActinAngleGraphSectionDilateV3.Result process(
      boolean[] var0, float[] var1, boolean[] var2, int var3, int var4, ActinAngleGraphSectionDilateV3.Config var5
   ) {
      if (var0 == null) {
         throw new IllegalArgumentException("inputMask is null");
      } else {
         int var6 = var3 * var4;
         if (var3 > 0 && var4 > 0 && var0.length == var6) {
            if (var1 != null && var1.length != var6) {
               throw new IllegalArgumentException("tangentAngle length mismatch");
            } else if (var2 != null && var2.length != var6) {
               throw new IllegalArgumentException("tangentValid length mismatch");
            } else {
               if (var5 == null) {
                  var5 = new ActinAngleGraphSectionDilateV3.Config();
               }

               long var7 = System.nanoTime();
               boolean[] var9 = (boolean[])var0.clone();
               int var10 = countTrue(var9);
               long var11 = System.nanoTime();
               boolean[] var13 = skeletonize(var9, var3, var4);
               int var14 = countTrue(var13);
               if (var5.maxBranchLengthPx > 0) {
                  var13 = removeShortTerminalBranches(var13, var3, var4, var5.maxBranchLengthPx);
               }

               int var15 = countTrue(var13);
               int[] var16 = skeletonDegrees(var13, var3, var4);
               long var17 = System.nanoTime();
               ActinAngleGraphSectionDilateV3.JunctionResult var19 = junctionCutsAndBridges(
                  var13,
                  var16,
                  var9,
                  var1,
                  var2,
                  var3,
                  var4,
                  var5.junctionMinArms,
                  var5.junctionArmLengthPx,
                  var5.tangentSampleRadiusPx,
                  var5.minValidTangentPx,
                  var5.junctionReconnectOppositeArms,
                  var5.junctionSameAngleDeg,
                  var5.junctionOppositeDirDeg,
                  var5.junctionMaxBridgePx
               );
               boolean[] var20 = diskPointsAround(indicesOfTrue(var19.junctionCore), var3, var4, var5.junctionCutRadiusPx);
               boolean[] var21 = null;
               if (var5.suppressPathCutsNearJunctionPx > 0 && anyTrue(var19.junctionCore)) {
                  var21 = binaryDilation(var19.junctionCore, var3, var4, var5.suppressPathCutsNearJunctionPx);
               }

               ActinAngleGraphSectionDilateV3.Pair var22 = pathAngleCutPoints(
                  var13,
                  var16,
                  var3,
                  var4,
                  var5.pathAngleJumpDeg,
                  var5.angleWindowPx,
                  var5.minCutSpacingPx,
                  var1,
                  var2,
                  var5.tangentSampleRadiusPx,
                  var5.minValidTangentPx,
                  var21
               );
               ArrayList var23 = (ArrayList)var22.a;
               int var24 = (Integer)var22.b;
               boolean[] var25 = diskPointsAround(var23, var3, var4, var5.cutRadiusPx);
               boolean[] var26 = new boolean[var6];
               boolean[] var27 = new boolean[var6];

               for (int var28 = 0; var28 < var6; var28++) {
                  var26[var28] = (var20[var28] || var25[var28]) && var13[var28];
                  var27[var28] = var13[var28] && !var26[var28];
               }

               int[] var64 = addJunctionBridges(var27, var19.bridgePairs, var26, var9, var3, var4, var5.junctionMaxBridgePx, var5.junctionBridgeRadiusPx);
               int var29 = var64[0];
               int var30 = var64[1];
               int var31 = var5.cutGapRadiusPx < 0 ? Math.max(var5.cutRadiusPx, var5.junctionCutRadiusPx) : var5.cutGapRadiusPx;
               boolean[] var32 = new boolean[var6];
               if (var5.keepCutGaps) {
                  ArrayList var33 = new ArrayList(var23);

                  for (int var35 : indicesOfTrue(var19.junctionCore)) {
                     var33.add(var35);
                  }

                  if (!var33.isEmpty()) {
                     var32 = diskPointsAround(var33, var3, var4, var31);

                     for (int var66 = 0; var66 < var6; var66++) {
                        var32[var66] = var32[var66] && var9[var66] && !var27[var66];
                     }
                  }
               }

               boolean[] var65 = new boolean[var6];

               for (int var67 = 0; var67 < var6; var67++) {
                  var65[var67] = var9[var67] && !var32[var67];
               }

               long var68 = System.nanoTime();
               ActinAngleGraphSectionDilateV3.Labels var36 = labelBoolean(var27, var3, var4, var5.connectivity);
               int var37 = var36.count;
               ActinAngleGraphSectionDilateV3.Pair var38 = filterLabelsBySkeletonLength(var36.data, var3, var4, var5.minSkeletonPixels);
               int[] var39 = (int[])var38.a;
               int var40 = (Integer)var38.b;
               ActinAngleGraphSectionDilateV3.Pair var41 = filterLabelsByArea(var39, var5.minSize);
               var39 = (int[])var41.a;
               int var42 = (Integer)var41.b;
               LinkedHashMap var43 = new LinkedHashMap();
               int var44 = 0;
               int var45 = 0;
               if (var5.finalJunctionCleanup) {
                  ActinAngleGraphSectionDilateV3.Pair var46 = removeWithinLabelJunctions(
                     var39, var3, var4, var5.finalJunctionCutRadiusPx, var5.finalConnectivity
                  );
                  var39 = (int[])var46.a;
                  var43.putAll((Map)var46.b);
                  var38 = filterLabelsBySkeletonLength(var39, var3, var4, var5.minSkeletonPixels);
                  var39 = (int[])var38.a;
                  var44 = (Integer)var38.b;
                  var41 = filterLabelsByArea(var39, var5.minSize);
                  var39 = (int[])var41.a;
                  var45 = (Integer)var41.b;
               } else {
                  ActinAngleGraphSectionDilateV3.Pair var77 = relabelConnectedPiecesByLabel(var39, var3, var4, var5.finalConnectivity);
                  var39 = (int[])var77.a;
                  var43.put("final_junction_labels_cleaned", 0);
                  var43.put("final_junction_pixels_removed", 0);
                  var43.put("final_disconnected_extra_pieces", var77.b);
               }

               long var78 = System.nanoTime();
               int[] var48 = (int[])var39.clone();
               int var49 = 0;
               int var50 = 0;

               for (int var51 = 0; var51 < Math.max(0, var5.initialDilationIterations); var51++) {
                  ActinAngleGraphSectionDilateV3.GrowthResult var52 = simultaneousLabelGrowth(var48, null, null, var3, var4);
                  var48 = var52.labels;
                  if (var52.changed == 0) {
                     break;
                  }

                  var49 += var52.changed;
                  var50++;
               }

               int var83 = 0;
               int var84 = 0;
               HashSet var53 = labelSet(var48);

               for (int var54 = 1; var54 <= Math.max(0, var5.maxAdaptiveDilationIterations) && !var53.isEmpty(); var54++) {
                  boolean[] var55 = new boolean[var6];

                  for (int var56 = 0; var56 < var6; var56++) {
                     var55[var56] = !var65[var56];
                  }

                  boolean[] var87 = binaryDilationDisk1(var55, var3, var4);
                  HashSet var57 = new HashSet();

                  for (int var58 = 0; var58 < var6; var58++) {
                     if (var87[var58] && var48[var58] != 0) {
                        var57.add(var48[var58]);
                     }
                  }

                  HashSet var90 = new HashSet(var53);
                  var90.removeAll(var57);
                  if (var90.isEmpty()) {
                     break;
                  }

                  ActinAngleGraphSectionDilateV3.GrowthResult var59 = simultaneousLabelGrowth(var48, var65, var90, var3, var4);
                  if (var59.candidateLabels.length == 0 || var59.changed == 0) {
                     break;
                  }

                  var48 = var59.labels;
                  var83 += var59.changed;
                  var84 = var54;
                  var53.clear();

                  for (int var63 : var59.candidateLabels) {
                     var53.add(var63);
                  }
               }

               ActinAngleGraphSectionDilateV3.Pair var85 = relabelConnectedPiecesByLabel(var48, var3, var4, var5.finalConnectivity);
               var48 = (int[])var85.a;
               var43.put("final_disconnected_extra_pieces", (Integer)var43.get("final_disconnected_extra_pieces") + (Integer)var85.b);
               var38 = filterLabelsBySkeletonLength(var48, var3, var4, var5.finalMinSkeletonPixels);
               var48 = (int[])var38.a;
               int var86 = (Integer)var38.b;
               var41 = filterLabelsByArea(var48, var5.minSize);
               var48 = (int[])var41.a;
               int var88 = (Integer)var41.b;
               var48 = relabelConnectedPiecesByLabel(var48, var3, var4, var5.finalConnectivity).a;
               long var89 = System.nanoTime();
               ActinAngleGraphSectionDilateV3.Stats var91 = new ActinAngleGraphSectionDilateV3.Stats();
               put(var91, "foreground_pixels", var10);
               put(var91, "skeleton_pixels_before_branch_removal", var14);
               put(var91, "skeleton_pixels", var15);
               put(var91, "branch_pruned_pixels", var14 - var15);
               put(var91, "path_cut_points", var23.size());
               put(var91, "path_cut_candidates", var24);
               put(var91, "junction_cut_pixels", countTrue(var20));
               put(var91, "total_cut_pixels_on_skeleton", countTrue(var26));
               put(var91, "keep_cut_gaps", var5.keepCutGaps ? 1 : 0);
               put(var91, "cut_gap_radius_px", var31);
               put(var91, "cut_gap_pixels", countTrue(var32));
               put(var91, "bridge_pairs_requested", var19.bridgePairs.size());
               put(var91, "bridges_kept", var29);
               put(var91, "bridge_pixels", var30);
               put(var91, "seed_labels_before_filter", var37);
               put(var91, "seed_labels", max(var39));
               put(var91, "seed_length_removed", var40);
               put(var91, "seed_area_removed", var42);
               put(var91, "seed_length_removed_after_cleanup", var44);
               put(var91, "seed_area_removed_after_cleanup", var45);
               put(var91, "initial_dilation_rule", "mandatory_unmasked_disk1_before_strict_adaptive");
               put(var91, "initial_dilation_iterations_done", var50);
               put(var91, "initial_dilation_pixels_added", var49);
               put(var91, "adaptive_dilation_rule", "strict_full_disk1_must_fit_after_mandatory_recovery");
               put(var91, "adaptive_dilation_iterations", var84);
               put(var91, "adaptive_dilation_pixels_added", var83);
               put(var91, "final_length_removed", var86);
               put(var91, "final_area_removed", var88);

               for (Entry var94 : (Iterable<Entry>)var43.entrySet()) {
                  put(var91, (String)var94.getKey(), var94.getValue());
               }

               put(var91, "junction_clusters", var19.clusters);
               put(var91, "junction_split_clusters", var19.splitClusters);
               put(var91, "junction_arms", var19.arms);
               put(var91, "junction_opposite_pairs", var19.oppositePairs);
               put(var91, "junction_bridges_requested", var19.bridgesRequested);
               put(var91, "final_labels", max(var48));
               put(var91, "labelled_pixels", countNonzero(var48));
               int var93 = 0;
               int var95 = 0;

               for (int var96 = 0; var96 < var6; var96++) {
                  if (var9[var96] && var48[var96] == 0) {
                     var93++;
                  }

                  if (!var9[var96] && var48[var96] != 0) {
                     var95++;
                  }
               }

               put(var91, "unassigned_mask_pixels", var93);
               put(var91, "labelled_outside_mask_pixels", var95);
               put(var91, "mask_s", seconds(var11 - var7));
               put(var91, "skeleton_s", seconds(var17 - var11));
               put(var91, "cut_s", seconds(var68 - var17));
               put(var91, "seed_s", seconds(var78 - var68));
               put(var91, "dilate_s", seconds(var89 - var78));
               put(var91, "postprocess_s", seconds(var89 - var7));
               return new ActinAngleGraphSectionDilateV3.Result(var48, var91);
            }
         } else {
            throw new IllegalArgumentException("Invalid image dimensions or mask length");
         }
      }
   }

   private static void put(ActinAngleGraphSectionDilateV3.Stats var0, String var1, Object var2) {
      var0.values.put(var1, var2);
   }

   private static double seconds(long var0) {
      return Math.round(var0 / 1.0E9 * 10000.0) / 10000.0;
   }

   public static boolean[] debugSkeletonize(boolean[] var0, int var1, int var2) {
      return skeletonize(var0, var1, var2);
   }

   private static boolean[] skeletonize(boolean[] var0, int var1, int var2) {
      int var3 = var1 + 2;
      int var4 = var2 + 2;
      boolean[] var5 = new boolean[var3 * var4];

      for (int var6 = 0; var6 < var2; var6++) {
         System.arraycopy(var0, var6 * var1, var5, (var6 + 1) * var3 + 1, var1);
      }

      boolean[] var16 = (boolean[])var5.clone();
      boolean var7 = true;

      while (var7) {
         var7 = false;

         for (int var8 = 0; var8 < 2; var8++) {
            boolean var9 = var8 == 0;

            for (int var10 = 1; var10 < var4 - 1; var10++) {
               int var11 = var10 * var3;

               for (int var12 = 1; var12 < var3 - 1; var12++) {
                  int var13 = var11 + var12;
                  if (var5[var13]) {
                     int var14 = (var5[var13 - var3 - 1] ? 1 : 0)
                        + (var5[var13 - var3] ? 2 : 0)
                        + (var5[var13 - var3 + 1] ? 4 : 0)
                        + (var5[var13 + 1] ? 8 : 0)
                        + (var5[var13 + var3 + 1] ? 16 : 0)
                        + (var5[var13 + var3] ? 32 : 0)
                        + (var5[var13 + var3 - 1] ? 64 : 0)
                        + (var5[var13 - 1] ? 128 : 0);
                     int var15 = ZHANG_SUEN_LUT[var14] & 255;
                     if (var15 == 3 || var15 == 1 && var9 || var15 == 2 && !var9) {
                        var16[var13] = false;
                        var7 = true;
                     }
                  }
               }
            }

            System.arraycopy(var16, 0, var5, 0, var5.length);
         }
      }

      boolean[] var17 = new boolean[var1 * var2];

      for (int var18 = 0; var18 < var2; var18++) {
         System.arraycopy(var5, (var18 + 1) * var3 + 1, var17, var18 * var1, var1);
      }

      return var17;
   }

   private static int[] skeletonDegrees(boolean[] var0, int var1, int var2) {
      int[] var3 = new int[var0.length];

      for (int var4 = 0; var4 < var0.length; var4++) {
         if (var0[var4]) {
            var3[var4] = neighbors(var4, var0, var1, var2, 2).length;
         }
      }

      return var3;
   }

   private static int[] neighbors(int var0, boolean[] var1, int var2, int var3, int var4) {
      int var5 = var0 / var2;
      int var6 = var0 % var2;
      int[][] var7 = var4 == 1 ? N4 : N8;
      int[] var8 = new int[var7.length];
      int var9 = 0;

      for (int[] var13 : var7) {
         int var14 = var5 + var13[0];
         int var15 = var6 + var13[1];
         if (var14 >= 0 && var14 < var3 && var15 >= 0 && var15 < var2) {
            int var16 = var14 * var2 + var15;
            if (var1[var16]) {
               var8[var9++] = var16;
            }
         }
      }

      return Arrays.copyOf(var8, var9);
   }

   private static boolean[] removeShortTerminalBranches(boolean[] var0, int var1, int var2, int var3) {
      boolean[] var4 = (boolean[])var0.clone();
      int[] var5 = skeletonDegrees(var0, var1, var2);
      ArrayList var6 = new ArrayList();
      HashSet var7 = new HashSet();

      for (int var8 = 0; var8 < var0.length; var8++) {
         if (var0[var8] && var5[var8] == 1) {
            var6.add(var8);
         }

         if (var0[var8] && var5[var8] >= 3) {
            var7.add(var8);
         }
      }

      for (int var9 : (Iterable<Integer>)var6) {
         if (var4[var9]) {
            ArrayList var10 = new ArrayList();
            var10.add(var9);
            int var11 = -1;
            int var12 = var9;
            HashSet var13 = new HashSet();
            var13.add(var9);

            while (var10.size() <= var3) {
               int[] var14 = neighbors(var12, var4, var1, var2, 2);
               ArrayList var15 = new ArrayList();

               for (int var19 : var14) {
                  if (var19 != var11 && !var13.contains(var19)) {
                     var15.add(var19);
                  }
               }

               if (var15.isEmpty()) {
                  break;
               }

               int var22 = (Integer)var15.get(0);
               var10.add(var22);
               var13.add(var22);
               var11 = var12;
               var12 = var22;
               if (var7.contains(var22)) {
                  break;
               }
            }

            if (var7.contains(var12) && var10.size() - 1 < var3) {
               for (int var21 = 0; var21 < var10.size() - 1; var21++) {
                  var4[(Integer)var10.get(var21)] = false;
               }
            }
         }
      }

      return var4;
   }

   private static ArrayList<ArrayList<Integer>> orderedSkeletonPaths(boolean[] var0, int[] var1, int var2, int var3) {
      ArrayList var4 = new ArrayList();
      ArrayList var5 = new ArrayList();

      for (int var6 = 0; var6 < var0.length; var6++) {
         if (var0[var6]) {
            var4.add(var6);
            if (var1[var6] != 2) {
               var5.add(var6);
            }
         }
      }

      HashSet var17 = new HashSet();
      ArrayList var7 = new ArrayList();

      for (int var9 : (Iterable<Integer>)var5) {
         for (int var13 : neighbors(var9, var0, var2, var3, 2)) {
            long var14 = edgeKey(var9, var13);
            if (!var17.contains(var14)) {
               ArrayList var16 = followPath(var9, var13, var0, var1, var2, var3, var17);
               if (var16.size() >= 2) {
                  var7.add(var16);
               }
            }
         }
      }

      for (int var19 : (Iterable<Integer>)var4) {
         int[] var20 = neighbors(var19, var0, var2, var3, 2);
         if (var20.length == 0) {
            var7.add(new ArrayList<>(Collections.singletonList(var19)));
         } else {
            long var21 = edgeKey(var19, var20[0]);
            if (!var17.contains(var21)) {
               ArrayList var22 = followPath(var19, var20[0], var0, var1, var2, var3, var17);
               if (var22.size() >= 2) {
                  var7.add(var22);
               }
            }
         }
      }

      return var7;
   }

   private static ArrayList<Integer> followPath(int var0, int var1, boolean[] var2, int[] var3, int var4, int var5, HashSet<Long> var6) {
      ArrayList var7 = new ArrayList();
      var7.add(var0);
      int var8 = var0;
      int var9 = var1;

      while (true) {
         long var10 = edgeKey(var8, var9);
         if (var6.contains(var10)) {
            break;
         }

         var6.add(var10);
         var7.add(var9);
         if (var3[var9] != 2) {
            break;
         }

         int[] var12 = neighbors(var9, var2, var4, var5, 2);
         int var13 = -1;

         for (int var17 : var12) {
            if (var17 != var8) {
               var13 = var17;
               break;
            }
         }

         if (var13 < 0) {
            break;
         }

         var8 = var9;
         var9 = var13;
      }

      return var7;
   }

   private static long edgeKey(int var0, int var1) {
      int var2 = Math.min(var0, var1);
      int var3 = Math.max(var0, var1);
      return (long)var2 << 32 ^ var3 & 4294967295L;
   }

   private static ActinAngleGraphSectionDilateV3.Pair<ArrayList<Integer>, Integer> pathAngleCutPoints(
      boolean[] var0, int[] var1, int var2, int var3, double var4, int var6, int var7, float[] var8, boolean[] var9, int var10, int var11, boolean[] var12
   ) {
      int var13 = Math.max(1, var6);
      ArrayList var14 = new ArrayList();
      int var15 = 0;

      for (ArrayList var17 : orderedSkeletonPaths(var0, var1, var2, var3)) {
         int var18 = var17.size();
         if (var18 >= 2 * var13 + 2) {
            ArrayList var19 = new ArrayList();

            for (int var20 = var13; var20 < var18 - var13; var20++) {
               int var21 = (Integer)var17.get(var20);
               if (var12 == null || !var12[var21]) {
                  int var22 = (Integer)var17.get(var20 - var13);
                  int var23 = (Integer)var17.get(var20 + var13);
                  double var24 = var21 / var2 - var22 / var2;
                  double var26 = var21 % var2 - var22 % var2;
                  double var28 = var23 / var2 - var21 / var2;
                  double var30 = var23 % var2 - var21 % var2;
                  double var32 = geometryDeltaDeg(var24, var26, var28, var30);
                  double[] var34 = tangentAnglesForPath(var17, var20 - var13, var20, var8, var9, var2, var3, var10);
                  double[] var35 = tangentAnglesForPath(var17, var20, var20 + var13, var8, var9, var2, var3, var10);
                  if (var34.length >= var11 && var35.length >= var11) {
                     Double var36 = meanUndirectedAngle(var34);
                     Double var37 = meanUndirectedAngle(var35);
                     if (var36 != null && var37 != null) {
                        var32 = Math.max(var32, undirectedDeltaDeg(var36, var37));
                     }
                  }

                  if (var32 >= var4) {
                     var19.add(new double[]{var20, var32});
                  }
               }
            }

            Collections.sort(var19, new Comparator<double[]>() {
               public int compare(double[] var1, double[] var2x) {
                  return Double.compare(var2x[1], var1[1]);
               }
            });
            ArrayList var39 = new ArrayList();

            for (double[] var41 : (Iterable<double[]>)var19) {
               int var42 = (int)var41[0];
               boolean var43 = true;

               for (int var44 : (Iterable<Integer>)var39) {
                  if (Math.abs(var42 - var44) < var7) {
                     var43 = false;
                     break;
                  }
               }

               if (var43) {
                  var39.add(var42);
                  var14.add((Integer)var17.get(var42));
                  var15++;
               }
            }
         }
      }

      TreeSet var38 = new TreeSet(var14);
      return new ActinAngleGraphSectionDilateV3.Pair<>(new ArrayList<>(var38), var15);
   }

   private static double[] tangentAnglesForPath(ArrayList<Integer> var0, int var1, int var2, float[] var3, boolean[] var4, int var5, int var6, int var7) {
      if (var3 != null && var4 != null) {
         ArrayList var8 = new ArrayList();

         for (int var9 = var1; var9 <= var2; var9++) {
            gatherTangent((Integer)var0.get(var9), var3, var4, var5, var6, var7, var8);
         }

         double[] var11 = new double[var8.size()];

         for (int var10 = 0; var10 < var11.length; var10++) {
            var11[var10] = (Double)var8.get(var10);
         }

         return var11;
      } else {
         return new double[0];
      }
   }

   private static double[] tangentAnglesForIndices(int[] var0, float[] var1, boolean[] var2, int var3, int var4, int var5) {
      if (var1 != null && var2 != null) {
         ArrayList var6 = new ArrayList();

         for (int var10 : var0) {
            gatherTangent(var10, var1, var2, var3, var4, var5, var6);
         }

         double[] var11 = new double[var6.size()];

         for (int var12 = 0; var12 < var11.length; var12++) {
            var11[var12] = (Double)var6.get(var12);
         }

         return var11;
      } else {
         return new double[0];
      }
   }

   private static void gatherTangent(int var0, float[] var1, boolean[] var2, int var3, int var4, int var5, ArrayList<Double> var6) {
      int var7 = var0 / var3;
      int var8 = var0 % var3;
      int var9 = Math.max(0, var5);
      int var10 = var9 * var9;
      if (var9 == 0) {
         if (var2[var0]) {
            var6.add((double)var1[var0]);
         }
      } else {
         for (int var11 = -var9; var11 <= var9; var11++) {
            for (int var12 = -var9; var12 <= var9; var12++) {
               if (var11 * var11 + var12 * var12 <= var10) {
                  int var13 = var7 + var11;
                  int var14 = var8 + var12;
                  if (var13 >= 0 && var13 < var4 && var14 >= 0 && var14 < var3) {
                     int var15 = var13 * var3 + var14;
                     if (var2[var15]) {
                        var6.add((double)var1[var15]);
                     }
                  }
               }
            }
         }
      }
   }

   private static Double meanUndirectedAngle(double[] var0) {
      if (var0.length == 0) {
         return null;
      } else {
         double var1 = 0.0;
         double var3 = 0.0;

         for (double var8 : var0) {
            var1 += Math.cos(2.0 * var8);
            var3 += Math.sin(2.0 * var8);
         }

         var1 /= var0.length;
         var3 /= var0.length;
         if (Math.abs(var1) < 1.0E-12 && Math.abs(var3) < 1.0E-12) {
            return null;
         } else {
            double var12 = 0.5 * Math.atan2(var3, var1);
            if (var12 < 0.0) {
               var12 += Math.PI;
            }

            return var12;
         }
      }
   }

   private static double undirectedDeltaDeg(double var0, double var2) {
      double var4 = Math.abs(((var0 - var2 + (Math.PI / 2)) % Math.PI + Math.PI) % Math.PI - (Math.PI / 2));
      return Math.toDegrees(var4);
   }

   private static double vectorAngleYX(double var0, double var2) {
      if (Math.hypot(var0, var2) <= 1.0E-8) {
         return Double.NaN;
      } else {
         double var4 = Math.atan2(var0, var2) % Math.PI;
         if (var4 < 0.0) {
            var4 += Math.PI;
         }

         return var4;
      }
   }

   private static double geometryDeltaDeg(double var0, double var2, double var4, double var6) {
      double var8 = vectorAngleYX(var0, var2);
      double var10 = vectorAngleYX(var4, var6);
      return !Double.isNaN(var8) && !Double.isNaN(var10) ? undirectedDeltaDeg(var8, var10) : 0.0;
   }

   private static ActinAngleGraphSectionDilateV3.JunctionResult junctionCutsAndBridges(
      boolean[] var0,
      int[] var1,
      boolean[] var2,
      float[] var3,
      boolean[] var4,
      final int var5,
      int var6,
      int var7,
      int var8,
      int var9,
      int var10,
      boolean var11,
      double var12,
      double var14,
      double var16
   ) {
      ActinAngleGraphSectionDilateV3.JunctionResult var18 = new ActinAngleGraphSectionDilateV3.JunctionResult();
      int var19 = var5 * var6;
      var18.junctionCore = new boolean[var19];

      for (int var20 = 0; var20 < var19; var20++) {
         var18.junctionCore[var20] = var0[var20] && var1[var20] >= 3;
      }

      if (!anyTrue(var18.junctionCore)) {
         return var18;
      } else {
         ActinAngleGraphSectionDilateV3.Labels var58 = labelBoolean(var18.junctionCore, var5, var6, 2);
         boolean[] var21 = new boolean[var19];

         for (int var22 = 0; var22 < var19; var22++) {
            var21[var22] = var0[var22] && !var18.junctionCore[var22];
         }

         ActinAngleGraphSectionDilateV3.Labels var59 = labelBoolean(var21, var5, var6, 2);
         ArrayList var23 = groupByLabel(var58.data, var58.count);
         ArrayList var24 = groupByLabel(var59.data, var59.count);
         var7 = Math.max(2, var7);
         var8 = Math.max(2, var8);

         for (int var25 = 1; var25 <= var58.count; var25++) {
            ArrayList var26 = (ArrayList)var23.get(var25);
            if (!var26.isEmpty()) {
               var18.clusters++;
               double var27 = 0.0;
               double var29 = 0.0;

               for (int var32 : (Iterable<Integer>)var26) {
                  var27 += var32 / var5;
                  var29 += var32 % var5;
               }

               var27 /= var26.size();
               var29 /= var26.size();
               final double centerY=var27,centerX=var29;
               TreeSet var62 = new TreeSet();

               for (int var33 : (Iterable<Integer>)var26) {
                  for (int var37 : neighbors(var33, var0, var5, var6, 2)) {
                     if (!var18.junctionCore[var37]) {
                        int var38 = var59.data[var37];
                        if (var38 > 0) {
                           var62.add(var38);
                        }
                     }
                  }
               }

               if (var62.size() >= var7) {
                  var18.splitClusters++;
                  ArrayList var64 = new ArrayList();

                  for (int var67 : (Iterable<Integer>)var62) {
                     ArrayList var70 = (ArrayList)var24.get(var67);
                     if (!var70.isEmpty()) {
                        Collections.sort(var70, new Comparator<Integer>() {
                           public int compare(Integer var1, Integer var2x) {
                              double var3x = Math.hypot(var1 / var5 - centerY, var1 % var5 - centerX);
                              double var5x = Math.hypot(var2x / var5 - centerY, var2x % var5 - centerX);
                              return Double.compare(var3x, var5x);
                           }
                        });
                        int var40 = Math.min(var70.size(), var8);
                        int var41 = Math.min(var70.size(), Math.max(var8 * 4, var8 + 32));
                        int[] var42 = new int[var40];

                        for (int var43 = 0; var43 < var40; var43++) {
                           var42[var43] = (Integer)var70.get(var43);
                        }

                        int[] var81 = new int[var41];

                        for (int var44 = 0; var44 < var41; var44++) {
                           var81[var44] = (Integer)var70.get(var44);
                        }

                        int var82 = var42[var42.length - 1];
                        double var45 = var82 / var5 - var27;
                        double var47 = var82 % var5 - var29;
                        double var49 = Math.hypot(var45, var47);
                        if (!(var49 <= 1.0E-8)) {
                           double var51 = vectorAngleYX(var45, var47);
                           if (!Double.isNaN(var51)) {
                              double[] var53 = tangentAnglesForIndices(var42, var3, var4, var5, var6, var9);
                              Double var54 = var53.length >= var10 ? meanUndirectedAngle(var53) : null;
                              ActinAngleGraphSectionDilateV3.Arm var55 = new ActinAngleGraphSectionDilateV3.Arm();
                              var55.lookup = var81;
                              var55.uy = var45 / var49;
                              var55.ux = var47 / var49;
                              var55.geomAngle = var51;
                              var55.angle = var54 != null ? var54 : var51;
                              var55.hasTangent = var54 != null;
                              var64.add(var55);
                           }
                        }
                     }
                  }

                  var18.arms = var18.arms + var64.size();
                  if (var11 && var64.size() >= 2) {
                     ArrayList var66 = new ArrayList();

                     for (int var68 = 0; var68 < var64.size(); var68++) {
                        for (int var71 = var68 + 1; var71 < var64.size(); var71++) {
                           ActinAngleGraphSectionDilateV3.Arm var73 = (ActinAngleGraphSectionDilateV3.Arm)var64.get(var68);
                           ActinAngleGraphSectionDilateV3.Arm var75 = (ActinAngleGraphSectionDilateV3.Arm)var64.get(var71);
                           double var77 = Math.max(-1.0, Math.min(1.0, var73.uy * var75.uy + var73.ux * var75.ux));
                           double var79 = Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, -var77))));
                           double var80 = undirectedDeltaDeg(var73.geomAngle, var75.geomAngle);
                           double var83 = undirectedDeltaDeg(var73.angle, var75.angle);
                           if (var79 <= var14 && var80 <= var12 && var83 <= var12) {
                              var66.add(new double[]{var79 + var80 + var83, var68, var71});
                           }
                        }
                     }

                     Collections.sort(var66, new Comparator<double[]>() {
                        public int compare(double[] var1, double[] var2x) {
                           return Double.compare(var1[0], var2x[0]);
                        }
                     });
                     HashSet var69 = new HashSet();

                     for (double[] var74 : (Iterable<double[]>)var66) {
                        int var76 = (int)var74[1];
                        int var78 = (int)var74[2];
                        if (!var69.contains(var76) && !var69.contains(var78)) {
                           var69.add(var76);
                           var69.add(var78);
                           var18.bridgePairs
                              .add(
                                 new ActinAngleGraphSectionDilateV3.BridgePair(
                                    ((ActinAngleGraphSectionDilateV3.Arm)var64.get(var76)).lookup,
                                    ((ActinAngleGraphSectionDilateV3.Arm)var64.get(var78)).lookup
                                 )
                              );
                           var18.oppositePairs++;
                           var18.bridgesRequested++;
                        }
                     }
                  }
               }
            }
         }

         return var18;
      }
   }

   private static ArrayList<ArrayList<Integer>> groupByLabel(int[] var0, int var1) {
      ArrayList var2 = new ArrayList(var1 + 1);

      for (int var3 = 0; var3 <= var1; var3++) {
         var2.add(new ArrayList());
      }

      for (int var4 = 0; var4 < var0.length; var4++) {
         if (var0[var4] > 0) {
            ((ArrayList)var2.get(var0[var4])).add(var4);
         }
      }

      return var2;
   }

   private static int[] addJunctionBridges(
      boolean[] var0, ArrayList<ActinAngleGraphSectionDilateV3.BridgePair> var1, boolean[] var2, boolean[] var3, int var4, int var5, double var6, int var8
   ) {
      int var9 = 0;
      int var10 = 0;

      for (ActinAngleGraphSectionDilateV3.BridgePair var12 : var1) {
         Integer var13 = chooseAnchor(var12.lookupA, var2);
         Integer var14 = chooseAnchor(var12.lookupB, var2);
         if (var13 != null && var14 != null && !(Math.hypot(var13 / var4 - var14 / var4, var13 % var4 - var14 % var4) > var6)) {
            int[] var15 = bresenham(var13, var14, var4, var5);
            boolean var16 = true;

            for (int var20 : var15) {
               if (!var3[var20]) {
                  var16 = false;
                  break;
               }
            }

            if (var16) {
               boolean[] var21 = diskPointsAround(toList(var15), var4, var5, var8);

               for (int var22 = 0; var22 < var21.length; var22++) {
                  if (var21[var22] && var3[var22]) {
                     if (!var0[var22]) {
                        var10++;
                     }

                     var0[var22] = true;
                  }
               }

               var9++;
            }
         }
      }

      return new int[]{var9, var10};
   }

   private static Integer chooseAnchor(int[] var0, boolean[] var1) {
      for (int var5 : var0) {
         if (var5 >= 0 && var5 < var1.length && !var1[var5]) {
            return var5;
         }
      }

      return null;
   }

   private static int[] bresenham(int var0, int var1, int var2, int var3) {
      int var4 = var0 / var2;
      int var5 = var0 % var2;
      int var6 = var1 / var2;
      int var7 = var1 % var2;
      int var8 = Math.abs(var6 - var4);
      int var9 = Math.abs(var7 - var5);
      int var10 = var4 < var6 ? 1 : -1;
      int var11 = var5 < var7 ? 1 : -1;
      int var12 = var8 - var9;
      ArrayList var13 = new ArrayList();
      int var14 = var4;
      int var15 = var5;

      while (true) {
         if (var14 >= 0 && var14 < var3 && var15 >= 0 && var15 < var2) {
            var13.add(var14 * var2 + var15);
         }

         if (var14 == var6 && var15 == var7) {
            int[] var18 = new int[var13.size()];

            for (int var17 = 0; var17 < var18.length; var17++) {
               var18[var17] = (Integer)var13.get(var17);
            }

            return var18;
         }

         int var16 = 2 * var12;
         if (var16 > -var9) {
            var12 -= var9;
            var14 += var10;
         }

         if (var16 < var8) {
            var12 += var8;
            var15 += var11;
         }
      }
   }

   private static ActinAngleGraphSectionDilateV3.Pair<int[], Integer> filterLabelsBySkeletonLength(int[] var0, int var1, int var2, int var3) {
      if (var3 > 0 && max(var0) != 0) {
         int[] var4 = (int[])var0.clone();
         int var5 = 0;
         int var6 = max(var0);

         for (int var7 = 1; var7 <= var6; var7++) {
            boolean[] var8 = new boolean[var0.length];
            boolean var9 = false;

            for (int var10 = 0; var10 < var0.length; var10++) {
               if (var0[var10] == var7) {
                  var8[var10] = true;
                  var9 = true;
               }
            }

            if (var9) {
               boolean[] var12 = skeletonize(var8, var1, var2);
               if (countTrue(var12) < var3) {
                  for (int var11 = 0; var11 < var4.length; var11++) {
                     if (var4[var11] == var7) {
                        var4[var11] = 0;
                     }
                  }

                  var5++;
               }
            }
         }

         return new ActinAngleGraphSectionDilateV3.Pair<>(compactLabels(var4), var5);
      } else {
         return new ActinAngleGraphSectionDilateV3.Pair<>((int[])var0.clone(), 0);
      }
   }

   private static ActinAngleGraphSectionDilateV3.Pair<int[], Integer> filterLabelsByArea(int[] var0, int var1) {
      if (var1 > 0 && max(var0) != 0) {
         int var2 = max(var0);
         int[] var3 = new int[var2 + 1];

         for (int var7 : var0) {
            if (var7 > 0) {
               var3[var7]++;
            }
         }

         boolean[] var8 = new boolean[var2 + 1];
         int var9 = 0;

         for (int var10 = 1; var10 <= var2; var10++) {
            if (var3[var10] < var1) {
               var8[var10] = true;
               var9++;
            }
         }

         int[] var11 = (int[])var0.clone();

         for (int var12 = 0; var12 < var11.length; var12++) {
            if (var11[var12] > 0 && var8[var11[var12]]) {
               var11[var12] = 0;
            }
         }

         return new ActinAngleGraphSectionDilateV3.Pair<>(compactLabels(var11), var9);
      } else {
         return new ActinAngleGraphSectionDilateV3.Pair<>((int[])var0.clone(), 0);
      }
   }

   private static ActinAngleGraphSectionDilateV3.Pair<int[], LinkedHashMap<String, Integer>> removeWithinLabelJunctions(
      int[] var0, int var1, int var2, int var3, int var4
   ) {
      int[] var5 = (int[])var0.clone();
      int var6 = 0;
      int var7 = 0;
      int var8 = max(var0);

      for (int var9 = 1; var9 <= var8; var9++) {
         boolean[] var10 = new boolean[var0.length];
         boolean var11 = false;

         for (int var12 = 0; var12 < var0.length; var12++) {
            if (var5[var12] == var9) {
               var10[var12] = true;
               var11 = true;
            }
         }

         if (var11) {
            boolean[] var27 = skeletonize(var10, var1, var2);
            int[] var13 = skeletonDegrees(var27, var1, var2);
            ArrayList var14 = new ArrayList();

            for (int var15 = 0; var15 < var27.length; var15++) {
               if (var27[var15] && var13[var15] >= 3) {
                  var14.add(var15);
               }
            }

            if (!var14.isEmpty()) {
               var6++;
               var7 += var14.size();

               for (int var16 : (Iterable<Integer>)var14) {
                  int var17 = var16 / var1;
                  int var18 = var16 % var1;
                  if (var3 != 0) {
                     int var19 = var3 * var3;

                     for (int var20 = -var3; var20 <= var3; var20++) {
                        for (int var21 = -var3; var21 <= var3; var21++) {
                           if (var20 * var20 + var21 * var21 <= var19) {
                              int var22 = var17 + var20;
                              int var23 = var18 + var21;
                              if (var22 >= 0 && var22 < var2 && var23 >= 0 && var23 < var1) {
                                 int var24 = var22 * var1 + var23;
                                 if (var5[var24] == var9) {
                                    var5[var24] = 0;
                                 }
                              }
                           }
                        }
                     }
                  } else if (var5[var16] == var9) {
                     var5[var16] = 0;
                  }
               }
            }
         }
      }

      ActinAngleGraphSectionDilateV3.Pair var25 = relabelConnectedPiecesByLabel(var5, var1, var2, var4);
      LinkedHashMap var26 = new LinkedHashMap();
      var26.put("final_junction_labels_cleaned", var6);
      var26.put("final_junction_pixels_removed", var7);
      var26.put("final_disconnected_extra_pieces", var25.b);
      return new ActinAngleGraphSectionDilateV3.Pair<>((int[])var25.a, var26);
   }

   private static ActinAngleGraphSectionDilateV3.Pair<int[], Integer> relabelConnectedPiecesByLabel(int[] var0, int var1, int var2, int var3) {
      int[] var4 = new int[var0.length];
      int var5 = 1;
      int var6 = 0;
      int var7 = max(var0);
      boolean[] var8 = new boolean[var0.length];
      ArrayDeque var9 = new ArrayDeque();

      for (int var10 = 1; var10 <= var7; var10++) {
         int var11 = 0;

         for (int var12 = 0; var12 < var0.length; var12++) {
            if (var0[var12] == var10 && !var8[var12]) {
               var11++;
               var8[var12] = true;
               var4[var12] = var5;
               var9.add(var12);

               while (!var9.isEmpty()) {
                  int var13 = (Integer)var9.removeFirst();
                  int var14 = var13 / var1;
                  int var15 = var13 % var1;
                  int[][] var16 = var3 == 1 ? N4 : N8;

                  for (int[] var20 : var16) {
                     int var21 = var14 + var20[0];
                     int var22 = var15 + var20[1];
                     if (var21 >= 0 && var21 < var2 && var22 >= 0 && var22 < var1) {
                        int var23 = var21 * var1 + var22;
                        if (var0[var23] == var10 && !var8[var23]) {
                           var8[var23] = true;
                           var4[var23] = var5;
                           var9.add(var23);
                        }
                     }
                  }
               }

               var5++;
            }
         }

         if (var11 > 1) {
            var6 += var11 - 1;
         }
      }

      return new ActinAngleGraphSectionDilateV3.Pair<>(var4, var6);
   }

   private static int[] compactLabels(int[] var0) {
      TreeSet var1 = new TreeSet();

      for (int var5 : var0) {
         if (var5 > 0) {
            var1.add(var5);
         }
      }

      HashMap var6 = new HashMap();
      int var7 = 1;

      for (int var10 : (Iterable<Integer>)var1) {
         var6.put(var10, var7++);
      }

      int[] var9 = new int[var0.length];

      for (int var11 = 0; var11 < var9.length; var11++) {
         if (var0[var11] > 0) {
            var9[var11] = (Integer)var6.get(var0[var11]);
         }
      }

      return var9;
   }

   private static ActinAngleGraphSectionDilateV3.GrowthResult simultaneousLabelGrowth(int[] var0, boolean[] var1, Set<Integer> var2, int var3, int var4) {
      int var5 = var0.length;
      int[] var6 = (int[])var0.clone();
      int[] var7 = new int[var5];
      boolean[] var8 = new boolean[var5];
      HashSet var9 = new HashSet();

      for (int var10 = 0; var10 < var5; var10++) {
         if (var0[var10] == 0 && (var1 == null || var1[var10])) {
            int var11 = var10 / var3;
            int var12 = var10 % var3;

            for (int[] var16 : N4) {
               int var17 = var11 - var16[0];
               int var18 = var12 - var16[1];
               if (var17 >= 0 && var17 < var4 && var18 >= 0 && var18 < var3) {
                  int var19 = var0[var17 * var3 + var18];
                  if (var19 != 0 && (var2 == null || var2.contains(var19))) {
                     var9.add(var19);
                     if (var7[var10] == 0) {
                        var7[var10] = var19;
                     } else if (var7[var10] != var19) {
                        var8[var10] = true;
                     }
                  }
               }
            }
         }
      }

      int var20 = 0;

      for (int var21 = 0; var21 < var5; var21++) {
         if (var7[var21] != 0 && !var8[var21]) {
            var6[var21] = var7[var21];
            var20++;
         }
      }

      int[] var22 = new int[var9.size()];
      int var23 = 0;

      for (int var26 : (Iterable<Integer>)new TreeSet(var9)) {
         var22[var23++] = var26;
      }

      ActinAngleGraphSectionDilateV3.GrowthResult var25 = new ActinAngleGraphSectionDilateV3.GrowthResult();
      var25.labels = var6;
      var25.changed = var20;
      var25.candidateLabels = var22;
      return var25;
   }

   private static ActinAngleGraphSectionDilateV3.Labels labelBoolean(boolean[] var0, int var1, int var2, int var3) {
      int[] var4 = new int[var0.length];
      int var5 = 0;
      ArrayDeque var6 = new ArrayDeque();
      int[][] var7 = var3 == 1 ? N4 : N8;

      for (int var8 = 0; var8 < var0.length; var8++) {
         if (var0[var8] && var4[var8] == 0) {
            var4[var8] = ++var5;
            var6.add(var8);

            while (!var6.isEmpty()) {
               int var9 = (Integer)var6.removeFirst();
               int var10 = var9 / var1;
               int var11 = var9 % var1;

               for (int[] var15 : var7) {
                  int var16 = var10 + var15[0];
                  int var17 = var11 + var15[1];
                  if (var16 >= 0 && var16 < var2 && var17 >= 0 && var17 < var1) {
                     int var18 = var16 * var1 + var17;
                     if (var0[var18] && var4[var18] == 0) {
                        var4[var18] = var5;
                        var6.add(var18);
                     }
                  }
               }
            }
         }
      }

      return new ActinAngleGraphSectionDilateV3.Labels(var4, var5);
   }

   private static boolean[] diskPointsAround(Collection<Integer> var0, int var1, int var2, int var3) {
      boolean[] var4 = new boolean[var1 * var2];
      int var5 = Math.max(0, var3);
      int var6 = var5 * var5;

      for (int var8 : var0) {
         int var9 = var8 / var1;
         int var10 = var8 % var1;

         for (int var11 = -var5; var11 <= var5; var11++) {
            for (int var12 = -var5; var12 <= var5; var12++) {
               if (var11 * var11 + var12 * var12 <= var6) {
                  int var13 = var9 + var11;
                  int var14 = var10 + var12;
                  if (var13 >= 0 && var13 < var2 && var14 >= 0 && var14 < var1) {
                     var4[var13 * var1 + var14] = true;
                  }
               }
            }
         }
      }

      return var4;
   }

   private static boolean[] binaryDilation(boolean[] var0, int var1, int var2, int var3) {
      boolean[] var4 = new boolean[var0.length];
      int var5 = Math.max(0, var3);
      int var6 = var5 * var5;

      for (int var7 = 0; var7 < var0.length; var7++) {
         if (var0[var7]) {
            int var8 = var7 / var1;
            int var9 = var7 % var1;

            for (int var10 = -var5; var10 <= var5; var10++) {
               for (int var11 = -var5; var11 <= var5; var11++) {
                  if (var10 * var10 + var11 * var11 <= var6) {
                     int var12 = var8 + var10;
                     int var13 = var9 + var11;
                     if (var12 >= 0 && var12 < var2 && var13 >= 0 && var13 < var1) {
                        var4[var12 * var1 + var13] = true;
                     }
                  }
               }
            }
         }
      }

      return var4;
   }

   private static boolean[] binaryDilationDisk1(boolean[] var0, int var1, int var2) {
      boolean[] var3 = (boolean[])var0.clone();

      for (int var4 = 0; var4 < var0.length; var4++) {
         if (var0[var4]) {
            int var5 = var4 / var1;
            int var6 = var4 % var1;

            for (int[] var10 : N4) {
               int var11 = var5 + var10[0];
               int var12 = var6 + var10[1];
               if (var11 >= 0 && var11 < var2 && var12 >= 0 && var12 < var1) {
                  var3[var11 * var1 + var12] = true;
               }
            }
         }
      }

      return var3;
   }

   private static ArrayList<Integer> indicesOfTrue(boolean[] var0) {
      ArrayList var1 = new ArrayList();

      for (int var2 = 0; var2 < var0.length; var2++) {
         if (var0[var2]) {
            var1.add(var2);
         }
      }

      return var1;
   }

   private static boolean anyTrue(boolean[] var0) {
      for (boolean var4 : var0) {
         if (var4) {
            return true;
         }
      }

      return false;
   }

   private static int countTrue(boolean[] var0) {
      int var1 = 0;

      for (boolean var5 : var0) {
         if (var5) {
            var1++;
         }
      }

      return var1;
   }

   private static int countNonzero(int[] var0) {
      int var1 = 0;

      for (int var5 : var0) {
         if (var5 != 0) {
            var1++;
         }
      }

      return var1;
   }

   private static int max(int[] var0) {
      int var1 = 0;

      for (int var5 : var0) {
         if (var5 > var1) {
            var1 = var5;
         }
      }

      return var1;
   }

   private static HashSet<Integer> labelSet(int[] var0) {
      HashSet var1 = new HashSet();

      for (int var5 : var0) {
         if (var5 > 0) {
            var1.add(var5);
         }
      }

      return var1;
   }

   private static ArrayList<Integer> toList(int[] var0) {
      ArrayList var1 = new ArrayList(var0.length);

      for (int var5 : var0) {
         var1.add(var5);
      }

      return var1;
   }

   private static final class Arm {
      int[] lookup;
      double uy;
      double ux;
      double geomAngle;
      double angle;
      boolean hasTangent;

      private Arm() {
      }
   }

   private static final class BridgePair {
      final int[] lookupA;
      final int[] lookupB;

      BridgePair(int[] var1, int[] var2) {
         this.lookupA = var1;
         this.lookupB = var2;
      }
   }

   public static final class Config {
      public int maxBranchLengthPx = 10;
      public int minSkeletonPixels = 15;
      public int finalMinSkeletonPixels = 15;
      public int minSize = 8;
      public double pathAngleJumpDeg = 40.0;
      public int angleWindowPx = 6;
      public int minCutSpacingPx = 10;
      public int cutRadiusPx = 1;
      public int suppressPathCutsNearJunctionPx = 2;
      public int junctionMinArms = 2;
      public int junctionArmLengthPx = 10;
      public int junctionCutRadiusPx = 1;
      public boolean junctionReconnectOppositeArms = true;
      public double junctionSameAngleDeg = 20.0;
      public double junctionOppositeDirDeg = 30.0;
      public double junctionMaxBridgePx = 45.0;
      public int junctionBridgeRadiusPx = 0;
      public boolean keepCutGaps = false;
      public int cutGapRadiusPx = -1;
      public boolean finalJunctionCleanup = true;
      public int finalJunctionCutRadiusPx = 1;
      public int finalConnectivity = 2;
      public int tangentSampleRadiusPx = 1;
      public int minValidTangentPx = 2;
      public int initialDilationIterations = 1;
      public int maxAdaptiveDilationIterations = 10;
      public int connectivity = 2;
   }

   private static final class GrowthResult {
      int[] labels;
      int changed;
      int[] candidateLabels;

      private GrowthResult() {
      }
   }

   private static final class JunctionResult {
      boolean[] junctionCore;
      ArrayList<ActinAngleGraphSectionDilateV3.BridgePair> bridgePairs = new ArrayList<>();
      int clusters;
      int splitClusters;
      int arms;
      int oppositePairs;
      int bridgesRequested;

      private JunctionResult() {
      }
   }

   private static final class Labels {
      int[] data;
      int count;

      Labels(int[] var1, int var2) {
         this.data = var1;
         this.count = var2;
      }
   }

   private static final class Pair<A, B> {
      final A a;
      final B b;

      Pair(A var1, B var2) {
         this.a = (A)var1;
         this.b = (B)var2;
      }
   }

   public static final class Result {
      public final int[] labels;
      public final ActinAngleGraphSectionDilateV3.Stats stats;

      public Result(int[] var1, ActinAngleGraphSectionDilateV3.Stats var2) {
         this.labels = var1;
         this.stats = var2;
      }
   }

   public static final class Stats {
      public final LinkedHashMap<String, Object> values = new LinkedHashMap<>();

      public Object get(String var1) {
         return this.values.get(var1);
      }

      @Override
      public String toString() {
         return this.values.toString();
      }
   }
}
