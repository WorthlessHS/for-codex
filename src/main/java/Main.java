import java.util.Objects;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;

public class Main extends Application {
    private static final int CELL_SIZE = 18;
    private static final int SPRITE_SIZE = 16;
    private static final Color FIELD_COLOR = Color.web("#F2F1E8");
    private static final Color GRID_COLOR = Color.web("#E0E2D6");
    private static final Color GRID_SECTION_COLOR = Color.web("#C6CCBC");
    private static final PseudoClass EXTINCT = PseudoClass.getPseudoClass("extinct");

    private final TextField seedInput = new TextField(String.valueOf(Simulation.DEFAULT_SEED));
    private final TextField turnsInput = new TextField("100");
    private final ComboBox<Integer> delayInput = new ComboBox<>();
    private final ComboBox<Simulation.Scenario> scenarioInput = new ComboBox<>();
    private final Button stepButton = new Button("Один ход");
    private final Button runButton = new Button("Запустить");
    private final Button resetButton = new Button("Новый запуск");
    private final Label turnLabel = new Label();
    private final Label plantsLabel = new Label();
    private final Label herbivoresLabel = new Label();
    private final Label predatorsLabel = new Label();
    private final Label statusLabel = new Label();
    private final Canvas field = new Canvas(Simulation.WIDTH * CELL_SIZE, Simulation.HEIGHT * CELL_SIZE);

    private Environment environment;
    private Simulation.Scenario scenario = Simulation.Scenario.BALANCED;
    private Timeline timeline;
    private int remainingTurns;
    private Image plantImage;
    private Image herbivoreImage;
    private Image predatorImage;

