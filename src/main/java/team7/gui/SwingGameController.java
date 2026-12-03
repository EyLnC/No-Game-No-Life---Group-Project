package team7.gui;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.Timer;

import team7.model.Board;
import team7.model.GameState;
import team7.model.Player;
import team7.model.TurnEvent;
import team7.net.GameClient;
import team7.net.Protocol;
import team7.service.GameService;
import team7.model.PawnColor;

/**
 * Handles GUI actions and received events.
 * GameService remains responsible for game rules.
 */
final class SwingGameController {

    private final GameFrame frame;
    private final GameView view;
    private final GameService localGame;
    private final Timer returnTimer;

    private GameClient client;

    private List<Player> players = new ArrayList<>();
    private List<String> ranking = new ArrayList<>();

    private final List<String> finishers = new ArrayList<>();

    private GameState state = GameState.WAITING;

    private String ownName;
    private String currentName;

    private Runnable joinRetry;

    private boolean closing;
    private boolean connectionLost;

    SwingGameController(
            GameFrame frame,
            GameView view,
            GameService localGame) {

        this.frame = frame;
        this.view = view;
        this.localGame = localGame;

        returnTimer = new Timer(3000, event -> back());
        returnTimer.setRepeats(false);
    }

    static GameService createLocalGame() {
        GameService game = new GameService();

        PawnColor[] colors = PawnColor.values();

        for (int i = 0; i < colors.length; i++) {
            game.addPlayer(new Player("Player " + (i + 1), colors[i].id()));
        }

        game.startGame();
        return game;
    }

    private boolean local() {
        return localGame != null;
    }

    void initialize() {
        if (local()) {
            Board board = localGame.getBoard();

            view.board.setBoardEvents(
                    board.getLadders(),
                    board.getSnakes()
            );

            view.chat.appendMessage(
                    "Local chat · shared game window"
            );

            refreshLocal();
        } else {
            view.controls.showStatus(
                    "Connecting…",
                    GameView.INK
            );

            view.controls.setRollEnabled(false);
        }
    }

    void attach(
            GameClient client,
            String nickname,
            String color) {

        this.client = client;
        client.join(nickname, color);
    }

    void setJoinRetry(Runnable retry) {
        joinRetry = retry;
    }

    void close() {
        closing = true;

        returnTimer.stop();
        view.stop();

        if (client != null) {
            client.close();
        }
    }

    void back() {
        returnTimer.stop();
        view.dice.stop();
        view.showScreen("board");
    }

    void openTurn() {
        if (closing || connectionLost) {
            return;
        }

        GameState currentState = local()
                ? localGame.getState()
                : state;

        if (currentState != GameState.PLAYING) {
            start();
            return;
        }

        if (!local() && (!isMyTurn() || finishedViewer())) {
            return;
        }

        returnTimer.stop();

        String name = local()
                ? localGame.getCurrentPlayer().getName()
                : ownName;

        view.dice.ready(name, true);
        view.showScreen("dice");
    }

    void start() {
        if (closing || connectionLost) {
            return;
        }

        if (local()) {
            if (localGame.getState() == GameState.FINISHED) {
                localGame.startGame();

                finishers.clear();
                view.resetMatch();

                back();
                refreshLocal();
            }
        } else if (
                client != null
                && state != GameState.PLAYING
                && isHost()) {

            view.controls.setRollEnabled(false);
            client.start();
        }
    }

    void roll() {
        if (closing || connectionLost) {
            return;
        }

        if (local()) {
            if (localGame.getState() != GameState.PLAYING) {
                return;
            }

            // In local mode the shared window acts for whoever owns the current turn.
            GameService.TurnResult result =
                    localGame.playTurn(localGame.getCurrentPlayer());

            showTurn(
                    result.playerName(),
                    result.diceValue(),
                    result.oldPosition(),
                    result.finalPosition(),
                    result.eventType()
            );

            refreshLocal();

            if (result.gameState() == GameState.FINISHED) {
                showRanking(localRanking());
            }
        } else if (
                client != null
                && isMyTurn()
                && !finishedViewer()) {

            view.controls.setRollEnabled(false);
            client.roll();
        }
    }

