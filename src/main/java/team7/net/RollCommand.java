package team7.net;

import team7.model.GameState;
import team7.model.Player;
import team7.service.GameService;

/** ROLL: only the current player may roll; the server rolls and moves. */
final class RollCommand implements ServerCommand {

    @Override
    public void execute(GameRoom room, ClientSession sender, String[] args) {
        Player player = sender.getPlayer();
        if (player == null) {
            sender.send(ServerMessages.error("Join before rolling."));
            return;
        }

        if (room.game().getState() != GameState.PLAYING) {
            sender.send(ServerMessages.error("The game is not running."));
            return;
        }

        if (!player.equals(room.game().getCurrentPlayer())) {
            sender.send(ServerMessages.error("It is not your turn."));
            return;
        }

        GameService.TurnResult result = room.game().playTurn();
        room.recorder().turnPlayed();

        room.broadcast(ServerMessages.turn(result));
        room.broadcast(ServerMessages.players(room.game().getPlayers()));

        if (result.gameState() == GameState.FINISHED) {
            room.finishMatch();
        }
    }
}
