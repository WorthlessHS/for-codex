import java.util.ArrayList;
import java.util.List;

public final class Simulation {
    public static final int WIDTH = 40;
    public static final int HEIGHT = 25;
    public static final long DEFAULT_SEED = 42;

    private static final int INITIAL_PLANTS = 300;
    private static final int INITIAL_HERBIVORES = 60;
    private static final int INITIAL_PREDATORS = 10;
    private static final int LOW_ENERGY = 8;
    private static final int DROUGHT_GROWTH = -3;

    private Simulation() {
    }

    public static Environment create(long seed) {
        return create(Scenario.BALANCED, seed);
    }

    public static Environment create(Scenario scenario, long seed) {
        Environment environment = new Environment(WIDTH, HEIGHT, seed);
        if (scenario == Scenario.BALANCED) {
            populateBalanced(environment);
        } else {
            populateDemonstration(environment, scenario);
        }
        return environment;
    }

    private static void populateBalanced(Environment environment) {
        List<Environment.Cell> cells = new ArrayList<>(WIDTH * HEIGHT);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                cells.add(new Environment.Cell(x, y));
            }
        }

        environment.shuffle(cells);
        int herbivoreStart = INITIAL_PLANTS;
        int predatorStart = herbivoreStart + INITIAL_HERBIVORES;
        for (int i = 0; i < predatorStart + INITIAL_PREDATORS; i++) {
            Environment.Cell cell = cells.get(i);
            Agent agent;
            if (i < herbivoreStart) {
                agent = new Plant(cell.x(), cell.y());
            } else if (i < predatorStart) {
                agent = new Herbivore(cell.x(), cell.y());
            } else {
                agent = new Predator(cell.x(), cell.y());
            }
            environment.addAgent(agent);
        }
    }

    private static void populateDemonstration(Environment environment, Scenario scenario) {
        // Растения занимают один участок. В сценариях голода вид начинает ход вдали от своей пищи.
        for (int y = 18; y < 22; y++) {
            for (int x = 3; x < 9; x++) {
                Plant plant = scenario == Scenario.DROUGHT ? new Plant(x, y, DROUGHT_GROWTH) : new Plant(x, y);
                environment.addAgent(plant);
            }
        }

        Environment.Cell herbivoreCorner = switch (scenario) {
            case HERBIVORE_FAMINE -> new Environment.Cell(33, 2);
            case DROUGHT -> new Environment.Cell(18, 16);
            default -> new Environment.Cell(4, 15);
        };
        for (int i = 0; i < 6; i++) {
            int x = herbivoreCorner.x() + i % 3;
            int y = herbivoreCorner.y() + i / 3;
            Herbivore animal = scenario == Scenario.HERBIVORE_FAMINE
                    ? new Herbivore(x, y, LOW_ENERGY) : new Herbivore(x, y);
            environment.addAgent(animal);
        }

        Environment.Cell predatorCorner = scenario == Scenario.HERBIVORE_FAMINE
                ? new Environment.Cell(12, 18) : new Environment.Cell(34, 3);
        for (int i = 0; i < 4; i++) {
            int x = predatorCorner.x() + i % 2;
            int y = predatorCorner.y() + i / 2;
            Predator animal = scenario == Scenario.PREDATOR_FAMINE
                    ? new Predator(x, y, LOW_ENERGY) : new Predator(x, y);
            environment.addAgent(animal);
        }
    }

    public enum Scenario {
        BALANCED("balanced", "Равновесие"),
        PREDATOR_FAMINE("predators", "Вымирают хищники"),
        HERBIVORE_FAMINE("herbivores", "Вымирают травоядные"),
        DROUGHT("plants", "Вымирают растения");

        private final String key;
        private final String title;

        Scenario(String key, String title) {
            this.key = key;
            this.title = title;
        }

        public static Scenario fromKey(String key) {
            for (Scenario scenario : values()) {
                if (scenario.key.equals(key)) {
                    return scenario;
                }
            }
            throw new IllegalArgumentException("Допустимые сценарии — balanced, predators, herbivores и plants.");
        }

        @Override
        public String toString() {
            return title;
        }
    }
}
