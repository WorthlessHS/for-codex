public class Plant extends Agent {
    private static final int INITIAL_ENERGY = 20;
    private static final int GROWTH = 5;
    private static final int REPRODUCTION_THRESHOLD = 29;
    private static final int MAX_ENERGY = 60;
    private static final int LOCAL_PLANT_LIMIT = 4;
    private final int growth;

    public Plant(int x, int y) {
        this(x, y, INITIAL_ENERGY, GROWTH);
    }

    Plant(int x, int y, int growth) {
        this(x, y, INITIAL_ENERGY, growth);
    }

    Plant(int x, int y, int energy, int growth) {
        super(x, y, energy);
        this.growth = growth;
    }

    @Override
    public void act(Environment environment) {
        energy = Math.min(MAX_ENERGY, energy + growth);
        if (!isDead() && environment.countNear(this, Plant.class, 1) < LOCAL_PLANT_LIMIT) {
            reproduce(environment, REPRODUCTION_THRESHOLD);
        }
    }

    @Override
    protected Agent createChild(int x, int y) {
        return new Plant(x, y, INITIAL_ENERGY, growth);
    }

    @Override
    public char getSymbol() {
        return 'Р';
    }
}
