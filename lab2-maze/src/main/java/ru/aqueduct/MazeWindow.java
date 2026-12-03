package ru.aqueduct;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.ExecutionException;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;

public final class MazeWindow extends JFrame {
    private static final String VERSION = "1.2";
    private static final Color BG = new Color(0x10191B);
    private static final Color CARD = new Color(0x19272A);
    private static final Color LINE = new Color(0x354849);
    private static final Color TEXT = new Color(0xE6F0E9);
    private static final Color MUTED = new Color(0xA6BDB6);
    private static final Color ACCENT = new Color(0x93DFCC);
    private static final Color WARM = new Color(0xF5C788);
    private static final Font MONO = new Font(Font.MONOSPACED, Font.PLAIN, 12);
    private static final int[] ZOOMS = {75, 100, 125, 150, 200};

    private enum Brush {
        FLOOR("Проход", Tile.FLOOR), WALL("Стена", Tile.WALL), WATER("Вода", Tile.WATER),
        SHOCK("Ток", Tile.SHOCK), START("Старт", null), GOAL("Сыр", null);

        final String label;
        final Tile tile;
        Brush(String label, Tile tile) { this.label = label; this.tile = tile; }
    }

    private Maze maze = Maze.preset();
    private Rewards rewards = Rewards.DEFAULT;
    private MazeRun run = new MazeRun(maze, rewards);
    private Brush brush = Brush.WALL;
    private final MazeCanvas canvas = new MazeCanvas(this::paintCell);
    private final JTextField rows = number("Строки", maze.rows);
    private final JTextField columns = number("Столбцы", maze.columns);
    private final JTextField cheese = number("Награда за сыр", rewards.cheese());
    private final JTextField water = number("Награда за воду", rewards.water());
    private final JTextField shock = number("Штраф за ток", rewards.shock());
    private final JTextField episodes = number("Эпизоды", 2_000);
    private final JLabel dimensions = label("", MUTED, MONO);
    private final JLabel zoomLevel = label("100%", MUTED, MONO);
    private final JLabel status = label("Измените поле или начните обучение.", MUTED, font(14, Font.PLAIN));
    private final JLabel progressText = label("Ожидает запуска", MUTED, MONO);
    private final JLabel score = label("0", ACCENT, font(27, Font.BOLD));
    private final JLabel moves = label("0", TEXT, font(27, Font.BOLD));
    private final JLabel drinks = label("0", MazeCanvas.WATER, font(27, Font.BOLD));
    private final JLabel feedback = label("На старте", TEXT, font(15, Font.BOLD));
    private final JProgressBar progress = new JProgressBar();
    private final JButton train = button("Обучить", true, this::toggleTraining);
    private final JButton play = button("Показать маршрут", true, this::togglePlay);
    private final JToggleButton attemptView = new JToggleButton("Последняя попытка");
    private final JButton step = button("Шаг", false, this::advanceReplay);
    private final JButton reset = button("На старт", false, () -> {
        resetRun();
        canvas.revealPosition();
    });
    private final Timer timer = new Timer(135, event -> advanceReplay());

    private int zoom = 1;
    private int cursor;
    private boolean replay;
    private Direction[] route = new Direction[0];
    private Direction[] optimizedRoute = new Direction[0];
    private Direction[] lastAttempt = new Direction[0];
    private SwingWorker<QTrainer.Result, QTrainer.Progress> worker;

