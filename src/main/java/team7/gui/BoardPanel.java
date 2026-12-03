package team7.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.JPanel;

import team7.model.Board;
import team7.model.Ladder;
import team7.model.Player;
import team7.model.Snake;
import team7.model.PawnColor;

//if colors changed, change needs PAWN_SCREEN_COLORS

// Draws the board using data supplied by GameFrame.
// This class does not roll dice or calculate player movement.
public class BoardPanel extends JPanel {

        private List<Ladder> ladders = List.of();
        private List<Snake> snakes = List.of();
        private List<Player> players = List.of();

        private Player activePlayer;

        // In network mode, this identifies the person using this window.
        private String ownName;

        private static final Color INK = new Color(48, 65, 54);

        private static final Color CREAM = new Color(249, 246, 234);

        private static final Color RED_RING = new Color(161, 47, 62);

        private static final Color[] TILES = {
                        new Color(189, 204, 168),
                        CREAM,
                        new Color(231, 158, 147),
                        new Color(179, 205, 215)
        };

        private static final Color[] SNAKES = {
                        new Color(103, 164, 91),
                        new Color(106, 181, 199),
                        new Color(214, 181, 74),
                        new Color(166, 129, 172),
                        new Color(207, 126, 126)
        };

        public BoardPanel() {
                setPreferredSize(new Dimension(700, 700));
                setBackground(CREAM);

                setToolTipText(
                                "Only landing on a snake's head or a ladder's base activates it.");
        }

        // Called after WELCOME tells the window our accepted name.
        public void setOwnName(String name) {
                ownName = name;
                repaint();
        }

        // The server supplies the actual board layout.
        public void setBoardEvents(
                        List<Ladder> ladders,
                        List<Snake> snakes) {

                this.ladders = List.copyOf(ladders);
                this.snakes = List.copyOf(snakes);

                repaint();
        }

        // Update player positions and the active turn.
        // Network mode marks our own pawn.
        // Local shared-screen mode marks the active player's pawn.
        public void setPlayers(
                        List<Player> players,
                        Player activePlayer) {

                this.players = List.copyOf(players);
                this.activePlayer = activePlayer;

                repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);

                Graphics2D g = (Graphics2D) graphics.create();

                g.setRenderingHint(
                                RenderingHints.KEY_ANTIALIASING,
                                RenderingHints.VALUE_ANTIALIAS_ON);

                int size = Math.min(getWidth(), getHeight()) - 36;

                if (size < Board.GRID_SIZE) {
                        g.dispose();
                        return;
                }

                // Everything is drawn in a 1000 × 1000 coordinate area.
                // Scaling makes the board fit the available window space.
                g.translate(
                                (getWidth() - size) / 2.0,
                                (getHeight() - size) / 2.0);

                g.scale(
                                size / 1000.0,
                                size / 1000.0);

                // Board shadow.
                g.setColor(new Color(177, 157, 119));

                g.fillRoundRect(
                                -17, -13,
                                1034, 1034,
                                20, 20);

                // Pink outer frame.
                g.setColor(new Color(211, 182, 199));

                g.fillRoundRect(
                                -16, -19,
                                1032, 1032,
                                20, 20);

                // Thin cream border.
                g.setColor(new Color(249, 229, 166));
                g.setStroke(new BasicStroke(3));

                g.drawRoundRect(
                                -9, -12,
                                1018, 1018,
                                15, 15);

                // Draw tokens last so snakes and ladders cannot cover them.
                drawCells(g);
                drawBoardEvents(g);
                drawPlayers(g);