    void chat(String text) {
        if (local()) {
            Player current = localGame.getCurrentPlayer();

            String sender = current == null
                    ? "Player"
                    : current.getName();

            view.chat.appendMessage(sender + ": " + text);
        } else if (
                client != null
                && !connectionLost
                && !closing) {

            client.chat(text);
        }
    }

    private void showTurn(
            String name,
            int dice,
            int from,
            int to,
            TurnEvent event) {

        String message = name + " rolled " + dice
                + " · " + from + " → " + to;

        message += switch (event) {
            case LADDER -> " · Ladder up";
            case SNAKE -> " · Snake down";
            case OVERSHOOT -> " · Exact roll needed";
            default -> "";
        };

        view.log(message);
        view.controls.showRoll(dice, message);

        boolean justFinished = from != Board.LAST_SQUARE
                && to == Board.LAST_SQUARE
                && !finishers.contains(name);

        if (justFinished) {
            finishers.add(name);

            view.celebrate(
                    "Congratulations, " + name
                    + "! Finished #" + finishers.size()
            );
        }

        boolean showLargeDice = (local() || name.equals(ownName))
                && to != Board.LAST_SQUARE;

        if (showLargeDice) {
            view.dice.rolled(
                    local() ? name : "You",
                    dice,
                    from,
                    to,
                    event.name()
            );

            view.showScreen("dice");
            returnTimer.restart();
        } else {
            back();
        }
    }

    private List<String> localRanking() {
        List<String> result = new ArrayList<>();

        for (Player player : localGame.getRanking()) {
            result.add(player.getName());
        }

        return result;
    }

    private void refreshLocal() {
        boolean playing = localGame.getState() == GameState.PLAYING;

        Player current = playing
                ? localGame.getCurrentPlayer()
                : null;

        view.render(
                localGame.getPlayers(),
                current,
                localRanking(),
                null
        );

        view.controls.setButtonText(
                playing ? "View turn →" : "Play again"
        );

        view.controls.setRollEnabled(true);

        if (!playing && localGame.getWinner() != null) {
            view.controls.showWinner(
                    localGame.getWinner().getName()
            );

            view.controls.setRollEnabled(true);
        }
    }

