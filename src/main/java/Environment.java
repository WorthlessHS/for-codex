import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class Environment {
    private final int width;
    private final int height;
    private final Agent[][] grid;
    private final Random random;
    private final long seed;
    private int turn;

    public Environment(int width, int height, long seed) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Размеры поля должны быть положительными.");
        }
        this.width = width;
        this.height = height;
        this.seed = seed;
        grid = new Agent[height][width];
        random = new Random(seed);
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getTurn() {
        return turn;
    }

    public long getSeed() {
        return seed;
    }

    public Agent getAgent(int x, int y) {
        return isInside(x, y) ? grid[y][x] : null;
    }

    public boolean addAgent(Agent agent) {
        int x = agent.getX();
        int y = agent.getY();
        if (!isEmpty(x, y)) {
            return false;
        }
        grid[y][x] = agent;
        return true;
    }

    boolean moveAgent(Agent agent, int x, int y) {
        if (!contains(agent) || agent.distanceTo(x, y) != 1 || !isEmpty(x, y)) {
            return false;
        }
        relocate(agent, x, y);
        return true;
    }

    boolean consume(Animal animal, Agent food) {
        int x = food.getX();
        int y = food.getY();
        if (!contains(animal) || !contains(food) || animal.distanceTo(x, y) != 1) {
            return false;
        }
        relocate(animal, x, y);
        return true;
    }

    private void relocate(Agent agent, int x, int y) {
        grid[agent.getY()][agent.getX()] = null;
        grid[y][x] = agent;
        agent.setPosition(x, y);
    }

    boolean isInside(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    private boolean isEmpty(int x, int y) {
        return isInside(x, y) && grid[y][x] == null;
    }

    private boolean contains(Agent agent) {
        return getAgent(agent.getX(), agent.getY()) == agent;
    }

    List<Cell> emptyNeighbors(int x, int y) {
        List<Cell> result = new ArrayList<>(4);
        for (Cell cell : List.of(new Cell(x, y - 1), new Cell(x, y + 1),
                new Cell(x - 1, y), new Cell(x + 1, y))) {
            if (isEmpty(cell.x(), cell.y())) {
                result.add(cell);
            }
        }
        return result;
    }

    <T extends Agent> T nearest(Agent observer, Class<T> type, int radius) {
        int centerX = observer.getX();
        int centerY = observer.getY();
        T nearest = null;
        int distance = Integer.MAX_VALUE;
        for (int y = Math.max(0, centerY - radius); y <= Math.min(height - 1, centerY + radius); y++) {
            for (int x = Math.max(0, centerX - radius); x <= Math.min(width - 1, centerX + radius); x++) {
                Agent candidate = grid[y][x];
                int candidateDistance = observer.distanceTo(x, y);
                if (candidate != observer && type.isInstance(candidate) && candidateDistance < distance) {
                    nearest = type.cast(candidate);
                    distance = candidateDistance;
                }
            }
        }
        return nearest;
    }

    int countNear(Agent observer, Class<? extends Agent> type, int radius) {
        int count = 0;
        for (int y = observer.getY() - radius; y <= observer.getY() + radius; y++) {
            for (int x = observer.getX() - radius; x <= observer.getX() + radius; x++) {
                if (type.isInstance(getAgent(x, y))) {
                    count++;
                }
            }
        }
        return count;
    }

    int randomIndex(int bound) {
        return random.nextInt(bound);
    }

    void shuffle(List<?> list) {
        Collections.shuffle(list, random);
    }

    public void nextTurn() {
        List<Agent> snapshot = new ArrayList<>();
        for (Agent[] row : grid) {
            for (Agent agent : row) {
                if (agent != null) {
                    snapshot.add(agent);
                }
            }
        }

        shuffle(snapshot);
        turn++;
        for (Agent agent : snapshot) {
            // Съеденный агент пропускает ход, а новорождённые начнут действовать со следующего.
            if (contains(agent)) {
                agent.act(this);
                if (agent.isDead()) {
                    grid[agent.getY()][agent.getX()] = null;
                }
            }
        }
    }

    public Population population() {
        int plants = 0;
        int herbivores = 0;
        int predators = 0;
        for (Agent[] row : grid) {
            for (Agent agent : row) {
                if (agent instanceof Plant) {
                    plants++;
                } else if (agent instanceof Herbivore) {
                    herbivores++;
                } else if (agent instanceof Predator) {
                    predators++;
                }
            }
        }
        return new Population(plants, herbivores, predators);
    }

    record Cell(int x, int y) {
    }

    public record Population(int plants, int herbivores, int predators) {
        public boolean allPresent() {
            return plants > 0 && herbivores > 0 && predators > 0;
        }

        public boolean isEmpty() {
            return plants == 0 && herbivores == 0 && predators == 0;
        }

        public List<String> extinctSpecies() {
            List<String> extinct = new ArrayList<>(3);
            if (plants == 0) {
                extinct.add("растения");
            }
            if (herbivores == 0) {
                extinct.add("травоядные");
            }
            if (predators == 0) {
                extinct.add("хищники");
            }
            return extinct;
        }

        @Override
        public String toString() {
            return "Растения %d · Травоядные %d · Хищники %d".formatted(plants, herbivores, predators);
        }
    }
}
