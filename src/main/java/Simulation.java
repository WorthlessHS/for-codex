import java.util.ArrayList;
import java.util.List;

public final class Simulation {
    public static final int WIDTH = 40;
    public static final int HEIGHT = 25;

    private static final int SCARCE_PREY_TURN_COST = 5;

    private Simulation() {
    }

    public static Environment create(Scenario scenario) {
        Environment environment = new Environment(WIDTH, HEIGHT);
        List<Environment.Cell> cells = new ArrayList<>(WIDTH * HEIGHT);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                cells.add(new Environment.Cell(x, y));
            }
        }

        environment.shuffle(cells);
        int herbivoreStart = scenario.plants;
        int predatorStart = herbivoreStart + scenario.herbivores;
        for (int i = 0; i < predatorStart + scenario.predators; i++) {
            Environment.Cell cell = cells.get(i);
            int x = cell.x();
            int y = cell.y();
            Agent agent;
            if (i < herbivoreStart) {
                agent = createPlant(environment, scenario, x, y);
            } else if (i < predatorStart) {
                agent = scenario == Scenario.BALANCED
                        ? new Herbivore(x, y) : new Herbivore(x, y, 22 + environment.randomIndex(15));
            } else {
                agent = createPredator(environment, scenario, x, y);
            }
            environment.addAgent(agent);
        }
        return environment;
    }

    private static Plant createPlant(Environment environment, Scenario scenario, int x, int y) {
        return switch (scenario) {
            case HERBIVORE_FAMINE -> new Plant(x, y, 0);
            case DROUGHT -> new Plant(x, y, 30 + environment.randomIndex(31),
                    -1 - environment.randomIndex(2));
            default -> new Plant(x, y);
        };
    }

    private static Predator createPredator(Environment environment, Scenario scenario, int x, int y) {
        if (scenario == Scenario.BALANCED) {
            return new Predator(x, y);
        }
        int turnCost = scenario == Scenario.PREDATOR_FAMINE ? SCARCE_PREY_TURN_COST : Predator.TURN_COST;
        int minimumPrey = scenario == Scenario.HERBIVORE_FAMINE ? 1 : Predator.MIN_PREY;
        return new Predator(x, y, 100 + environment.randomIndex(41), turnCost, minimumPrey);
    }

    public enum Scenario {
        BALANCED("balanced", "Равновесие", 300, 60, 10),
        PREDATOR_FAMINE("predators", "Вымирают хищники", 135, 14, 8),
        HERBIVORE_FAMINE("herbivores", "Вымирают травоядные", 65, 50, 25),
        DROUGHT("plants", "Вымирают растения", 160, 44, 7);

        private final String key;
        private final String title;
        private final int plants;
        private final int herbivores;
        private final int predators;

        Scenario(String key, String title, int plants, int herbivores, int predators) {
            this.key = key;
            this.title = title;
            this.plants = plants;
            this.herbivores = herbivores;
            this.predators = predators;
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
