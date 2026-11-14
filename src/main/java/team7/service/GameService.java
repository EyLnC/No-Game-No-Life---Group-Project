package team7.service;

import team7.model.Board;
import team7.model.GameState;
import team7.model.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Contains the main rules of the game.
 *
 * This class controls players, turns, dice rolls,
 * movement, snakes, ladders, and the winner.
 */
public class GameService {

    // The game supports from 2 to 4 players.
    private static final int MAX_PLAYERS = 4;
    private static final int MIN_PLAYERS = 2;

    private final Board board;
    private final DiceService diceService;
    private final BoardEventService boardEventService;

    private final List<Player> players;

    // Index of the player whose turn is active.
    private int currentPlayerIndex;

    // Current game status.
    private GameState state;

    // The winner is null until the game is finished.
    private Player winner;

    /**
     * Creates a game with default objects.
     */
    public GameService() {
        this(
                new Board(),
                new DiceService(),
                new BoardEventService()
        );
    }

    /**
     * Creates a game using dependency injection.
     */
    public GameService(
            Board board,
            DiceService diceService,
            BoardEventService boardEventService
    ) {
        this.board = board;
        this.diceService = diceService;
        this.boardEventService = boardEventService;
        this.players = new ArrayList<>();

        this.currentPlayerIndex = 0;
        this.state = GameState.WAITING;
        this.winner = null;
    }

    /**
     * Adds a player before the game starts.
     */
    public void addPlayer(Player player) {
        if (state != GameState.WAITING) {
            throw new IllegalStateException(
                    "Players cannot join after the game has started."
            );
        }

        if (players.size() >= MAX_PLAYERS) {
            throw new IllegalStateException(
                    "The game already has the maximum number of players."
            );
        }

        if (player == null) {
            throw new IllegalArgumentException(
                    "Player cannot be null."
            );
        }

        players.add(player);
    }

    /**
     * Starts the game.
     */
    public void startGame() {
        if (players.size() < MIN_PLAYERS) {
            throw new IllegalStateException(
                    "At least two players are required."
            );
        }

        // Reset all players to the first square.
        for (Player player : players) {
            player.moveTo(Board.FIRST_SQUARE);
        }

        currentPlayerIndex = 0;
        winner = null;
        state = GameState.PLAYING;
    }

    /**
     * Plays one turn.
     */
    public TurnResult playTurn() {
        if (state != GameState.PLAYING) {
            throw new IllegalStateException(
                    "The game is not currently playing."
            );
        }

        Player currentPlayer =
                players.get(currentPlayerIndex);

        int oldPosition =
                currentPlayer.getPosition();

        int diceValue =
                diceService.roll();

        int attemptedPosition =
                oldPosition + diceValue;

        /*
         * If the player goes over 100,
         * the player stays in the same position.
         */
        if (attemptedPosition > Board.LAST_SQUARE) {
            moveToNextPlayer();

            return new TurnResult(
                    currentPlayer.getName(),
                    diceValue,
                    oldPosition,
                    attemptedPosition,
                    oldPosition,
                    "OVERSHOOT",
                    state
            );
        }

        /*
         * Check whether the player landed
         * on a snake or ladder.
         */
        BoardEventService.EventResult eventResult =
                boardEventService.resolve(
                        board,
                        attemptedPosition
                );

        int finalPosition =
                eventResult.finalPosition();

        // Update the player's position.
        currentPlayer.moveTo(finalPosition);

        /*
         * If the player reaches exactly 100,
         * the game is finished.
         */
        if (finalPosition == Board.LAST_SQUARE) {
            winner = currentPlayer;
            state = GameState.FINISHED;
        } else {
            moveToNextPlayer();
        }

        return new TurnResult(
                currentPlayer.getName(),
                diceValue,
                oldPosition,
                attemptedPosition,
                finalPosition,
                eventResult.eventType(),
                state
        );
    }

    /**
     * Switches the active player.
     */
    private void moveToNextPlayer() {
        currentPlayerIndex =
                (currentPlayerIndex + 1) % players.size();
    }

    public Board getBoard() {
        return board;
    }

    public GameState getState() {
        return state;
    }

    public Player getWinner() {
        return winner;
    }

    public Player getCurrentPlayer() {
        if (players.isEmpty()) {
            return null;
        }

        return players.get(currentPlayerIndex);
    }

    /**
     * Returns a read-only list of players.
     */
    public List<Player> getPlayers() {
        return Collections.unmodifiableList(players);
    }

    /**
     * Stores the result of one turn.
     */
    public record TurnResult(
            String playerName,
            int diceValue,
            int oldPosition,
            int attemptedPosition,
            int finalPosition,
            String eventType,
            GameState gameState
    ) {
    }
}