                g.dispose();
        }

        private void drawCells(Graphics2D g) {
                for (int square = Board.FIRST_SQUARE; square <= Board.LAST_SQUARE; square++) {

                        Point p = topLeft(square);

                        int row = p.y / 100;
                        int column = p.x / 100;

                        g.setColor(
                                        TILES[(row + column) % TILES.length]);

                        g.fillRect(
                                        p.x, p.y,
                                        100, 100);

                        // Subtle grid lines.
                        g.setColor(
                                        new Color(255, 252, 241, 170));

                        g.setStroke(new BasicStroke(1));

                        g.drawRect(
                                        p.x, p.y,
                                        100, 100);

                        // Direction arrows follow the zigzag numbering.
                        g.setColor(
                                        new Color(65, 83, 61, 80));

                        g.setFont(
                                        new Font("SansSerif", Font.PLAIN, 20));

                        String arrow = ((square - 1) / Board.GRID_SIZE) % 2 == 0
                                        ? "→"
                                        : "←";

                        g.drawString(
                                        arrow,
                                        p.x + 73,
                                        p.y + 87);

                        // Square number.
                        g.setColor(INK);

                        g.setFont(
                                        new Font("SansSerif", Font.BOLD, 16));

                        g.drawString(
                                        String.valueOf(square),
                                        p.x + 9,
                                        p.y + 21);

                        if (square == Board.FIRST_SQUARE
                                        || square == Board.LAST_SQUARE) {

                                g.setStroke(new BasicStroke(2));

                                g.drawRect(
                                                p.x + 4,
                                                p.y + 4,
                                                92,
                                                92);

                                g.setFont(
                                                new Font("SansSerif", Font.BOLD, 10));

                                String label = square == Board.FIRST_SQUARE
                                                ? "START"
                                                : "FINISH";

                                g.drawString(
                                                label,
                                                p.x + 11,
                                                p.y + 86);
                        }
                }
        }

        private void drawBoardEvents(Graphics2D g) {
                for (Ladder ladder : ladders) {
                        Point from = center(ladder.getBottom());

                        Point to = center(ladder.getTop());

                        double dx = to.x - from.x;
                        double dy = to.y - from.y;

                        double length = Math.hypot(dx, dy);

                        Graphics2D ladderGraphics = (Graphics2D) g.create();

                        // Rotate the drawing so the ladder joins its two squares.
                        ladderGraphics.translate(from.x, from.y);

                        ladderGraphics.rotate(
                                        Math.atan2(dy, dx));

                        Path2D rails = new Path2D.Double();

                        rails.moveTo(0, -12);
                        rails.lineTo(length, -12);

                        rails.moveTo(0, 12);
                        rails.lineTo(length, 12);

                        // Ladder rungs.
                        for (double x = 10; x < length; x += 28) {

                                rails.moveTo(x, -12);
                                rails.lineTo(x, 12);
                        }

                        // Dark outline.
                        ladderGraphics.setStroke(
                                        new BasicStroke(
                                                        8,
                                                        BasicStroke.CAP_ROUND,
                                                        BasicStroke.JOIN_ROUND));

                        ladderGraphics.setColor(
                                        new Color(119, 92, 63));

                        ladderGraphics.draw(rails);

                        // Wooden inner color.
                        ladderGraphics.setStroke(
                                        new BasicStroke(
                                                        4,
                                                        BasicStroke.CAP_ROUND,
                                                        BasicStroke.JOIN_ROUND));

                        ladderGraphics.setColor(
                                        new Color(196, 166, 115));

                        ladderGraphics.draw(rails);

                        ladderGraphics.dispose();
                }

                int index = 0;

                for (Snake snake : snakes) {
                        drawSnake(
                                        g,
                                        center(snake.getHead()),
                                        center(snake.getTail()),
                                        SNAKES[index % SNAKES.length]);

                        index++;
                }
        }

        private void drawSnake(
                        Graphics2D g,
                        Point head,
                        Point tail,
                        Color color) {

                Graphics2D snake = (Graphics2D) g.create();

                snake.translate(head.x, head.y);

                double length = head.distance(tail);

                snake.rotate(
                                Math.atan2(
                                                tail.y - head.y,
                                                tail.x - head.x));

                double bend = Math.min(60, length * 0.24);

                Path2D body = new Path2D.Double();

                body.moveTo(0, 0);

                body.curveTo(
                                length * 0.2, bend,
                                length * 0.3, bend,
                                length * 0.5, 0);

                body.curveTo(
                                length * 0.7, -bend,
                                length * 0.8, -bend,
                                length, 0);

                // Body outline.
                snake.setColor(color.darker());

                snake.setStroke(
                                new BasicStroke(
                                                23,
                                                BasicStroke.CAP_ROUND,
                                                BasicStroke.JOIN_ROUND));

                snake.draw(body);

                // Body fill.
                snake.setColor(color);

                snake.setStroke(
                                new BasicStroke(
                                                20,
                                                BasicStroke.CAP_ROUND,
                                                BasicStroke.JOIN_ROUND));

                snake.draw(body);

                // Stripes.
                snake.setColor(
                                new Color(255, 255, 235, 135));

                snake.setStroke(
                                new BasicStroke(
                                                18,
                                                BasicStroke.CAP_BUTT,
                                                BasicStroke.JOIN_ROUND,
                                                10,
                                                new float[] { 5, 19 },
                                                0));

                snake.draw(body);

                // Head is placed on the square that triggers the snake.
                snake.setColor(color);
                snake.fillOval(-19, -16, 38, 32);

                // Eyes.
                snake.setColor(CREAM);
                snake.fillOval(-13, -11, 11, 12);
                snake.fillOval(1, -11, 11, 12);

                snake.setColor(INK);
                snake.fillOval(-10, -8, 5, 6);
                snake.fillOval(4, -8, 5, 6);

                // Forked tongue.
                snake.setColor(
                                new Color(183, 80, 86));

                snake.setStroke(new BasicStroke(2));

                snake.drawLine(-17, 3, -29, 4);
                snake.drawLine(-29, 4, -34, 0);
                snake.drawLine(-29, 4, -34, 8);

                snake.dispose();
        }

        private void drawPlayers(Graphics2D g) {
                for (Player player : players) {
                        int count = 0;
                        int slot = 0;

                        // Find how many players are sharing this square.
                        for (Player other : players) {
                                if (other.getPosition() == player.getPosition()) {

                                        if (other == player) {
                                                slot = count;
                                        }

                                        count++;
                                }
                        }

                        Point p = center(player.getPosition());

                        int x = p.x;
                        int y = p.y + 5;

                        int size = count > 1 ? 37 : 52;

                        // Place up to four players separately inside one square.
                        if (count > 1) {
                                x += slot % 2 == 0 ? -22 : 22;
                                y += slot / 2 == 0 ? -17 : 21;
                        }

                        boolean mine = player.getName().equals(ownName);

                        // Without a network identity, highlight the current local turn.
                        boolean highlighted = ownName == null
                                        ? player == activePlayer
                                        : mine;

                        if (highlighted) {
                                g.setColor(CREAM);

                                g.fillOval(
                                                x - size / 2 - 7,
                                                y - size / 2 - 7,
                                                size + 14,
                                                size + 14);

                                g.setColor(RED_RING);
                                g.setStroke(new BasicStroke(6));

                                g.drawOval(
                                                x - size / 2 - 6,
                                                y - size / 2 - 6,
                                                size + 12,
                                                size + 12);
                        }

                        drawPawn(
                                        g,
                                        x,
                                        y,
                                        size,
                                        playerColor(player.getColor()));

                        g.setFont(
                                        new Font(
                                                        "SansSerif",
                                                        Font.BOLD,
                                                        mine ? 16 : 12));

                        String tag = mine
                                        ? "YOU"
                                        : "P" + (players.indexOf(player) + 1);

                        // White badge makes our label easier to see.
                        if (mine) {
                                int width = g.getFontMetrics()
                                                .stringWidth(tag) + 12;

                                g.setColor(Color.WHITE);

                                g.fillRoundRect(
                                                x - width / 2,
                                                y + size / 2 - 1,
                                                width,
                                                21,
                                                9,
                                                9);
                        }

                        g.setColor(
                                        mine ? RED_RING : INK);

                        g.drawString(
                                        tag,
                                        x - g.getFontMetrics()
                                                        .stringWidth(tag) / 2,
                                        y + size / 2 + 13);
                }
        }

        // the only place where pawn colours become screen colours
        private static final Map<PawnColor, Color> PAWN_SCREEN_COLORS = new EnumMap<>(Map.of(
                        PawnColor.RED, new Color(194, 75, 83),
                        PawnColor.BLUE, new Color(83, 139, 186),
                        PawnColor.GREEN, new Color(99, 151, 112),
                        PawnColor.YELLOW, new Color(197, 157, 57)));

        // Shared with the player sidebar and setup screen.
        static Color playerColor(String color) {
                return PawnColor.fromId(color)
                                .map(pawn -> PAWN_SCREEN_COLORS.getOrDefault(pawn, Color.GRAY))
                                .orElse(Color.GRAY);
        }

        static void drawPawn(
                        Graphics2D g,
                        int x,
                        int y,
                        int size,
                        Color color) {

                Graphics2D pawn = (Graphics2D) g.create();

                pawn.translate(
                                x - size / 2.0,
                                y - size / 2.0);

                pawn.scale(
                                size / 50.0,
                                size / 50.0);

                // Shadow beneath the pawn.
                pawn.setColor(
                                new Color(37, 49, 39, 40));

                pawn.fillOval(4, 43, 43, 7);

                Path2D figure = new Path2D.Double();

                figure.moveTo(19, 19);
                figure.curveTo(7, 22, 0, 32, 6, 35);
                figure.lineTo(16, 29);
                figure.lineTo(11, 44);
                figure.quadTo(13, 51, 19, 46);
                figure.lineTo(25, 35);
                figure.lineTo(32, 47);
                figure.quadTo(38, 51, 40, 44);
                figure.lineTo(34, 29);
                figure.lineTo(44, 35);
                figure.quadTo(52, 31, 32, 19);
                figure.closePath();

                pawn.setColor(color.darker());
                pawn.setStroke(new BasicStroke(2));
                pawn.draw(figure);

                pawn.setColor(color);
                pawn.fill(figure);

                // Head.
                pawn.fillOval(15, 1, 21, 22);

                pawn.setColor(color.darker());
                pawn.drawOval(15, 1, 21, 22);

                // Small highlight.
                pawn.setColor(
                                new Color(255, 255, 255, 95));

                pawn.drawArc(
                                18, 4,
                                13, 14,
                                70, 95);

                pawn.dispose();
        }

        // Convert a square number to its top-left board coordinate.
        private Point topLeft(int square) {
                int row = (square - 1) / Board.GRID_SIZE;

                int column = (square - 1) % Board.GRID_SIZE;

                if (row % 2 == 1) {
                        column = Board.GRID_SIZE - 1 - column;
                }

                return new Point(
                                column * 100,
                                (Board.GRID_SIZE - 1 - row) * 100);
        }

        private Point center(int square) {
                Point p = topLeft(square);

                return new Point(
                                p.x + 50,
                                p.y + 50);
        }
}
