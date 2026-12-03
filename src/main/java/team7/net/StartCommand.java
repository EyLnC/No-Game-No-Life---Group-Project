package team7.net;

import team7.model.Player;

// START: the host starts the match or a rematch
final class StartCommand implements ServerCommand {

    @Override
    public void execute(GameRoom room, ClientSession sender, String[] args) {
        Player player = sender.getPlayer();
        if (player == null) {
            sender.send(ServerMessages.error("Join before starting."));
            return;
        }

        if (!player.equals(room.game().getPlayers().get(0))) {
            sender.send(ServerMessages.error("Only the host can start the match."));
            return;
        }

        try {
            // GameService checks the minimum player count and refuses a start while already playing
            room.game().startGame();
        } catch (RuntimeException e) {
            sender.send(ServerMessages.error(e.getMessage()));
            return;
        }

        room.recorder().matchStarted();

        room.broadcast(ServerMessages.players(room.game().getPlayers()));
        room.broadcast(ServerMessages.board(room.game().getBoard())); //new board
        room.broadcast(ServerMessages.begin(room.game().getCurrentPlayer().getName()));
    }
}
