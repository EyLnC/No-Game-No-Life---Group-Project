package team7.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

// Stores the snakes and ladders used by the game and the GUI.
public class Board {
    public static final int GRID_SIZE = 10;
    public static final int FIRST_SQUARE = 1;
    public static final int LAST_SQUARE = 100;

    private final List<Snake> snakes = new ArrayList<>();
    private final List<Ladder> ladders = new ArrayList<>();
    private final Random random = new Random();

    public Board() {
        setupDefaultEvents();
    }

    // Generate five ladders and five snakes on distinct squares.
    private void setupDefaultEvents() {
        Set<Integer> usedSquares = new HashSet<>();

        for (int i = 0; i < 5; i++) {
            int first = nextUnusedSquare(usedSquares);
            int second = nextUnusedSquare(usedSquares);
            ladders.add(new Ladder(Math.min(first, second), Math.max(first, second)));
        }

        for (int i = 0; i < 5; i++) {
            int first = nextUnusedSquare(usedSquares);
            int second = nextUnusedSquare(usedSquares);
            snakes.add(new Snake(Math.max(first, second), Math.min(first, second)));
        }
    }

    // Keep start and finish clear and prevent overlapping event endpoints.
    private int nextUnusedSquare(Set<Integer> usedSquares) {
        int square;
        do {
            square = random.nextInt(LAST_SQUARE - FIRST_SQUARE - 1) + FIRST_SQUARE + 1;
        } while (!usedSquares.add(square));
        return square;
    }

    // Return the destination if an event starts here, otherwise stay put.
    public int applyBoardEvent(int position) {
        for (Ladder ladder : ladders) {
            if (ladder.startsAt(position)) {
                return ladder.getTop();
            }
        }
        for (Snake snake : snakes) {
            if (snake.startsAt(position)) {
                return snake.getTail();
            }
        }
        return position;
    }

    public List<Snake> getSnakes() {
        return List.copyOf(snakes);
    }

    public List<Ladder> getLadders() {
        return List.copyOf(ladders);
    }
}
