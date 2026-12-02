package ru.aqueduct;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.BitSet;
import java.util.function.IntConsumer;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.Scrollable;

final class MazeCanvas extends JPanel implements Scrollable {
    static final Color GROUND = new Color(0x102126);
    static final Color WATER = new Color(0x78E5DB);
    static final Color POWER = new Color(0xEEAB85);
    static final Color CHEESE = new Color(0xF5CD78);
    static final Color MOUSE = new Color(0xE2F3EC);
    static final Color TRAIL = new Color(0x75A79C);
    private static final Color GRID = new Color(0x355054);
    private static final Color WALL = new Color(0x30474A);
    private static final int MARGIN = 34;

    private Maze maze;
    private MazeRun run;
    private final BitSet trail = new BitSet();
    private double zoom = 1;
    private int hover = -1;

    MazeCanvas(IntConsumer paintCell) {
        setBackground(GROUND);
        setName("Поле лабиринта");
        getAccessibleContext().setAccessibleName("Поле лабиринта");
        setFocusable(false);
        MouseAdapter brush = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent event) {
                if (event.getButton() == MouseEvent.BUTTON1) paintAt(event.getPoint());
            }
            @Override public void mouseDragged(MouseEvent event) {
                if ((event.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) != 0) paintAt(event.getPoint());
                mouseMoved(event);
            }
            @Override public void mouseMoved(MouseEvent event) {
                int cell = cellAt(event.getPoint());
                if (hover != cell) {
                    hover = cell;
                    repaint();
                }
            }
            @Override public void mouseExited(MouseEvent event) {
                hover = -1;
                repaint();
            }
            private void paintAt(Point point) {
                int cell = cellAt(point);
                if (cell >= 0) paintCell.accept(cell);
            }
        };
        addMouseListener(brush);
        addMouseMotionListener(brush);
    }

    void reset(Maze maze, MazeRun run) {
        this.maze = maze;
        this.run = run;
        trail.clear();
        revalidate();
        repaint();
    }

    void showStep(MazeRun.Step step) {
        if (step.from() != step.to()) trail.set(step.from());
        revealPosition();
        repaint();
    }

    void revealPosition() {
        int size = cellSize();
        Point origin = boardOrigin(size);
        int cell = run.cell();
        scrollRectToVisible(new Rectangle(origin.x + (cell % maze.columns) * size,
            origin.y + (cell / maze.columns) * size, size, size));
    }

    void setZoom(double value) {
        zoom = value;
        revalidate();
        repaint();
    }

    private int cellSize() {
        Dimension extent = getParent() instanceof JViewport viewport
            ? viewport.getExtentSize() : new Dimension(760, 440);
        int fit = Math.min((extent.width - 2 * MARGIN) / maze.columns,
                           (extent.height - 2 * MARGIN) / maze.rows);
        return (int) Math.round(Math.clamp(fit, 16, 68) * zoom);
    }

    private Point boardOrigin(int size) {
        return new Point(Math.max(MARGIN, (getWidth() - maze.columns * size) / 2),
                         Math.max(MARGIN, (getHeight() - maze.rows * size) / 2));
    }

    private int cellAt(Point point) {
        if (maze == null) return -1;
        int size = cellSize();
        Point origin = boardOrigin(size);
        int column = Math.floorDiv(point.x - origin.x, size);
        int row = Math.floorDiv(point.y - origin.y, size);
        return row < 0 || column < 0 || row >= maze.rows || column >= maze.columns
            ? -1 : row * maze.columns + column;
    }

    @Override public Dimension getPreferredSize() {
        if (maze == null) return new Dimension(760, 440);
        int size = cellSize();
        return new Dimension(maze.columns * size + 2 * MARGIN, maze.rows * size + 2 * MARGIN);
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle visible, int direction, int sign) {
        return maze == null ? 16 : cellSize();
    }
    @Override public int getScrollableBlockIncrement(Rectangle visible, int direction, int sign) {
        return (int) ((direction == javax.swing.SwingConstants.HORIZONTAL ? visible.width : visible.height) * 0.9);
    }
    @Override public boolean getScrollableTracksViewportWidth() {
        return getParent() instanceof JViewport viewport && getPreferredSize().width <= viewport.getWidth();
    }
    @Override public boolean getScrollableTracksViewportHeight() {
        return getParent() instanceof JViewport viewport && getPreferredSize().height <= viewport.getHeight();
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (maze == null) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int size = cellSize();
        Point origin = boardOrigin(size);
        Rectangle clip = g.getClipBounds();

        g.setColor(GRID);
        g.drawRect(origin.x - 6, origin.y - 6, maze.columns * size + 12, maze.rows * size + 12);
        g.setColor(new Color(0x7C9B96));
        g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 10));
        int firstCol = Math.max(0, Math.floorDiv(clip.x - origin.x, size));
        int lastCol = Math.min(maze.columns - 1, (clip.x + clip.width - origin.x) / size);
        int firstRow = Math.max(0, Math.floorDiv(clip.y - origin.y, size));
        int lastRow = Math.min(maze.rows - 1, (clip.y + clip.height - origin.y) / size);
        int tick = size < 24 ? 5 : size < 34 ? 2 : 1;
        for (int column = firstCol; column <= lastCol; column++) {
            if (column % tick != 0) continue;
            String label = Integer.toString(column + 1);
            int x = origin.x + column * size + (size - g.getFontMetrics().stringWidth(label)) / 2;
            g.drawString(label, x, origin.y - 13);
        }
        for (int row = firstRow; row <= lastRow; row++) {
            if (row % tick == 0) {
                String label = Integer.toString(row + 1);
                g.drawString(label, origin.x - 13 - g.getFontMetrics().stringWidth(label),
                    origin.y + row * size + size / 2 + 4);
            }
            for (int column = firstCol; column <= lastCol; column++) {
                int index = row * maze.columns + column;
                paintTile(g, origin.x + column * size, origin.y + row * size, size, index);
            }
        }
        g.dispose();
    }

    private void paintTile(Graphics2D g, int x, int y, int size, int index) {
        Tile tile = maze.tile(index);
        Color fill = new Color(0x192F34);
        if (tile == Tile.WALL) fill = WALL;
        else if (index == maze.goal()) fill = new Color(0x4C3D29);
        else if (index == maze.start()) fill = new Color(0x27483E);
        else if (tile == Tile.WATER && !run.consumed(index)) fill = new Color(0x1B3B40);
        else if (tile == Tile.SHOCK) fill = new Color(0x463331);
        g.setColor(fill);
        g.fillRect(x, y, size, size);
        g.setColor(GRID);
        g.drawRect(x, y, size, size);

        Graphics2D cell = (Graphics2D) g.create(x + 1, y + 1, size - 1, size - 1);
        cell.scale((size - 1) / 40.0, (size - 1) / 40.0);
        if (tile == Tile.WALL) {
            cell.setColor(new Color(0x425A5B));
            for (int line = -40; line < 40; line += 8) cell.drawLine(line, 40, line + 40, 0);
        } else {
            if (tile == Tile.WATER && !run.consumed(index)) drawWater(cell);
            if (tile == Tile.SHOCK) drawShock(cell);
            if (index == maze.goal()) drawCheese(cell);
            if (index == maze.start()) {
                cell.setColor(TRAIL);
                cell.drawOval(9, 9, 22, 22);
                if (index != run.cell()) cell.fillOval(18, 18, 4, 4);
            } else if (trail.get(index) && tile != Tile.SHOCK && index != maze.goal()) {
                cell.setColor(TRAIL);
                cell.fillOval(17, 17, 6, 6);
            }
            if (index == run.cell()) drawMouse(cell);
        }
        if (index == hover) {
            cell.setColor(WATER);
            cell.setStroke(new BasicStroke(1.3f));
            cell.draw(new RoundRectangle2D.Double(2, 2, 35, 35, 5, 5));
        }
        cell.dispose();
    }

    private void drawWater(Graphics2D g) {
        Path2D drop = new Path2D.Double();
        drop.moveTo(20, 10);
        drop.curveTo(16, 16, 13, 20, 13, 24);
        drop.curveTo(13, 33, 27, 33, 27, 24);
        drop.curveTo(27, 20, 24, 16, 20, 10);
        g.setColor(WATER);
        g.fill(drop);
        g.setColor(GROUND);
        g.drawArc(16, 21, 7, 7, 180, 95);
    }

    private void drawShock(Graphics2D g) {
        g.setColor(POWER);
        g.fillPolygon(new int[]{21, 12, 19, 17, 29, 22, 24},
                      new int[]{8, 23, 23, 33, 18, 18, 8}, 7);
    }

    private void drawCheese(Graphics2D g) {
        g.setColor(CHEESE);
        g.fillPolygon(new int[]{8, 24, 32, 32, 8}, new int[]{18, 10, 19, 29, 29}, 5);
        g.setColor(new Color(0x896237));
        g.fillOval(13, 21, 4, 4);
        g.fillOval(23, 23, 5, 4);
        g.fillOval(22, 15, 3, 3);
    }

    private void drawMouse(Graphics2D g) {
        g.setColor(new Color(0x22423C));
        g.fillOval(5, 5, 30, 30);
        g.setColor(MOUSE);
        g.setStroke(new BasicStroke(1.25f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new RoundRectangle2D.Double(5, 5, 30, 30, 14, 14));
        g.fill(new Ellipse2D.Double(11, 16, 14, 11));
        g.fill(new Ellipse2D.Double(20, 16, 9, 8));
        g.fill(new Ellipse2D.Double(20, 12, 6, 6));
        g.drawArc(8, 21, 9, 8, 86, 157);
        g.setColor(GROUND);
        g.fillOval(25, 18, 2, 2);
    }
}
