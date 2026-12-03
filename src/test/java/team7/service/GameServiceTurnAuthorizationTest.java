package team7.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import team7.model.Board;
import team7.model.GameState;
import team7.model.Player;

class GameServiceTurnAuthorizationTest {

    @Test
    void onlyTheCurrentPlayerCanPlayATurn() {
        GameService game = new GameService(
                new Board(),
                new DiceService(),
                new BoardEventService(),
                4);
        Player ana = new Player("Ana", "blue");
        Player bo = new Player("Bo", "red");

        game.addPlayer(ana);
        game.addPlayer(bo);
        game.startGame();

        assertEquals(GameState.PLAYING, game.getState());
        assertEquals(ana, game.getCurrentPlayer());

        assertThrows(IllegalStateException.class, () -> game.playTurn(bo));

        // A rejected request must not advance the game.
        assertEquals(ana, game.getCurrentPlayer());
        assertEquals(Board.FIRST_SQUARE, ana.getPosition());

        game.playTurn(ana);

        assertEquals(bo, game.getCurrentPlayer());
    }
}