    @Override
    public void start(Stage stage) {
        environment = Simulation.create(Simulation.DEFAULT_SEED);
        plantImage = loadImage("clover");
        herbivoreImage = loadImage("hare");
        predatorImage = loadImage("fox");

        Label title = new Label("Искусственная жизнь");
        title.getStyleClass().add("page-title");
        turnLabel.getStyleClass().add("turn-counter");
        HBox header = new HBox(12, title, spacer(), turnLabel);
        header.setAlignment(Pos.CENTER_LEFT);

        Label fieldSize = new Label("%d × %d клеток".formatted(Simulation.WIDTH, Simulation.HEIGHT));
        fieldSize.getStyleClass().add("secondary");
        statusLabel.getStyleClass().add("secondary");
        HBox boardFooter = new HBox(8, statusLabel, spacer(), fieldSize);
        VBox board = new VBox(10, field, boardFooter);
        board.getStyleClass().add("board");

        VBox sidebar = new VBox(12, createPopulationPanel(), createControls());
        sidebar.setPrefWidth(244);
        HBox content = new HBox(16, board, sidebar);
        VBox root = new VBox(14, header, content);
        root.setPadding(new Insets(22));
        root.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/style.css")).toExternalForm());
        Scene scene = new Scene(root);
        scene.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE && timeline != null) {
                stopRun("Пауза");
                event.consume();
            }
        });
        stage.setTitle("Искусственная жизнь");
        stage.setScene(scene);
        stage.setResizable(false);
        render(environment.population());
        stage.show();
    }

    private VBox createPopulationPanel() {
        Label heading = new Label("Популяции");
        heading.getStyleClass().add("panel-heading");
        VBox panel = new VBox(7, heading,
                populationRow("Растения", plantImage, plantsLabel, "plants"),
                populationRow("Травоядные", herbivoreImage, herbivoresLabel, "herbivores"),
                populationRow("Хищники", predatorImage, predatorsLabel, "predators"));
        panel.getStyleClass().add("panel");
        return panel;
    }

    private HBox populationRow(String name, Image image, Label count, String speciesClass) {
        ImageView icon = new ImageView(image);
        icon.setFitWidth(26);
        icon.setFitHeight(26);
        count.getStyleClass().add("population-count");
        HBox row = new HBox(8, icon, new Label(name), spacer(), count);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().addAll("population-row", speciesClass);
        return row;
    }

    private VBox createControls() {
        Label heading = new Label("Управление");
        heading.getStyleClass().add("panel-heading");
        seedInput.setPrefColumnCount(7);
        seedInput.setTooltip(new Tooltip("Одинаковые сценарий и seed повторяют весь ход симуляции. "
                + "Измените число для другого прогона."));
        turnsInput.setPrefColumnCount(5);
        delayInput.getItems().addAll(20, 50, 100, 250, 500);
        delayInput.setValue(50);
        delayInput.setMaxWidth(Double.MAX_VALUE);
        scenarioInput.getItems().setAll(Simulation.Scenario.values());
        scenarioInput.setValue(scenario);
        scenarioInput.setMaxWidth(Double.MAX_VALUE);
        scenarioInput.setOnAction(event -> reset());
        Label scenarioLabel = new Label("Сценарий");
        scenarioLabel.setLabelFor(scenarioInput);
        VBox scenarioSetting = new VBox(4, scenarioLabel, scenarioInput);

        stepButton.setOnAction(event -> advance());
        runButton.setOnAction(event -> toggleRun());
        resetButton.setOnAction(event -> reset());
        seedInput.setOnAction(event -> reset());
        turnsInput.setOnAction(event -> toggleRun());
        runButton.getStyleClass().add("primary");
        stepButton.setMaxWidth(Double.MAX_VALUE);
        runButton.setMaxWidth(Double.MAX_VALUE);
        resetButton.setMaxWidth(Double.MAX_VALUE);
        HBox actions = new HBox(8, stepButton, runButton);
        HBox.setHgrow(stepButton, Priority.ALWAYS);
        HBox.setHgrow(runButton, Priority.ALWAYS);

        Label turnsLabel = new Label("Ходов");
        turnsLabel.setLabelFor(turnsInput);
        turnsInput.setAccessibleText("Количество ходов в серии");
        Label delayLabel = new Label("Интервал, мс");
        delayLabel.setLabelFor(delayInput);
        Label seedLabel = new Label("Seed");
        seedLabel.setLabelFor(seedInput);
        GridPane settings = new GridPane(12, 8);
        settings.addRow(0, turnsLabel, turnsInput);
        settings.addRow(1, delayLabel, delayInput);
        settings.addRow(2, seedLabel, seedInput);
        GridPane.setHgrow(turnsInput, Priority.ALWAYS);

        VBox panel = new VBox(12, heading, scenarioSetting, actions, settings, resetButton);
        panel.getStyleClass().add("panel");
        return panel;
    }

    private Region spacer() {
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        return space;
    }

    private Image loadImage(String name) {
        return new Image(Objects.requireNonNull(getClass().getResource("/images/" + name + ".png")).toExternalForm());
    }

    private void advance() {
        boolean allPresentBefore = environment.population().allPresent();
        environment.nextTurn();
        Environment.Population population = environment.population();
        render(population);

        if (allPresentBefore && !population.allPresent()) {
            stopRun("Ход " + environment.getTurn() + " · " + extinctionMessage(population));
        } else if (population.isEmpty()) {
            stopRun("Поле опустело.");
        } else if (timeline != null && --remainingTurns == 0) {
            stopRun("Серия ходов завершена.");
        }
    }

    private void toggleRun() {
        if (timeline != null) {
            stopRun("Пауза");
            return;
        }

        try {
            remainingTurns = Integer.parseInt(turnsInput.getText().strip());
            if (remainingTurns <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            statusLabel.setText("Укажите положительное целое число ходов.");
            return;
        }

        timeline = new Timeline(new KeyFrame(Duration.millis(delayInput.getValue()), event -> advance()));
        timeline.setCycleCount(Timeline.INDEFINITE);
        updateControls();
        statusLabel.setText("Симуляция идёт.");
        timeline.play();
    }

    private void reset() {
        try {
            long seed = Long.parseLong(seedInput.getText().strip());
            stopRun("");
            scenario = scenarioInput.getValue();
            environment = Simulation.create(scenario, seed);
            render(environment.population());
        } catch (NumberFormatException ex) {
            if (scenarioInput.getValue() != scenario) {
                scenarioInput.setValue(scenario);
            }
            statusLabel.setText("Seed должен быть целым числом.");
        }
    }

    private void stopRun(String message) {
        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }
        statusLabel.setText(message);
        updateControls();
    }

    private void updateControls() {
        boolean running = timeline != null;
        boolean empty = environment.population().isEmpty();
        runButton.setText(running ? "Пауза" : "Запустить");
        stepButton.setDisable(running || empty);
        runButton.setDisable(empty);
        delayInput.setDisable(running);
        turnsInput.setDisable(running);
    }

    private void render(Environment.Population population) {
        GraphicsContext graphics = field.getGraphicsContext2D();
        graphics.setFill(FIELD_COLOR);
        graphics.fillRect(0, 0, field.getWidth(), field.getHeight());
        for (int x = 1; x < Simulation.WIDTH; x++) {
            double line = x * CELL_SIZE + 0.5;
            graphics.setStroke(x % 5 == 0 ? GRID_SECTION_COLOR : GRID_COLOR);
            graphics.strokeLine(line, 0, line, field.getHeight());
        }
        for (int y = 1; y < Simulation.HEIGHT; y++) {
            double line = y * CELL_SIZE + 0.5;
            graphics.setStroke(y % 5 == 0 ? GRID_SECTION_COLOR : GRID_COLOR);
            graphics.strokeLine(0, line, field.getWidth(), line);
        }
        graphics.setStroke(GRID_SECTION_COLOR);
        graphics.strokeRect(0.5, 0.5, field.getWidth() - 1, field.getHeight() - 1);

        int inset = (CELL_SIZE - SPRITE_SIZE) / 2;
        for (int y = 0; y < Simulation.HEIGHT; y++) {
            for (int x = 0; x < Simulation.WIDTH; x++) {
                Agent agent = environment.getAgent(x, y);
                Image image = switch (agent) {
                    case Plant plant -> plantImage;
                    case Herbivore herbivore -> herbivoreImage;
                    case Predator predator -> predatorImage;
                    case null, default -> null;
                };
                if (image != null) {
                    graphics.drawImage(image, x * CELL_SIZE + inset, y * CELL_SIZE + inset,
                            SPRITE_SIZE, SPRITE_SIZE);
                }
            }
        }

        turnLabel.setText("Ход " + environment.getTurn());
        updatePopulationLabel(plantsLabel, population.plants());
        updatePopulationLabel(herbivoresLabel, population.herbivores());
        updatePopulationLabel(predatorsLabel, population.predators());
        String state = population.allPresent() ? "Все три вида присутствуют." : extinctionMessage(population);
        statusLabel.setText("Seed " + environment.getSeed() + " · " + state);
        updateControls();
    }

    private void updatePopulationLabel(Label label, int count) {
        label.setText(Integer.toString(count));
        label.pseudoClassStateChanged(EXTINCT, count == 0);
    }

    private String extinctionMessage(Environment.Population population) {
        return "Исчезли " + String.join(", ", population.extinctSpecies()) + ".";
    }

    @Override
    public void stop() {
        if (timeline != null) {
            timeline.stop();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