    void receive(String line) {
        if (closing) {
            return;
        }

        String[] p = Protocol.parse(line);

        try {
            switch (p[0]) {
                case Protocol.WELCOME -> {
                    ownName = p[2];

                    view.board.setOwnName(ownName);

                    frame.setTitle(
                            "Team 7 · Snakes & Ladders · " + ownName
                    );

                    view.chat.appendMessage(
                            "Connected as " + ownName
                            + " (" + p[3] + ")"
                    );
                }

                case Protocol.BOARD ->
                    view.board.setBoardEvents(
                            GameMessageParser.ladders(p[1]),
                            GameMessageParser.snakes(p[2])
                    );

                case Protocol.PLAYERS ->
                    players = GameMessageParser.players(p[1]);

                case Protocol.BEGIN -> {
                    state = GameState.PLAYING;
                    ranking = new ArrayList<>();
                    finishers.clear();

                    currentName = p[1];

                    view.resetMatch();
                    back();

                    view.log(
                            "Game started · "
                            + currentName
                            + " goes first"
                    );
                }

                case Protocol.TURN -> {
                    showTurn(
                            p[1],
                            Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]),
                            Integer.parseInt(p[4]),
                            TurnEvent.valueOf(p[5])
                    );

                    currentName = p[6].isEmpty()
                            ? null
                            : p[6];

                    state = GameState.valueOf(p[7]);
                }

                case Protocol.CURRENT -> {
                    currentName = p[1];
                    back();
                }

                case Protocol.RANKING -> {
                    state = GameState.FINISHED;
                    ranking = GameMessageParser.names(p[1]);
                    currentName = null;

                    showRanking(ranking);
                }

                case Protocol.CHAT ->
                    view.chat.appendMessage(
                            Protocol.SERVER_NAME.equals(p[1])
                                    ? "· " + p[2]
                                    : p[1] + ": " + p[2]
                    );

                case Protocol.LEAVE ->
                    view.log(p[1] + " left the game");

                case Protocol.ERROR ->
                    handleError(p[1]);

                default ->
                    System.out.println(
                            "[client] unknown message: " + line
                    );
            }
        } catch (RuntimeException error) {
            System.out.println(
                    "[client] could not read message: "
                    + line + " · " + error
            );
        }

        refreshNetwork();
    }

    private void refreshNetwork() {
        Player current = state == GameState.PLAYING
                ? find(currentName)
                : null;

        List<String> shownRanking = ranking.isEmpty()
                ? finishers
                : ranking;

        view.render(
                players,
                current,
                shownRanking,
                ownName
        );

        if (ownName == null || connectionLost || closing) {
            return;
        }

        if (state == GameState.WAITING) {
            view.lobby.update(players, ownName);

            view.controls.setButtonText("Start game");

            view.controls.showStatus(
                    "Lobby · " + players.size() + "/" + GameService.DEFAULT_MAX_PLAYERS + "players",
                    GameView.INK
            );

            view.controls.setRollEnabled(
                    isHost() && players.size() >= 2
            );
        } else if (state == GameState.PLAYING) {
            boolean mine = isMyTurn() && !finishedViewer();

            view.controls.setButtonText(
                    finishedViewer() ? "Spectating" : "View turn →"
            );

            view.controls.setRollEnabled(mine);

            if (finishedViewer()) {
                view.controls.showStatus(
                        "You finished · watching the match",
                        GameView.INK
                );

                back();
            } else {
                view.dice.updateTurn(
                        currentName == null
                                ? "Another player"
                                : currentName,
                        mine
                );

                if (mine) {
                    view.controls.showStatus(
                            "Your turn · roll the dice!",
                            current == null
                                    ? GameView.INK
                                    : BoardPanel.playerColor(
                                            current.getColor()
                                    )
                    );
                }
            }
        } else {
            if (ranking.isEmpty()) {
                view.controls.showStatus(
                        "Match complete",
                        GameView.INK
                );
            } else {
                view.controls.showWinner(ranking.get(0));
            }

            view.controls.setButtonText("Play again");

            view.controls.setRollEnabled(
                    isHost() && players.size() >= 2
            );
        }
    }

    private void showRanking(List<String> names) {
        back();

        view.chat.appendMessage("Final ranking");

        for (int i = 0; i < names.size(); i++) {
            view.chat.appendMessage(
                    (i + 1) + ". " + names.get(i)
            );
        }

        if (!names.isEmpty()) {
            view.celebrate(
                    "Congratulations, " + names.get(0)
                    + "! Match winner."
            );
        }
    }

    private boolean isMyTurn() {
        return state == GameState.PLAYING
                && ownName != null
                && ownName.equals(currentName);
    }

    private boolean finishedViewer() {
        Player me = find(ownName);

        return ownName != null
                && (
                    finishers.contains(ownName)
                    || (
                        me != null
                        && me.getPosition() == Board.LAST_SQUARE
                    )
                );
    }

    private boolean isHost() {
        return ownName != null
                && !players.isEmpty()
                && ownName.equals(players.get(0).getName());
    }

    private Player find(String name) {
        for (Player player : players) {
            if (player.getName().equals(name)) {
                return player;
            }
        }

        return null;
    }

    private void handleError(String message) {
        returnTimer.stop();
        view.dice.stop();

        if (ownName != null) {
            view.log("! " + message);

            view.dice.ready(
                    currentName == null
                            ? "Another player"
                            : currentName,
                    isMyTurn() && !finishedViewer()
            );
        } else {
            JOptionPane.showMessageDialog(
                    frame,
                    message,
                    "Cannot join",
                    JOptionPane.WARNING_MESSAGE
            );

            frame.cancelConnection();

            if (joinRetry != null) {
                joinRetry.run();
            }
        }
    }

    void disconnected() {
        if (closing || connectionLost) {
            return;
        }

        connectionLost = true;

        returnTimer.stop();
        view.controls.setRollEnabled(false);
        view.dice.unavailable();
        view.lobby.disconnected();

        view.controls.showStatus(
                "Disconnected from the server",
                new Color(161, 47, 62)
        );

        JOptionPane.showMessageDialog(
                frame,
                "The connection to the server was lost.\n"
                + "The host may have closed the game.",
                "Disconnected",
                JOptionPane.WARNING_MESSAGE
        );
    }
}
