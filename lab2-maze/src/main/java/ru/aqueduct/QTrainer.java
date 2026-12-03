package ru.aqueduct;

import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.SplittableRandom;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

final class QTrainer {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int ACTIONS = DIRECTIONS.length;
    private static final double ALPHA = 0.22;
    private static final double GAMMA = 0.99;

    record Progress(int completed, int successes, Long bestScore) {}
    record Result(boolean reachable, int completed, int successes, long score, Direction[] actions,
                  Direction[] lastAttempt) {
        Result(boolean reachable, int completed, int successes, long score, Direction[] actions) {
            this(reachable, completed, successes, score, actions, new Direction[0]);
        }

        boolean hasRoute() { return actions.length > 0; }
    }

    Result train(Maze maze, Rewards rewards, int episodes, long seed,
                 Consumer<Progress> progress, BooleanSupplier cancelled) {
        int shortestDistance = distancesToGoal(maze)[maze.start()];
        if (shortestDistance < 0) return new Result(false, 0, 0, 0, new Direction[0]);

        int stepLimit = Math.max(shortestDistance * 3 + 32, Math.min(7_000, maze.size() * 8));
        double[] table = new double[maze.size() * ACTIONS];
        SplittableRandom random = new SplittableRandom(seed);
        MazeRun run = new MazeRun(maze, rewards);
        Direction[] history = new Direction[stepLimit];
        Direction[] lastAttempt = new Direction[stepLimit];
        int[] pathCells = new int[stepLimit + 1];
        long[] pathScores = new long[stepLimit + 1];
        int[] lastVisit = new int[maze.size()];
        Direction[] best = new Direction[0];
        long bestScore = Long.MIN_VALUE;
        int successes = 0;
        int lastSteps = 0;
        int progressInterval = Math.max(1, episodes / 80);

        for (int episode = 0; episode < episodes; episode++) {
            run.reset();
            Arrays.fill(lastVisit, -1);
            pathCells[0] = run.cell();
            lastVisit[run.cell()] = 0;
            int pathLength = 0;
            int lastDrink = 0;
            boolean finalEpisode = episode == episodes - 1;
            double fraction = episode / (double) Math.max(1, episodes - 1);
            double epsilon = 0.04 + 0.48 * (1.0 - fraction) * (1.0 - fraction);
            int steps = 0;
            while (!run.finished() && steps < stepLimit) {
                if ((steps & 255) == 0 && cancelled.getAsBoolean()) throw new CancellationException();
                int from = run.cell();
                int action = random.nextDouble() < epsilon
                    ? random.nextInt(ACTIONS) : pickBestAction(table, from, random);
                Direction direction = DIRECTIONS[action];
                MazeRun.Step transition = run.step(direction);
                if (finalEpisode) lastAttempt[steps] = direction;
                steps++;

                int to = transition.to();
                int previous = lastVisit[to];
                // Сохраняем обходы за водой и убираем циклы, в которых вода не была собрана.
                if (transition.event() == MazeRun.Event.DRINK || previous < lastDrink) {
                    history[pathLength] = direction;
                    pathScores[pathLength + 1] = pathScores[pathLength] + transition.reward();
                    pathCells[++pathLength] = to;
                    lastVisit[to] = pathLength;
                    if (transition.event() == MazeRun.Event.DRINK) lastDrink = pathLength;
                } else {
                    while (pathLength > previous) {
                        lastVisit[pathCells[pathLength--]] = -1;
                    }
                }
                double future = run.finished() ? 0 : maxQ(table, to);
                int index = from * ACTIONS + action;
                table[index] += ALPHA * (transition.reward() + GAMMA * future - table[index]);
            }
            if (finalEpisode) lastSteps = steps;
            if (run.finished()) {
                successes++;
                long score = pathScores[pathLength];
                if (score > bestScore || (score == bestScore && pathLength < best.length)) {
                    bestScore = score;
                    best = Arrays.copyOf(history, pathLength);
                }
            }
            int completed = episode + 1;
            if (completed % progressInterval == 0 || completed == episodes) {
                progress.accept(new Progress(completed, successes, successes == 0 ? null : bestScore));
            }
        }
        Direction[] recorded = Arrays.copyOf(lastAttempt, lastSteps);
        if (successes == 0) return new Result(true, episodes, 0, 0, best, recorded);
        Result route = polishRoute(maze, rewards, episodes, successes, best, cancelled);
        Result improved = addWaterDetours(maze, rewards, route, cancelled);
        return new Result(true, episodes, successes, improved.score(), improved.actions(), recorded);
    }

