package org.ulyxspigot.ulyxspigot.rails;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

public final class UlyxRailOptimizations {
   private static final int DEFAULT_RAIL_POWER_LIMIT = 8;

   private UlyxRailOptimizations() {
   }

   public static boolean computePoweredState(PoweredRailBlock self, Level level, BlockPos pos, BlockState state) {
      Map<BlockPos, Boolean> checkedPos = new HashMap<>();
      return level.hasNeighborSignal(pos)
         || findPoweredRailSignalFaster(self, level, pos, state, true, 0, checkedPos)
         || findPoweredRailSignalFaster(self, level, pos, state, false, 0, checkedPos);
   }

   private static boolean findPoweredRailSignalFaster(
      PoweredRailBlock self, Level level, BlockPos pos, boolean searchForward, int distance, RailShape expectedShape, Map<BlockPos, Boolean> checkedPos
   ) {
      BlockState current = level.getBlockState(pos);
      Boolean cached = checkedPos.get(pos);
      if (cached != null) {
         return !cached
            ? false
            : level.hasNeighborSignal(pos) || findPoweredRailSignalFaster(self, level, pos, current, searchForward, distance + 1, checkedPos);
      } else if (!current.is(self)) {
         checkedPos.put(pos, false);
         return false;
      } else {
         RailShape shape = (RailShape)current.getValue(PoweredRailBlock.SHAPE);
         if (isIncompatible(expectedShape, shape)) {
            checkedPos.put(pos, false);
            return false;
         } else if (!(Boolean)current.getValue(PoweredRailBlock.POWERED)) {
            checkedPos.put(pos, false);
            return false;
         } else {
            boolean result = level.hasNeighborSignal(pos) || findPoweredRailSignalFaster(self, level, pos, current, searchForward, distance + 1, checkedPos);
            checkedPos.put(pos, result);
            return result;
         }
      }
   }

   private static boolean findPoweredRailSignalFaster(
      PoweredRailBlock self, Level level, BlockPos pos, BlockState state, boolean searchForward, int distance, Map<BlockPos, Boolean> checkedPos
   ) {
      if (distance >= 8) {
         return false;
      } else {
         int x = pos.getX();
         int y = pos.getY();
         int z = pos.getZ();
         boolean checkBelow = true;
         RailShape railShape = (RailShape)state.getValue(PoweredRailBlock.SHAPE);
         switch (railShape) {
            case NORTH_SOUTH:
               if (searchForward) {
                  z++;
               } else {
                  z--;
               }
               break;
            case EAST_WEST:
               if (searchForward) {
                  x--;
               } else {
                  x++;
               }
               break;
            case ASCENDING_EAST:
               if (searchForward) {
                  x--;
               } else {
                  x++;
                  y++;
                  checkBelow = false;
               }

               railShape = RailShape.EAST_WEST;
               break;
            case ASCENDING_WEST:
               if (searchForward) {
                  x--;
                  y++;
                  checkBelow = false;
               } else {
                  x++;
               }

               railShape = RailShape.EAST_WEST;
               break;
            case ASCENDING_NORTH:
               if (searchForward) {
                  z++;
               } else {
                  z--;
                  y++;
                  checkBelow = false;
               }

               railShape = RailShape.NORTH_SOUTH;
               break;
            case ASCENDING_SOUTH:
               if (searchForward) {
                  z++;
                  y++;
                  checkBelow = false;
               } else {
                  z--;
               }

               railShape = RailShape.NORTH_SOUTH;
               break;
            default:
               return false;
         }

         BlockPos next = new BlockPos(x, y, z);
         return findPoweredRailSignalFaster(self, level, next, searchForward, distance, railShape, checkedPos)
            || checkBelow && findPoweredRailSignalFaster(self, level, next.below(), searchForward, distance, railShape, checkedPos);
      }
   }

   private static boolean isIncompatible(RailShape expectedShape, RailShape actualShape) {
      if (expectedShape == RailShape.EAST_WEST) {
         return actualShape == RailShape.NORTH_SOUTH || actualShape == RailShape.ASCENDING_NORTH || actualShape == RailShape.ASCENDING_SOUTH;
      } else {
         return expectedShape != RailShape.NORTH_SOUTH
            ? false
            : actualShape == RailShape.EAST_WEST || actualShape == RailShape.ASCENDING_EAST || actualShape == RailShape.ASCENDING_WEST;
      }
   }
}
