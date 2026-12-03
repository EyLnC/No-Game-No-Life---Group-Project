package team7.net;

import team7.model.GameState;
import team7.model.Player;
import team7.service.GameService;

//ROLL: only the current player may roll, the server rolls and moves
final class RollCommand implements ServerCommand {

    @Override
    public void execute(GameRoom room, ClientSession sender, String[] args) {
        Player player = sender.getPlayer();
        if (player == null) {
            sender.send(ServerMessages.error("Join before rolling."));
            return;
        }

        GameService.TurnResult result;
        try {
            // GameService performs the state and turn-owner checks atomically.
            result = room.game().playTurn(player);
        } catch (IllegalStateException e) {
            sender.send(ServerMessages.error(e.getMessage()));
            return;
        }
        room.recorder().turnPlayed();

        room.broadcast(ServerMessages.turn(result));
        room.broadcast(ServerMessages.players(room.game().getPlayers()));

        if (result.gameState() == GameState.FINISHED) {
            room.finishMatch();
        }
    }
}