    private record DetourCell(int cell, long cost) {}

    static Result addWaterDetours(Maze maze, Rewards rewards, Result route, BooleanSupplier cancelled) {
        MazeRun replay = new MazeRun(maze, rewards);
        int[] insertion = new int[maze.size()];
        Arrays.fill(insertion, -1);
        long[] costs = new long[maze.size()];
        Arrays.fill(costs, Long.MAX_VALUE);
        Direction[] incoming = new Direction[maze.size()];
        int[] depth = new int[maze.size()];
        int[] waterAt = new int[route.actions().length];
        Arrays.fill(waterAt, -1);
        int extraSteps = 0;
        var queue = new PriorityQueue<>(Comparator.comparingLong(DetourCell::cost));
        for (int i = 0; i < route.actions().length; i++) {
            int cell = replay.cell();
            if (insertion[cell] < 0) {
                insertion[cell] = i;
                costs[cell] = 0;
                queue.add(new DetourCell(cell, 0));
            }
            replay.step(route.actions()[i]);
        }

        long waterBonus = (long) rewards.water() - Rewards.MOVE;
        while (!queue.isEmpty()) {
            if (cancelled.getAsBoolean()) throw new CancellationException();
            DetourCell current = queue.remove();
            int cell = current.cell();
            if (current.cost() >= waterBonus) break;
            if (current.cost() != costs[cell]) continue;
            if (maze.tile(cell) == Tile.WATER && !replay.consumed(cell)) {
                int offset = insertion[cell];
                if (waterAt[offset] < 0) {
                    waterAt[offset] = cell;
                    extraSteps += 2 * depth[cell];
                }
            }
            for (Direction direction : DIRECTIONS) {
                int next = maze.neighbor(cell, direction);
                if (next < 0 || next == maze.goal() || maze.tile(next) == Tile.WALL) continue;
                long cost = current.cost() + entryCost(maze, rewards, cell) + entryCost(maze, rewards, next);
                if (cost < costs[next]) {
                    costs[next] = cost;
                    incoming[next] = direction;
                    insertion[next] = insertion[cell];
                    depth[next] = depth[cell] + 1;
                    queue.add(new DetourCell(next, cost));
                }
            }
        }
        if (extraSteps == 0) return route;
        Direction[] actions = new Direction[route.actions().length + extraSteps];
        int offset = 0;
        for (int i = 0; i < waterAt.length; i++) {
            int water = waterAt[i];
            if (water >= 0) {
                writeDetour(maze, incoming, water, depth[water], actions, offset);
                offset += 2 * depth[water];
            }
            actions[offset++] = route.actions()[i];
        }
        return polishRoute(maze, rewards, route.completed(), route.successes(), actions, cancelled);
    }

    private static int entryCost(Maze maze, Rewards rewards, int cell) {
        return maze.tile(cell) == Tile.SHOCK ? rewards.shock() : -Rewards.MOVE;
    }

    private static Direction reverse(Direction direction) {
        return DIRECTIONS[(direction.ordinal() + 2) % ACTIONS];
    }

