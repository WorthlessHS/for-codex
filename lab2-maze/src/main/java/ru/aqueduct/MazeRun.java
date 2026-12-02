package ru.aqueduct;

import java.util.BitSet;

final class MazeRun {
    enum Event { MOVE, BLOCKED, DRINK, SHOCK, CHEESE }
    record Step(int from, int to, int reward, Event event) {}

    private final Maze maze;
    private final Rewards rewards;
    private final BitSet consumed;
    private int cell;
    private int moves;
    private int waterCount;
    private long score;

    MazeRun(Maze maze, Rewards rewards) {
        this.maze = maze;
        this.rewards = rewards;
        consumed = new BitSet(maze.size());
        reset();
    }

    void reset() {
        cell = maze.start();
        moves = 0;
        waterCount = 0;
        score = 0;
        consumed.clear();
    }

    Step step(Direction direction) {
        if (finished()) throw new IllegalStateException("Сыр уже найден.");
        int from = cell;
        int next = maze.neighbor(from, direction);
        int delta = Rewards.MOVE;
        Event event = Event.MOVE;
        if (next < 0 || maze.tile(next) == Tile.WALL) {
            delta = Rewards.BLOCKED;
            event = Event.BLOCKED;
        } else {
            cell = next;
            if (cell == maze.goal()) {
                delta = rewards.cheese();
                event = Event.CHEESE;
            } else if (maze.tile(cell) == Tile.WATER && !consumed.get(cell)) {
                consumed.set(cell);
                waterCount++;
                delta = rewards.water();
                event = Event.DRINK;
            } else if (maze.tile(cell) == Tile.SHOCK) {
                delta = -rewards.shock();
                event = Event.SHOCK;
            }
        }
        moves++;
        score += delta;
        return new Step(from, cell, delta, event);
    }

    boolean finished() { return cell == maze.goal(); }
    int cell() { return cell; }
    int moves() { return moves; }
    int waterCount() { return waterCount; }
    long score() { return score; }
    boolean consumed(int index) { return consumed.get(index); }
}
