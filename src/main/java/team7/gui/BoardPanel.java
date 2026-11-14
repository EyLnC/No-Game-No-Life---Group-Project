package team7.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.util.List;

import javax.swing.JPanel;

import team7.model.Board;
import team7.model.Ladder;
import team7.model.Player;
import team7.model.Snake;
import team7.service.GameService;

/**
 * Draws the 10x10 Snake and Ladder board.
 *
 * This class is responsible only for visual representation.
 * It does not move players and does not roll the dice.
 *
 * The board uses a serpentine numbering system:
 *
 * 100 99 98 ... 91
 *  81 82 83 ... 90
 *  ...
 *   1  2  3 ... 10
 */
public class BoardPanel extends JPanel {

    private static final int GRID_SIZE = Board.GRID_SIZE; //changed 10 to receive grid size from Board model so GUI and model uses same value

    private GameService gameService;

    /*
     * Four main board colors.
     * They can be changed later in one place.
     */
    private static final Color RED_CELL =
            new Color(237, 147, 136);

    private static final Color BLUE_CELL =
            new Color(184, 207, 218);

    private static final Color GREEN_CELL =
            new Color(184, 200, 138);

    private static final Color YELLOW_CELL =
            new Color(241, 217, 153);

    private static final Color CREAM_CELL =
            new Color(245, 239, 225);

    public BoardPanel(GameService gameService) {
        this.gameService = gameService;

        setPreferredSize(new Dimension(760, 760));
        setBackground(new Color(250, 248, 238));
    }

    /**
     * Allows GameFrame to replace the game after restarting.
     */
    public void setGameService(GameService gameService) {
        this.gameService = gameService;
    }

    /**
     * Swing calls this method whenever the panel must be redrawn.
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);

        Graphics2D g2 = (Graphics2D) graphics.create();

        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON
        );

        int boardSize = Math.min(
                getWidth(),
                getHeight()
        ) - 40;

        int cellSize = boardSize / GRID_SIZE;
        int actualBoardSize = cellSize * GRID_SIZE;

        int startX =
                (getWidth() - actualBoardSize) / 2;

        int startY =
                (getHeight() - actualBoardSize) / 2;

        drawCells(g2, startX, startY, cellSize);
        drawBoardEvents(g2, startX, startY, cellSize);
        drawPlayers(g2, startX, startY, cellSize);

        g2.dispose();
    }

    /**
     * Draws all 100 squares and their numbers.
     */
    private void drawCells(
            Graphics2D g2,
            int startX,
            int startY,
            int cellSize
    ) {
        for (int square = 1; square <= 100; square++) {
            Point topLeft =
                    getCellTopLeft(
                            square,
                            startX,
                            startY,
                            cellSize
                    );

            int rowFromBottom =
                    (square - 1) / GRID_SIZE;

            int columnFromLeft =
                    (square - 1) % GRID_SIZE;

            /*
             * Reverse every second row.
             * This creates the usual Snake and Ladder path.
             */
            if (rowFromBottom % 2 == 1) {
                columnFromLeft =
                        GRID_SIZE - 1 - columnFromLeft;
            }

            Color cellColor =
                    getCellColor(
                            rowFromBottom,
                            columnFromLeft
                    );

            g2.setColor(cellColor);
            g2.fillRect(
                    topLeft.x,
                    topLeft.y,
                    cellSize,
                    cellSize
            );

            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1));
            g2.drawRect(
                    topLeft.x,
                    topLeft.y,
                    cellSize,
                    cellSize
            );