    private static void writeDetour(Maze maze, Direction[] incoming, int water, int length,
                                    Direction[] actions, int offset) {
        int cell = water;
        for (int i = 0; i < length; i++) {
            Direction direction = incoming[cell];
            actions[offset + length - 1 - i] = direction;
            actions[offset + length + i] = reverse(direction);
            cell = maze.neighbor(cell, reverse(direction));
        }
    }

    static Result polishRoute(Maze maze, Rewards rewards, int episodes, int successes,
                              Direction[] route, BooleanSupplier cancelled) {
        MazeRun replay = new MazeRun(maze, rewards);
        int[] cells = new int[route.length + 1];
        long[] travelCost = new long[cells.length];
        int[] waterVisits = new int[maze.size()];
        int[] removedVisits = new int[maze.size()];
        int[] lastOccurrence = new int[maze.size()];
        boolean shortened;
        do {
            if (cancelled.getAsBoolean()) throw new CancellationException();
            shortened = false;
            replay.reset();
            Arrays.fill(waterVisits, 0);
            cells[0] = replay.cell();
            lastOccurrence[cells[0]] = 0;
            for (int i = 0; i < route.length; i++) {
                MazeRun.Step step = replay.step(route[i]);
                cells[i + 1] = step.to();
                lastOccurrence[step.to()] = i + 1;
                boolean water = step.from() != step.to() && maze.tile(step.to()) == Tile.WATER;
                if (water) waterVisits[step.to()]++;
                int cost = step.event() == MazeRun.Event.DRINK ? Rewards.MOVE : step.reward();
                travelCost[i + 1] = travelCost[i] + cost;
            }

            for (int from = 0; from < route.length && !shortened; from++) {
                if ((from & 63) == 0 && cancelled.getAsBoolean()) throw new CancellationException();
                int last = lastOccurrence[cells[from]];
                long lostWater = 0;
                for (int to = from + 1; to <= last; to++) {
                    int cell = cells[to];
                    if (cell != cells[to - 1] && waterVisits[cell] > 0
                            && ++removedVisits[cell] == waterVisits[cell]) {
                        lostWater += (long) rewards.water() - Rewards.MOVE;
                    }
                    if (cell == cells[from] && travelCost[from] - travelCost[to] >= lostWater) {
                        System.arraycopy(route, to, route, from, route.length - to);
                        route = Arrays.copyOf(route, route.length - (to - from));
                        shortened = true;
                        break;
                    }
                }
                // Сбрасываем только клетки, посещённые в проверенном отрезке.
                for (int i = from + 1; i <= last; i++) removedVisits[cells[i]] = 0;
            }
        } while (shortened);
        return new Result(true, episodes, successes, replay.score(), route);
    }

    private int pickBestAction(double[] table, int cell, SplittableRandom random) {
        int first = random.nextInt(ACTIONS);
        int best = first;
        for (int offset = 1; offset < ACTIONS; offset++) {
            int candidate = (first + offset) % ACTIONS;
            if (table[cell * ACTIONS + candidate] > table[cell * ACTIONS + best]) best = candidate;
        }
        return best;
    }

    private double maxQ(double[] table, int cell) {
        int offset = cell * ACTIONS;
        double max = table[offset];
        for (int action = 1; action < ACTIONS; action++) max = Math.max(max, table[offset + action]);
        return max;
    }

    private int[] distancesToGoal(Maze maze) {
        int[] distances = new int[maze.size()];
        Arrays.fill(distances, -1);
        int[] queue = new int[maze.size()];
        queue[0] = maze.goal();
        distances[maze.goal()] = 0;
        int end = 1;
        for (int start = 0; start < end; start++) {
            int cell = queue[start];
            for (Direction direction : DIRECTIONS) {
                int next = maze.neighbor(cell, direction);
                if (next < 0 || distances[next] >= 0 || maze.tile(next) == Tile.WALL) continue;
                distances[next] = distances[cell] + 1;
                queue[end++] = next;
            }
        }
        return distances;
    }
}
