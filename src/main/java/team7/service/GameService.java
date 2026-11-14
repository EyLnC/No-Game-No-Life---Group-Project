package team7.service;

import team7.model.Board;
import team7.model.GameState;
import team7.model.Player;
import team7.model.TurnEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Contains the main rules of the game.
 *
 * This class controls players, turns, dice rolls,
 * movement, snakes, ladders, and the winner.
 */
public class GameService {

    // The game supports several players, the limit can be set
    private static final int DEFAULT_MAX_PLAYERS = 4; //when no max players were passed 
    private static final int MIN_PLAYERS = 2;

    private final int maxPlayers;

    private final Board board;
    private final DiceService diceService;
    private final BoardEventService boardEventService;

    private final List<Player> players;
    private final List<Player> finishOrder;

    // Index of the player whose turn is active.
    private int currentPlayerIndex;

    // Current game status.
    private GameState state;

    /**
     * Creates a game with default objects.
     */
    public GameService() {
        this(
                new Board(),
                new DiceService(),
                new BoardEventService(),
                DEFAULT_MAX_PLAYERS);
    }

    /**
     * Creates a game using dependency injection.
     */
    public GameService(
            Board board,
            DiceService diceService,
            BoardEventService boardEventService,
            int maxPlayers) {

        if (maxPlayers < MIN_PLAYERS) {
            throw new IllegalArgumentException("Max player number should be more than min number of players");
        }
        this.maxPlayers = maxPlayers;

        this.board = board;
        this.diceService = diceService;
        this.boardEventService = boardEventService;
        this.players = new ArrayList<>();
        this.finishOrder = new ArrayList<>();

        this.currentPlayerIndex = 0;
        this.state = GameState.WAITING;

        
    }

    /**
     * Adds a player before the game starts.
     */
    public synchronized void addPlayer(Player player) {
        if (player == null) {
            throw new IllegalArgumentException(
                    "Player cannot be null.");
        }

        if (state != GameState.WAITING) {
            throw new IllegalStateException(
                    "Players cannot join after the game has started.");
        }

        if (players.size() >= maxPlayers) {
            throw new IllegalStateException(
                    "The game already has the maximum number of players.");
        }

        if(player.getColor() == null || player.getColor().isBlank()){
            throw new IllegalArgumentException("Player color cannot be empty");
        }

        // there can not players with same name and same colors
        for (Player p : players) {
            if (p.getName().equals(player.getName())) { // compare names
                throw new IllegalArgumentException("name already exists");
            }
            if (p.getColor().equalsIgnoreCase(player.getColor())) { // compare colors
                throw new IllegalArgumentException("color already used");
            }
        }

        players.add(player);
    }

    /**
     * Starts the game.
     */
    public synchronized void startGame() {
        if (state == GameState.PLAYING) {
            throw new IllegalStateException("Game is already going");
        }

        if (players.size() < MIN_PLAYERS) {
            throw new IllegalStateException(
                    "At least " + MIN_PLAYERS + " players are required.");
        }

        // Reset all players to the first square.
        for (Player player : players) {
            player.moveTo(Board.FIRST_SQUARE);
        }

        currentPlayerIndex = 0;
        finishOrder.clear();
        state = GameState.PLAYING;
    }

    /**
     * Plays one turn.
     */
    public synchronized TurnResult playTurn() {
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

        int playerIndex = currentPlayerIndex;
        String nextPlayerName;
        int finalPosition;
        TurnEvent eventType;

        /*
         * If the player goes over 100,
         * the player stays in the same position.
         */
        

        if (attemptedPosition > Board.LAST_SQUARE) {
            finalPosition = oldPosition;
            eventType = TurnEvent.OVERSHOOT;
        }

        else {
        /*
         * Check whether the player landed
         * on a snake or ladder.
         */
            BoardEventService.EventResult eventResult = 
                    boardEventService.resolve(
                        board,
                        attemptedPosition
                );
            finalPosition = eventResult.finalPosition();

            eventType = eventResult.eventType();
            currentPlayer.moveTo(finalPosition);
        }

        /*
         * If the player reaches exactly 100,
         * player is added to the ranking
         * game ends when there is only one player remains.
         */
        if (finalPosition == Board.LAST_SQUARE) {
            finishOrder.add(currentPlayer);
            moveToNextPlayer();

            if (countActivePlayers() <= 1){
                finishOrder.add(getCurrentPlayer());
                state = GameState.FINISHED;
            }
            
        } else {
            moveToNextPlayer();
        }
        if (state == GameState.FINISHED){
            nextPlayerName = null;
        }
        else{
            nextPlayerName = getCurrentPlayer().getName();
        }

        return new TurnResult(
                currentPlayer.getName(),
                playerIndex,
                diceValue,
                oldPosition,
                attemptedPosition,
                finalPosition,
                eventType,
                state, 
                nextPlayerName
        );
        
    }

    private int countActivePlayers() {
        int count = 0;
        for (Player p : players){
            if (!finishOrder.contains(p)){
                count+=1;
            }
        }
        return count;
    }

    /**
     * Switches the active player.
     */
    private void moveToNextPlayer() {
        do { // index moves until it reaches the next player who didn't finish
            currentPlayerIndex = (currentPlayerIndex + 1) % players.size();
        } while (finishOrder.contains(players.get(currentPlayerIndex)));

    }

    // cases when player leaves
    public synchronized void removePlayer(Player p) {
        int index = players.indexOf(p);
        if (index == -1) {
            throw new IllegalArgumentException("Player is not in the game");
        }

        if (state == GameState.WAITING) {
            players.remove(p);
        }

        else if (state == GameState.PLAYING) {
            if (index < currentPlayerIndex) {
                currentPlayerIndex -= 1; //to keep turn on the same player
            }

            players.remove(p);

            if (currentPlayerIndex >= players.size()) {
                currentPlayerIndex = 0;
            }

            if (finishOrder.contains(players.get(currentPlayerIndex))) {
                moveToNextPlayer();
            }

            if (countActivePlayers() <= 1) {
                finishOrder.add(getCurrentPlayer());
                state = GameState.FINISHED;
            }
        }

        else if (state == GameState.FINISHED){
            players.remove(p);
        }
    }

    public Board getBoard() {
        return board;
    }

    public synchronized GameState getState() {
        return state;
    }

    public synchronized Player getWinner() {
        return (state == GameState.FINISHED) ? finishOrder.get(0) : null;
    }

    // copy of finish order -> data changes and read by threads
    // synchronized so copy is not made during change
    public synchronized List<Player> getRanking() {
        return List.copyOf(finishOrder);
    }

    public synchronized Player getCurrentPlayer() {
        if (players.isEmpty()) {
            return null;
        }

        return players.get(currentPlayerIndex);
    }

    
    //Returns a copy of list of players, since data changes and read by other threads
    // synchronized so copy is not made during change
    public synchronized List<Player> getPlayers() {
        return List.copyOf(players);
    }

    /**
     * Stores the result of one turn.
     */
    public record TurnResult(
            String playerName,
            int playerIndex,
            int diceValue,
            int oldPosition,
            int attemptedPosition,
            int finalPosition,
            TurnEvent eventType,
            GameState gameState, 
            String nextPlayerName
        ) {
    }
}