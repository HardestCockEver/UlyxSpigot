package net.minecraft.world.level.pathfinder;

import ca.spottedleaf.moonrise.common.util.TickThread;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.profiling.metrics.MetricCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import org.jspecify.annotations.Nullable;

public class PathFinder {
    private static final float FUDGING = 1.5F;
    private final Node[] neighbors = new Node[32];
    private int maxVisitedNodes;
    public final NodeEvaluator nodeEvaluator;
    private final BinaryHeap openSet = new BinaryHeap();
    private BooleanSupplier captureDebug = () -> false;

    public PathFinder(NodeEvaluator nodeEvaluator, int maxVisitedNodes) {
        this.nodeEvaluator = nodeEvaluator;
        this.maxVisitedNodes = maxVisitedNodes;
    }

    public void setCaptureDebug(BooleanSupplier captureDebug) {
        this.captureDebug = captureDebug;
    }

    public void setMaxVisitedNodes(int maxVisitedNodes) {
        this.maxVisitedNodes = maxVisitedNodes;
    }

    public @Nullable Path findPath(PathNavigationRegion region, Mob mob, Set<BlockPos> targets, float maxRange, int reachRange, float maxVisitedNodesMultiplier) {
        if (targets.isEmpty()) {
            return null;
        }

        // ticksBetweenGeneralPathCreation is unsupported here: even an identical request may
        // follow a block or mob state change. Callers need a fresh, mutable path synchronously.
        TickThread.ensureTickThread(mob, "Cannot run live-world pathfinding asynchronously");
        this.openSet.clear();
        this.nodeEvaluator.prepare(region, mob);
        try {
            Node start = this.nodeEvaluator.getStart();
            if (start == null) {
                return null;
            }

            // Preserve iteration order and distinct positions even when they map to the same target node.
            BlockPos[] positions = targets.toArray(BlockPos[]::new);
            Target[] goals = new Target[positions.length];
            for (int i = 0; i < positions.length; i++) {
                BlockPos pos = positions[i];
                goals[i] = this.nodeEvaluator.getTarget(pos.getX(), pos.getY(), pos.getZ());
            }

            ProfilerFiller profiler = Profiler.get();
            profiler.push("find_path");
            try {
                profiler.markForCharting(MetricCategory.PATH_FINDING);
                return this.findPath(start, goals, positions, maxRange, reachRange, maxVisitedNodesMultiplier);
            } finally {
                profiler.pop();
            }
        } finally {
            this.nodeEvaluator.done();
        }
    }

    private Path findPath(Node start, Target[] goals, BlockPos[] positions, float maxRange, int reachRange, float maxVisitedNodesMultiplier) {
        start.g = 0.0F;
        start.h = getBestH(start, goals);
        start.f = start.h;
        this.openSet.insert(start);
        Set<Node> closed = this.captureDebug.getAsBoolean() ? new HashSet<>() : null;
        int limit = (int)(this.maxVisitedNodes * maxVisitedNodesMultiplier);
        boolean reached = false;

        for (int visited = 1; visited < limit && !this.openSet.isEmpty(); visited++) {
            Node current = this.openSet.pop();
            current.closed = true;
            for (Target goal : goals) {
                if (current.distanceManhattan(goal) <= reachRange) {
                    goal.setReached();
                    reached = true;
                }
            }
            if (reached) {
                break;
            }
            if (closed != null) {
                closed.add(current);
            }
            if (current.distanceTo(start) >= maxRange) {
                continue;
            }

            int count = this.nodeEvaluator.getNeighbors(this.neighbors, current);
            for (int i = 0; i < count; i++) {
                Node neighbor = this.neighbors[i];
                float distance = this.distance(current, neighbor);
                neighbor.walkedDistance = current.walkedDistance + distance;
                if (!(neighbor.walkedDistance < maxRange)) {
                    continue;
                }
                float cost = current.g + distance + neighbor.costMalus;
                boolean open = neighbor.inOpenSet();
                if (open && !(cost < neighbor.g)) {
                    continue;
                }
                neighbor.cameFrom = current;
                neighbor.g = cost;
                if (open) {
                    // A cheaper route doesn't change the node's coordinates or its heuristic.
                    this.openSet.changeCost(neighbor, cost + neighbor.h);
                } else {
                    neighbor.h = getBestH(neighbor, goals) * FUDGING;
                    neighbor.f = cost + neighbor.h;
                    this.openSet.insert(neighbor);
                }
            }
        }

        int best = goals.length == 1 ? 0 : selectBest(goals, positions, reached);
        Path path = reconstructPath(goals[best].getBestNode(), positions[best], reached);
        if (closed != null) {
            Set<Target> debugGoals = new HashSet<>();
            Collections.addAll(debugGoals, goals);
            path.setDebug(this.openSet.getHeap(), closed.toArray(Node[]::new), debugGoals);
        }
        return path;
    }

    protected float distance(Node first, Node second) {
        return first.distanceTo(second);
    }

    private static float getBestH(Node node, Target[] goals) {
        float best = Float.MAX_VALUE;
        for (Target goal : goals) {
            float distance = node.distanceTo(goal);
            goal.updateBest(distance, node);
            best = Math.min(distance, best);
        }
        return best;
    }

    // Match Path's Manhattan distance then node count for reached goals, node count alone for
    // partial paths. Keep the first exact tie and only allocate a Path for the winner.
    private static int selectBest(Target[] goals, BlockPos[] positions, boolean reached) {
        int best = -1;
        float bestDistance = Float.POSITIVE_INFINITY;
        int bestLength = Integer.MAX_VALUE;
        for (int i = 0; i < goals.length; i++) {
            Target goal = goals[i];
            if (reached && !goal.isReached()) {
                continue;
            }
            Node end = goal.getBestNode();
            float distance = reached ? end.distanceManhattan(positions[i]) : 0.0F;
            if (distance > bestDistance) {
                continue;
            }
            int length = 0;
            int cutoff = distance == bestDistance ? bestLength : Integer.MAX_VALUE;
            for (Node node = end; node != null && length < cutoff; node = node.cameFrom) {
                length++;
            }
            if (length < cutoff) {
                best = i;
                bestDistance = distance;
                bestLength = length;
            }
        }
        return best;
    }

    private static Path reconstructPath(Node end, BlockPos targetPos, boolean reachesTarget) {
        List<Node> nodes = new ArrayList<>();
        for (Node node = end; node != null; node = node.cameFrom) {
            nodes.add(node);
        }
        Collections.reverse(nodes);
        return new Path(nodes, targetPos, reachesTarget);
    }
}