    public MazeWindow() {
        super("Акведук " + VERSION + " · Мышь в лабиринте");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(950, 690));
        setSize(1260, 820);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(0, 17));
        root.setBackground(BG);
        root.setBorder(new EmptyBorder(18, 22, 16, 22));
        root.add(header(), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(16, 0));
        body.setOpaque(false);
        body.add(workspace(), BorderLayout.CENTER);
        body.add(sidebar(), BorderLayout.EAST);
        root.add(body, BorderLayout.CENTER);
        root.add(footer(), BorderLayout.SOUTH);
        setContentPane(root);
        bindKeyboard();
        resetRun();
    }

    private JPanel header() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel title = column();
        title.add(label("Акведук", TEXT, font(41, Font.BOLD)));
        title.add(Box.createVerticalStrut(4));
        title.add(label("Мышь в лабиринте", MUTED, font(15, Font.PLAIN)));
        header.add(title, BorderLayout.WEST);
        JLabel task = label("ЛАБОРАТОРНАЯ № 02    /    ЗАДАЧА 1.11    /    V" + VERSION, ACCENT, MONO);
        header.add(task, BorderLayout.EAST);
        return header;
    }

    private JPanel workspace() {
        JPanel area = new JPanel(new BorderLayout(0, 10));
        area.setOpaque(false);
        JPanel field = bordered(new BorderLayout(), MazeCanvas.GROUND);
        JPanel fieldHeader = new JPanel(new BorderLayout());
        fieldHeader.setBackground(CARD);
        fieldHeader.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, LINE), new EmptyBorder(6, 12, 6, 8)));
        JPanel title = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        title.setOpaque(false);
        title.add(label("Схема лабиринта", TEXT, font(16, Font.BOLD)));
        title.add(dimensions);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        tools.setOpaque(false);
        tools.add(button("−", false, () -> changeZoom(-1)));
        tools.add(zoomLevel);
        tools.add(button("+", false, () -> changeZoom(1)));
        fieldHeader.add(title, BorderLayout.WEST);
        fieldHeader.add(tools, BorderLayout.EAST);
        field.add(fieldHeader, BorderLayout.NORTH);
        JScrollPane viewport = scroll(canvas);
        viewport.getViewport().setBackground(MazeCanvas.GROUND);
        field.add(viewport, BorderLayout.CENTER);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.CENTER, 18, 8));
        legend.setBackground(CARD);
        legend.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LINE));
        legend.add(label("● Мышь", MazeCanvas.MOUSE, font(12, Font.PLAIN)));
        legend.add(label("● Сыр", MazeCanvas.CHEESE, font(12, Font.PLAIN)));
        legend.add(label("● Вода", MazeCanvas.WATER, font(12, Font.PLAIN)));
        legend.add(label("● Ток", MazeCanvas.POWER, font(12, Font.PLAIN)));
        legend.add(label("● След", MazeCanvas.TRAIL, font(12, Font.PLAIN)));
        field.add(legend, BorderLayout.SOUTH);
        area.add(field, BorderLayout.CENTER);

        JPanel metrics = new JPanel(new GridLayout(1, 4, 8, 0));
        metrics.setOpaque(false);
        metrics.add(metric("Сумма наград", score));
        metrics.add(metric("Ходы", moves));
        metrics.add(metric("Вода собрана", drinks));
        metrics.add(metric("Последний ход", feedback));
        area.add(metrics, BorderLayout.SOUTH);
        return area;
    }

    private JScrollPane sidebar() {
        JPanel side = new SidebarPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setOpaque(true);
        side.setBackground(BG);
        JPanel edit = card("Редактор");
        edit.add(grid(2, field("Строки", rows), field("Столбцы", columns)));
        edit.add(Box.createVerticalStrut(6));
        edit.add(grid(2, button("Сгенерировать", false, this::generate),
            button("Пример", false, () -> useMaze(Maze.preset(), "Открыта схема 9 × 15."))));
        edit.add(Box.createVerticalStrut(11));
        edit.add(label("Кисть", MUTED, font(12, Font.PLAIN)));
        edit.add(Box.createVerticalStrut(4));
        JPanel brushes = new JPanel(new GridLayout(2, 3, 5, 4));
        brushes.setOpaque(false);
        brushes.setAlignmentX(LEFT_ALIGNMENT);
        ButtonGroup group = new ButtonGroup();
        for (Brush option : Brush.values()) {
            JToggleButton choice = new JToggleButton(option.label);
            styleButton(choice, false);
            group.add(choice);
            choice.setSelected(brush == option);
            choice.addActionListener(event -> brush = option);
            brushes.add(choice);
        }
        edit.add(brushes);
        edit.add(Box.createVerticalStrut(7));
        edit.add(label("Щёлкните по клетке или проведите кистью.", MUTED, font(11, Font.PLAIN)));
        side.add(edit);
        side.add(Box.createVerticalStrut(9));

        JPanel learn = card("Обучение");
        learn.add(grid(3, field("Сыр +Z", cheese), field("Вода +x", water), field("Ток −y", shock)));
        learn.add(Box.createVerticalStrut(7));
        learn.add(grid(2, field("Эпизоды", episodes), field("Награды", button("Применить", false, this::applyRewards))));
        learn.add(Box.createVerticalStrut(7));
        learn.add(grid(1, train));
        learn.add(Box.createVerticalStrut(9));
        progress.setPreferredSize(new Dimension(1, 5));
        progress.setMaximumSize(new Dimension(Integer.MAX_VALUE, 5));
        progress.setBorderPainted(false);
        progress.setBackground(BG);
        progress.setForeground(ACCENT);
        progress.setAlignmentX(LEFT_ALIGNMENT);
        learn.add(progress);
        learn.add(Box.createVerticalStrut(6));
        learn.add(progressText);
        side.add(learn);
        side.add(Box.createVerticalStrut(9));

        JPanel view = card("Просмотр");
        styleButton(attemptView, false);
        attemptView.setToolTipText("Показать все фактические ходы последнего эпизода");
        attemptView.addActionListener(event -> {
            route = attemptView.isSelected() ? lastAttempt : optimizedRoute;
            resetRun();
        });
        view.add(grid(1, attemptView));
        view.add(Box.createVerticalStrut(5));
        view.add(grid(1, play));
        view.add(Box.createVerticalStrut(5));
        view.add(grid(2, step, reset));
        side.add(view);
        side.add(Box.createVerticalGlue());

        JScrollPane scroll = scroll(side);
        scroll.setPreferredSize(new Dimension(316, 0));
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(28);
        return scroll;
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new BorderLayout(12, 0));
        footer.setOpaque(false);
        footer.add(status, BorderLayout.CENTER);
        footer.add(label("Ручной ход   ↑ ↓ ← →   /   WASD", MUTED, MONO), BorderLayout.EAST);
        return footer;
    }

    private void bindKeyboard() {
        bind(Direction.NORTH, KeyEvent.VK_UP, KeyEvent.VK_W);
        bind(Direction.EAST, KeyEvent.VK_RIGHT, KeyEvent.VK_D);
        bind(Direction.SOUTH, KeyEvent.VK_DOWN, KeyEvent.VK_S);
        bind(Direction.WEST, KeyEvent.VK_LEFT, KeyEvent.VK_A);
    }

    private void bind(Direction direction, int arrow, int letter) {
        for (int key : new int[]{arrow, letter}) {
            getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(key, 0), direction);
        }
        getRootPane().getActionMap().put(direction, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) {
                Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                if (focus instanceof JTextField || worker != null || timer.isRunning() || run.finished()) return;
                replay = false;
                displayStep(run.step(direction));
                message(run.finished() ? "Сыр найден вручную." : "Ручной ход.", false);
                updateButtons();
            }
        });
    }

    private void generate() {
        try {
            int height = parse(rows, "Строки");
            int width = parse(columns, "Столбцы");
            useMaze(Maze.generate(height, width, new SplittableRandom()), "Сгенерирована новая схема.");
        } catch (IllegalArgumentException ex) {
            message(ex.getMessage(), true);
        }
    }

    private void useMaze(Maze replacement, String text) {
        maze = replacement;
        rows.setText(Integer.toString(maze.rows));
        columns.setText(Integer.toString(maze.columns));
        invalidateTraining();
        message(text, false);
        SwingUtilities.invokeLater(canvas::revealPosition);
    }

    private void paintCell(int cell) {
        if (worker != null || timer.isRunning()) return;
        boolean changed = brush.tile != null
            ? maze.paint(cell, brush.tile) : maze.placeMarker(cell, brush == Brush.START);
        if (!changed) return;
        invalidateTraining();
        message("Схема изменена. Можно начать обучение.", false);
    }

    private void applyRewards() {
        try {
            Rewards selected = readRewards();
            if (!selected.equals(rewards)) {
                rewards = selected;
                invalidateTraining();
            }
            message("Награды применены.", false);
        } catch (IllegalArgumentException ex) {
            message(ex.getMessage(), true);
        }
    }

    private Rewards readRewards() {
        return new Rewards(parse(cheese, "Z"), parse(water, "x"), parse(shock, "y"));
    }

    private void toggleTraining() {
        if (worker != null) {
            invalidateTraining();
            message("Обучение остановлено.", false);
            return;
        }
        try {
            Rewards selected = readRewards();
            int count = parse(episodes, "Эпизоды");
            if (count < 1 || count > 100_000) {
                throw new IllegalArgumentException("Число эпизодов должно быть от 1 до 100 000.");
            }
            rewards = selected;
            invalidateTraining();
            startTraining(count);
        } catch (IllegalArgumentException ex) {
            message(ex.getMessage(), true);
        }
    }

    private void startTraining(int count) {
        Maze snapshot = maze.copy();
        Rewards trainingRewards = rewards;
        progress.setMaximum(count);
        worker = new SwingWorker<>() {
            @Override protected QTrainer.Result doInBackground() {
                return new QTrainer().train(snapshot, trainingRewards, count,
                    new SplittableRandom().nextLong(), this::publish, this::isCancelled);
            }
            @Override protected void process(List<QTrainer.Progress> updates) {
                if (worker != this) return;
                QTrainer.Progress last = updates.getLast();
                progress.setValue(last.completed());
                progressText.setText("%d / %d    ·    успехов %d".formatted(last.completed(), count, last.successes()));
                if (last.bestScore() != null) {
                    message("Обучение… Лучшая сумма: " + signed(last.bestScore()), false);
                }
            }
            @Override protected void done() {
                if (worker != this) return;
                worker = null;
                try {
                    QTrainer.Result result = get();
                    optimizedRoute = result.actions();
                    lastAttempt = result.lastAttempt();
                    attemptView.setSelected(lastAttempt.length > 0 && (count == 1 || !result.hasRoute()));
                    route = attemptView.isSelected() ? lastAttempt : optimizedRoute;
                    progress.setValue(result.completed());
                    progressText.setText("%d / %d    ·    успехов %d".formatted(
                        result.completed(), count, result.successes()));
                    if (!result.reachable()) {
                        message("Сыр недостижим. Соедините старт и цель проходами.", true);
                    } else if (result.hasRoute() && attemptView.isSelected()) {
                        message("Сыр найден в первой попытке · %d фактических ходов.".formatted(lastAttempt.length), false);
                    } else if (result.hasRoute()) {
                        message("Маршрут после обработки · %d ходов · сумма %s".formatted(route.length, signed(result.score())), false);
                    } else {
                        message("Мышь не нашла сыр. Доступен просмотр последней попытки.", true);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    message("Ожидание результата прервано.", true);
                } catch (ExecutionException ex) {
                    message("Обучение завершилось с ошибкой.", true);
                    ex.getCause().printStackTrace();
                }
                updateButtons();
            }
        };
        message("Обучение…", false);
        progressText.setText("0 / " + count);
        updateButtons();
        worker.execute();
    }

    private void invalidateTraining() {
        if (worker != null) {
            SwingWorker<QTrainer.Result, QTrainer.Progress> current = worker;
            worker = null;
            current.cancel(true);
        }
        route = new Direction[0];
        optimizedRoute = route;
        lastAttempt = route;
        attemptView.setSelected(false);
        progress.setValue(0);
        progressText.setText("Ожидает запуска");
        resetRun();
    }

    private void resetRun() {
        timer.stop();
        replay = false;
        cursor = 0;
        run = new MazeRun(maze, rewards);
        canvas.reset(maze, run);
        dimensions.setText(maze.rows + " × " + maze.columns);
        score.setText("0");
        moves.setText("0");
        drinks.setText("0");
        feedback.setText("На старте");
        feedback.setForeground(TEXT);
        message(route.length > 0 ? replayLabel() + " · готово к просмотру." : "Измените поле или начните обучение.", false);
        updateButtons();
    }

    private void startReplayIfNeeded() {
        if (replay && cursor < route.length) return;
        resetRun();
        replay = true;
    }

    private void togglePlay() {
        if (route.length == 0) return;
        if (timer.isRunning()) {
            timer.stop();
            message("Пауза · ход " + cursor + " из " + route.length, false);
        } else {
            startReplayIfNeeded();
            message(replayLabel() + " · воспроизведение…", false);
            timer.start();
        }
        updateButtons();
    }

    private void advanceReplay() {
        if (route.length == 0) return;
        startReplayIfNeeded();
        displayStep(run.step(route[cursor++]));
        if (cursor == route.length) {
            timer.stop();
            String outcome = run.finished() ? "Сыр найден" : "Лимит ходов исчерпан";
            message(replayLabel() + " · " + outcome + " · сумма " + signed(run.score()), false);
        } else {
            message(replayLabel() + " · ход " + cursor + " из " + route.length, false);
        }
        updateButtons();
    }

    private String replayLabel() {
        return attemptView.isSelected() ? "Последняя попытка" : "Маршрут после обработки";
    }

    private void displayStep(MazeRun.Step transition) {
        score.setText(signed(run.score()));
        moves.setText(Integer.toString(run.moves()));
        drinks.setText(Integer.toString(run.waterCount()));
        String event = switch (transition.event()) {
            case MOVE -> "Проход";
            case BLOCKED -> "Преграда";
            case DRINK -> "Вода";
            case SHOCK -> "Ток";
            case CHEESE -> "Сыр";
        };
        feedback.setForeground(transition.reward() >= 0 ? ACCENT : WARM);
        feedback.setText(event + "  " + signed(transition.reward()));
        canvas.showStep(transition);
    }

    private void updateButtons() {
        train.setText(worker == null ? "Обучить" : "Остановить");
        boolean hasRoute = route.length > 0;
        attemptView.setEnabled(optimizedRoute.length > 0 && lastAttempt.length > 0);
        play.setEnabled(hasRoute);
        String show = attemptView.isSelected() ? "Показать попытку" : "Показать маршрут";
        play.setText(timer.isRunning() ? "Пауза" : replay && cursor < route.length ? "Продолжить" : show);
        step.setEnabled(hasRoute && !timer.isRunning());
        reset.setEnabled(worker == null);
    }

    private void changeZoom(int delta) {
        zoom = Math.clamp(zoom + delta, 0, ZOOMS.length - 1);
        canvas.setZoom(ZOOMS[zoom] / 100.0);
        zoomLevel.setText(ZOOMS[zoom] + "%");
    }

    private void message(String text, boolean warning) {
        status.setText(text);
        status.setForeground(warning ? WARM : MUTED);
    }

    private static String signed(long value) {
        return value > 0 ? "+" + value : value < 0 ? "−" + (-value) : "0";
    }

    private static int parse(JTextField field, String name) {
        try {
            return Integer.parseInt(field.getText().strip());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Поле «" + name + "» должно содержать целое число.");
        }
    }

    private static Font font(int size, int weight) { return new Font(Font.SANS_SERIF, weight, size); }

    private static JLabel label(String text, Color color, Font face) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        label.setFont(face);
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    private static JTextField number(String name, int value) {
        JTextField field = new JTextField(Integer.toString(value), 4);
        field.getAccessibleContext().setAccessibleName(name);
        field.setBackground(BG);
        field.setForeground(TEXT);
        field.setCaretColor(ACCENT);
        field.setFont(MONO);
        field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
            new EmptyBorder(4, 7, 4, 7)));
        return field;
    }

    private static JPanel column() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    private static JPanel card(String title) {
        JPanel card = column();
        card.setOpaque(true);
        card.setBackground(CARD);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
            new EmptyBorder(7, 12, 7, 12)));
        card.add(label(title, TEXT, font(16, Font.BOLD)));
        card.add(Box.createVerticalStrut(8));
        card.setAlignmentX(LEFT_ALIGNMENT);
        return card;
    }

    private static JPanel bordered(java.awt.LayoutManager layout, Color color) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(color);
        panel.setBorder(BorderFactory.createLineBorder(LINE));
        return panel;
    }

    private static JPanel metric(String title, JLabel value) {
        JPanel panel = bordered(new BorderLayout(0, 1), CARD);
        JPanel content = new JPanel(new BorderLayout(0, 3));
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(8, 10, 7, 10));
        content.add(label(title, MUTED, font(12, Font.PLAIN)), BorderLayout.NORTH);
        content.add(value, BorderLayout.CENTER);
        panel.add(content);
        return panel;
    }

    private static JPanel grid(int count, JComponent... controls) {
        JPanel row = new JPanel(new GridLayout(1, count, 6, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        for (JComponent control : controls) row.add(control);
        return row;
    }

    private static JPanel field(String title, JComponent control) {
        JPanel field = new JPanel(new BorderLayout(0, 3));
        field.setOpaque(false);
        field.add(label(title, MUTED, font(12, Font.PLAIN)), BorderLayout.NORTH);
        field.add(control, BorderLayout.CENTER);
        return field;
    }

    private static JScrollPane scroll(JComponent content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(BG);
        scroll.getHorizontalScrollBar().setUI(new DarkScrollBar());
        scroll.getVerticalScrollBar().setUI(new DarkScrollBar());
        return scroll;
    }

    private static JButton button(String text, boolean primary, Runnable action) {
        JButton button = new JButton(text);
        styleButton(button, primary);
        button.addActionListener(event -> action.run());
        return button;
    }

    private static void styleButton(javax.swing.AbstractButton button, boolean primary) {
        button.setFont(font(13, primary ? Font.BOLD : Font.PLAIN));
        button.setForeground(primary ? new Color(0x16332B) : TEXT);
        button.setBackground(primary ? ACCENT : new Color(0x25383A));
        button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(primary ? ACCENT : LINE),
            new EmptyBorder(2, 8, 2, 8)));
        button.setHorizontalAlignment(SwingConstants.CENTER);
        button.setRolloverEnabled(true);
        button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        button.setUI(new javax.swing.plaf.basic.BasicToggleButtonUI() {
            @Override public void update(Graphics graphics, JComponent component) {
                Graphics2D g = (Graphics2D) graphics.create();
                boolean selected = button.isSelected();
                Color fill = button.isEnabled() ? button.getBackground() : CARD;
                if (selected) fill = new Color(0x32564E);
                if (button.isEnabled() && button.getModel().isRollover()) fill = fill.brighter();
                g.setColor(fill);
                g.fillRect(0, 0, component.getWidth(), component.getHeight());
                g.dispose();
                paint(graphics, component);
            }
            @Override protected void paintFocus(Graphics graphics, javax.swing.AbstractButton control,
                                               java.awt.Rectangle view, java.awt.Rectangle text, java.awt.Rectangle icon) {
                graphics.setColor(primary ? BG : ACCENT);
                graphics.drawRect(2, 2, control.getWidth() - 5, control.getHeight() - 5);
            }
        });
    }

    private static final class SidebarPanel extends JPanel implements Scrollable {
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int direction, int sign) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int direction, int sign) {
            return Math.max(24, visible.height - 24);
        }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private static final class DarkScrollBar extends BasicScrollBarUI {
        @Override protected void configureScrollBarColors() {
            trackColor = BG;
            thumbColor = LINE;
        }
        @Override protected JButton createIncreaseButton(int orientation) { return hiddenArrow(); }
        @Override protected JButton createDecreaseButton(int orientation) { return hiddenArrow(); }
        private JButton hiddenArrow() {
            JButton arrow = new JButton();
            arrow.setPreferredSize(new Dimension(0, 0));
            return arrow;
        }
    }

    public static void main(String[] args) {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("Для запуска «Акведука» нужна графическая среда.");
            return;
        }
        SwingUtilities.invokeLater(() -> {
            UIManager.put("Button.disabledText", MUTED);
            UIManager.put("ToggleButton.disabledText", MUTED);
            new MazeWindow().setVisible(true);
        });
    }
}