            drawSquareNumber(
                    g2,
                    square,
                    topLeft,
                    cellSize
            );
        }
    }

    /**
     * Gives the board a four-color visual pattern.
     *
     * This method can be changed without touching game logic.
     */
    private Color getCellColor(
            int rowFromBottom,
            int columnFromLeft
    ) {
        int section =
                ((rowFromBottom / 3)
                + (columnFromLeft / 3)) % 4;

        return switch (section) {
            case 0 -> RED_CELL;
            case 1 -> BLUE_CELL;
            case 2 -> GREEN_CELL;
            default -> YELLOW_CELL;
        };
    }

    /**
     * Draws the square number and START/FINISH labels.
     */
    private void drawSquareNumber(
            Graphics2D g2,
            int square,
            Point topLeft,
            int cellSize
    ) {
        g2.setColor(new Color(40, 55, 55));
        g2.setFont(
                new Font("Arial", Font.BOLD, 16)
        );

        g2.drawString(
                String.valueOf(square),
                topLeft.x + 8,
                topLeft.y + 20
        );

        g2.setFont(
                new Font("Arial", Font.BOLD, 10)
        );

        if (square == Board.FIRST_SQUARE) {
            g2.drawString(
                    "START",
                    topLeft.x + 8,
                    topLeft.y + cellSize - 10
            );
        }

        if (square == Board.LAST_SQUARE) {
            g2.drawString(
                    "FINISH",
                    topLeft.x + 8,
                    topLeft.y + cellSize - 10
            );
        }
    }

    /**
     * Draws ladders and snakes over the board.
     */
    private void drawBoardEvents(
            Graphics2D g2,
            int startX,
            int startY,
            int cellSize
    ) {
        Board board = gameService.getBoard();

        /*
         * Ladders are drawn with a brown line.
         */
        for (Ladder ladder : board.getLadders()) {
            drawEventLine(
                    g2,
                    ladder.getBottom(),
                    ladder.getTop(),
                    startX,
                    startY,
                    cellSize,
                    new Color(145, 100, 55),
                    8
            );
        }

        /*
         * Snakes are drawn with a red line.
         */
        for (Snake snake : board.getSnakes()) {
            drawEventLine(
                    g2,
                    snake.getHead(),
                    snake.getTail(),
                    startX,
                    startY,
                    cellSize,
                    new Color(180, 70, 80),
                    12
            );
        }
    }

    /**
     * Draws a simple line connecting two board squares.
     */
    private void drawEventLine(
            Graphics2D g2,
            int fromSquare,
            int toSquare,
            int startX,
            int startY,
            int cellSize,
            Color color,
            int lineWidth
    ) {
        Point from =
                getCellCenter(
                        fromSquare,
                        startX,
                        startY,
                        cellSize
                );

        Point to =
                getCellCenter(
                        toSquare,
                        startX,
                        startY,
                        cellSize
                );

        g2.setColor(color);
        g2.setStroke(
                new BasicStroke(
                        lineWidth,
                        BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND
                )
        );

        g2.drawLine(
                from.x,
                from.y,
                to.x,
                to.y
        );
    }

    /**
     * Draws all players on their current squares.
     */
    private void drawPlayers(
            Graphics2D g2,
            int startX,
            int startY,
            int cellSize
    ) {
        List<Player> players =
                gameService.getPlayers();

        for (int index = 0; index < players.size(); index++) {
            Player player = players.get(index);

            Point center =
                    getCellCenter(
                            player.getPosition(),
                            startX,
                            startY,
                            cellSize
                    );

            /*
             * If players are on the same square,
             * move their tokens slightly apart.
             */
            int offsetX = (index % 2) * 20 - 10;
            int offsetY = (index / 2) * 20 - 10;

            int tokenSize = 28;

            int tokenX =
                    center.x - tokenSize / 2 + offsetX;

            int tokenY =
                    center.y - tokenSize / 2 + offsetY;

            g2.setColor(
                    getPlayerColor(player.getColor())
            );

            g2.fillOval(
                    tokenX,
                    tokenY,
                    tokenSize,
                    tokenSize
            );

            g2.setColor(Color.DARK_GRAY);
            g2.setStroke(new BasicStroke(2));

            g2.drawOval(
                    tokenX,
                    tokenY,
                    tokenSize,
                    tokenSize
            );

            g2.setColor(Color.WHITE);
            g2.setFont(
                    new Font("Arial", Font.BOLD, 12)
            );

            String firstLetter =
                    player.getName()
                            .substring(0, 1)
                            .toUpperCase();

            g2.drawString(
                    firstLetter,
                    tokenX + 9,
                    tokenY + 19
            );
        }
    }

    /**
     * Converts a player's color name into a real Color object.
     */
    private Color getPlayerColor(String color) {
        if (color == null) {
            return Color.GRAY;
        }

        return switch (color.toLowerCase()) {
            case "red" -> new Color(220, 75, 75);
            case "blue" -> new Color(75, 145, 220);
            case "green" -> new Color(75, 170, 110);
            case "yellow" -> new Color(230, 180, 55);
            default -> Color.GRAY;
        };
    }

    /**
     * Returns the top-left coordinate of a board square.
     */
    private Point getCellTopLeft(
            int square,
            int startX,
            int startY,
            int cellSize
    ) {
        int rowFromBottom =
                (square - 1) / GRID_SIZE;

        int column =
                (square - 1) % GRID_SIZE;

        if (rowFromBottom % 2 == 1) {
            column =
                    GRID_SIZE - 1 - column;
        }

        int rowFromTop =
                GRID_SIZE - 1 - rowFromBottom;

        int x =
                startX + column * cellSize;

        int y =
                startY + rowFromTop * cellSize;

        return new Point(x, y);
    }

    /**
     * Returns the center coordinate of a board square.
     */
    private Point getCellCenter(
            int square,
            int startX,
            int startY,
            int cellSize
    ) {
        Point topLeft =
                getCellTopLeft(
                        square,
                        startX,
                        startY,
                        cellSize
                );

        return new Point(
                topLeft.x + cellSize / 2,
                topLeft.y + cellSize / 2
        );
    }
}