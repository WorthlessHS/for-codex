package ru.aqueduct;

import java.util.Arrays;
import java.util.SplittableRandom;

final class Maze {
    static final int MAX_CELLS = 100_000;
    private static final Direction[] DIRECTIONS = Direction.values();

    final int rows;
    final int columns;
    private final Tile[] tiles;
    private int start;
    private int goal;

    private Maze(int rows, int columns, Tile[] tiles, int start, int goal) {
        this.rows = rows;
        this.columns = columns;
        this.tiles = tiles;
        this.start = start;
        this.goal = goal;
    }

    static Maze preset() {
        String[] plan = {
            "...#.....#....G",
            ".#.###.#.#.###.",
            ".#...W.#...#...",
            ".###.#.#####.#.",
            "...#.#...W...#.",
            "##.#.###.###.#.",
            ".W...#...#...#.",
            ".###.###.#X###.",
            "S..X.....#....."
        };
        int columns = plan[0].length();
        Tile[] tiles = new Tile[plan.length * columns];
        int start = 0;
        int goal = 0;
        for (int row = 0; row < plan.length; row++) {
            for (int column = 0; column < columns; column++) {
                int cell = row * columns + column;
                char symbol = plan[row].charAt(column);
                tiles[cell] = switch (symbol) {
                    case '#' -> Tile.WALL;
                    case 'W' -> Tile.WATER;
                    case 'X' -> Tile.SHOCK;
                    default -> Tile.FLOOR;
                };
                if (symbol == 'S') start = cell;
                if (symbol == 'G') goal = cell;
            }
        }
        return new Maze(plan.length, columns, tiles, start, goal);
    }

    static Maze generate(int rows, int columns, SplittableRandom random) {
        long area = (long) rows * columns;
        if (rows < 1 || columns < 1 || area < 2 || area > MAX_CELLS) {
            throw new IllegalArgumentException("Размер поля должен давать от 2 до 100 000 клеток.");
        }
        Tile[] tiles = new Tile[(int) area];
        Arrays.fill(tiles, Tile.WALL);
        Maze maze = new Maze(rows, columns, tiles, (rows - 1) * columns, columns - 1);

        // Прокладываем коридоры между узлами с чётными координатами обходом в глубину.
        int[] stack = new int[tiles.length];
        Direction[] choices = new Direction[DIRECTIONS.length];
        int depth = 1;
        tiles[0] = Tile.FLOOR;
        while (depth > 0) {
            int cell = stack[depth - 1];
            int count = 0;
            for (Direction direction : DIRECTIONS) {
                int next = maze.offset(cell, direction, 2);
                if (next >= 0 && tiles[next] == Tile.WALL) choices[count++] = direction;
            }
            if (count == 0) {
                depth--;
                continue;
            }
            Direction direction = choices[random.nextInt(count)];
            int next = maze.offset(cell, direction, 2);
            tiles[maze.offset(cell, direction, 1)] = Tile.FLOOR;
            tiles[next] = Tile.FLOOR;
            stack[depth++] = next;
        }
        tiles[maze.start] = Tile.FLOOR;
        tiles[maze.goal] = Tile.FLOOR;

        // Соединяем часть коридоров, чтобы у агента появились альтернативные маршруты.
        for (int row = 1; row < rows - 1; row++) {
            int firstColumn = row % 2 == 0 ? 1 : 2;
            for (int column = firstColumn; column < columns - 1; column += 2) {
                int cell = row * columns + column;
                if (tiles[cell] == Tile.WALL && random.nextDouble() < 0.14) {
                    tiles[cell] = Tile.FLOOR;
                }
            }
        }
        for (int cell = 0; cell < tiles.length; cell++) {
            if (tiles[cell] != Tile.FLOOR || cell == maze.start || cell == maze.goal) continue;
            double chance = random.nextDouble();
            if (chance < 0.11) tiles[cell] = Tile.WATER;
            else if (chance < 0.17) tiles[cell] = Tile.SHOCK;
        }
        return maze;
    }

    Maze copy() {
        return new Maze(rows, columns, tiles.clone(), start, goal);
    }

    int size() { return tiles.length; }
    int start() { return start; }
    int goal() { return goal; }
    Tile tile(int cell) { return tiles[cell]; }

    boolean paint(int cell, Tile tile) {
        if (cell == start || cell == goal || tiles[cell] == tile) return false;
        tiles[cell] = tile;
        return true;
    }

    boolean placeMarker(int cell, boolean placeStart) {
        if (cell == start || cell == goal) return false;
        tiles[cell] = Tile.FLOOR;
        if (placeStart) start = cell;
        else goal = cell;
        return true;
    }

    int neighbor(int cell, Direction direction) {
        return offset(cell, direction, 1);
    }

    private int offset(int cell, Direction direction, int distance) {
        int row = cell / columns + direction.row * distance;
        int column = cell % columns + direction.column * distance;
        if (row < 0 || column < 0 || row >= rows || column >= columns) return -1;
        return row * columns + column;
    }
}
