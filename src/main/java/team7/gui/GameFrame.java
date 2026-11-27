package team7.gui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import team7.model.Board;
import team7.model.GameState;
import team7.model.Ladder;
import team7.model.Player;
import team7.model.Snake;
import team7.model.TurnEvent;
import team7.net.GameClient;
import team7.net.Protocol;
import team7.net.ServerMessageListener;
import team7.service.GameService;

// Coordinates local/network gameplay and switches between the GUI screens.
public class GameFrame
        extends JFrame
        implements ServerMessageListener {

    private static final Color PAPER
            = new Color(249, 246, 234);

    private static final Color INK
            = new Color(48, 65, 54);

    private static final Color LINE
            = new Color(215, 216, 199);

    private final BoardPanel boardPanel;
    private final ChatPanel chatPanel;
    private final ControlPanel controlPanel;

    private final JPanel playerList = new JPanel();
    private final JTextArea activity = new JTextArea(4, 20);

    private final CardLayout screens = new CardLayout();
    private final JPanel deck = new JPanel(screens);

    private final LobbyPanel lobby
            = new LobbyPanel(this::handleButton);

    private final DicePanel dicePanel
            = new DicePanel(
                    this::sendRoll,
                    this::backToBoard
            );

    // Only local mode owns a GameService.
    private final GameService gameService;

    // Network mode stores what the server tells us.
    private GameClient client;
    private String myName;
    private String currentName;

    private List<Player> netPlayers = new ArrayList<>();
    private List<String> netRanking = new ArrayList<>();

    private GameState netState = GameState.WAITING;

    private Runnable joinRetry;
    private boolean closing;
    private boolean disconnected;

    public GameFrame() {
        this(createLocalGame());
    }

    public static GameFrame forNetwork() {
        return new GameFrame(null);
    }

    private static GameService createLocalGame() {
        GameService service = new GameService();

        service.addPlayer(new Player("Player 1", "blue"));
        service.addPlayer(new Player("Player 2", "red"));
        service.addPlayer(new Player("Player 3", "green"));
        service.addPlayer(new Player("Player 4", "yellow"));

        service.startGame();

        return service;
    }

    private GameFrame(GameService gameService) {
        this.gameService = gameService;

        boardPanel = new BoardPanel();
        chatPanel = new ChatPanel(this::executeSendMessage);
        controlPanel = new ControlPanel(this::openTurn);

        setTitle("Team 7 · Snakes & Ladders");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(940, 720));

        JPanel content
                = new JPanel(new BorderLayout(16, 12));

        content.setBackground(PAPER);
        content.setBorder(
                new EmptyBorder(16, 18, 16, 18)
        );

        setContentPane(content);

        JPanel header
                = new JPanel(new BorderLayout());

        header.setOpaque(false);
        header.setBorder(
                BorderFactory.createMatteBorder(
                        0, 0, 1, 0, LINE
                )
        );

        header.add(
                label("Snakes & Ladders", 25, true),
                BorderLayout.WEST
        );

        header.add(
                label("TEAM 7 / BOARD GAME", 12, false),
                BorderLayout.EAST
        );

        content.add(header, BorderLayout.NORTH);

        JPanel boardArea
                = new JPanel(new BorderLayout(0, 7));

        boardArea.setOpaque(false);

        String boardNote = isLocal()
                ? "THE BOARD · Red ring marks the current turn"
                : "THE BOARD · Red ring and YOU mark your pawn";

        boardArea.add(
                label(boardNote, 12, false),
                BorderLayout.NORTH
        );

        boardArea.add(
                boardPanel,
                BorderLayout.CENTER
        );

        boardArea.add(
                controlPanel,
                BorderLayout.SOUTH
        );

        // CardLayout displays one of these screens at a time.
        deck.setOpaque(false);
        deck.add(lobby, "lobby");
        deck.add(boardArea, "board");
        deck.add(dicePanel, "dice");

        content.add(deck, BorderLayout.CENTER);

        screens.show(
                deck,
                isLocal() ? "board" : "lobby"
        );

        JPanel sidebar
                = new JPanel(new BorderLayout(0, 12));

        sidebar.setOpaque(false);
        sidebar.setPreferredSize(
                new Dimension(280, 600)
        );

        JPanel playersAndNotes
                = new JPanel(new BorderLayout(0, 12));

        playersAndNotes.setOpaque(false);

        playersAndNotes.add(
                createPlayerPanel(),
                BorderLayout.NORTH
        );

        playersAndNotes.add(
                createActivityPanel(),
                BorderLayout.CENTER
        );

        sidebar.add(
                playersAndNotes,
                BorderLayout.NORTH
        );

        sidebar.add(
                chatPanel,
                BorderLayout.CENTER
        );

        content.add(sidebar, BorderLayout.EAST);

        if (isLocal()) {
            chatPanel.appendMessage(
                    "Local chat · shared game window"
            );

            Board board = gameService.getBoard();

            boardPanel.setBoardEvents(
                    board.getLadders(),
                    board.getSnakes()
            );

            updateLocalUI();
            controlPanel.setButtonText("View turn →");

        } else {
            controlPanel.showStatus("Connecting…", INK);
            controlPanel.setRollEnabled(false);
        }

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                closing = true;
                dicePanel.stop();

                if (client != null) {
                    client.close();
                }
            }
        });

        setSize(1120, 820);
        setLocationRelativeTo(null);

        // Network mode becomes visible when Main attaches its client.
        setVisible(isLocal());
    }

    private boolean isLocal() {
        return gameService != null;
    }

    public void attach(
            GameClient client,
            String nickname) {

        attach(client, nickname, "");
    }

    public void attach(
            GameClient client,
            String nickname,
            String color) {

        this.client = client;

        client.join(nickname, color);

        setVisible(true);
    }

    public void setJoinRetry(Runnable retry) {
        joinRetry = retry;
    }

    public void showShareAddress(String address) {
        lobby.setAddress(
                "Friends join with " + address
        );

        appendChatLog(
                "You are hosting. Others join with: "
                + address
        );
    }

    public void cancelConnection() {
        closing = true;
        dicePanel.stop();

        if (client != null) {
            client.close();
        }

        dispose();
    }

    // Opening the large dice screen does not roll immediately.
    private void openTurn() {
        if (!isLocal()
                && (netState != GameState.PLAYING
                || disconnected)) {

            if (!disconnected) {
                handleButton();
            }

            return;
        }

        Player current = isLocal()
                ? gameService.getCurrentPlayer()
                : findPlayer(currentName);

        String name = current == null
                ? "Another player"
                : current.getName();

        dicePanel.ready(
                name,
                isLocal() || name.equals(myName)
        );

        screens.show(deck, "dice");
    }

    private void sendRoll() {
        if (isLocal()) {
            handleLocalRoll();

        } else if (!disconnected
                && netState == GameState.PLAYING
                && myName != null
                && myName.equals(currentName)) {

            controlPanel.setRollEnabled(false);
            client.roll();
        }
    }

    private void backToBoard() {
        dicePanel.stop();
        screens.show(deck, "board");
    }

    private JPanel createPlayerPanel() {
        JPanel panel = card("Players");

        playerList.setOpaque(false);
        playerList.setLayout(
                new BoxLayout(
                        playerList,
                        BoxLayout.Y_AXIS
                )
        );

        panel.add(
                playerList,
                BorderLayout.CENTER
        );

        return panel;
    }

    private JPanel createActivityPanel() {
        JPanel panel = card("Last moves");

        configureText(activity);

        JScrollPane scroll
                = new JScrollPane(activity);

        scroll.setBorder(
                BorderFactory.createEmptyBorder()
        );

        panel.add(
                scroll,
                BorderLayout.CENTER
        );

        return panel;
    }

    // Shared rendering for local and network modes.
    private void render(
            List<Player> players,
            Player current,
            List<String> ranking) {

        boardPanel.setPlayers(players, current);
        playerList.removeAll();

        for (int index = 0;
                index < players.size();
                index++) {

            Player player = players.get(index);
            boolean active = player == current;

            JPanel row
                    = new JPanel(
                            new BorderLayout(8, 4)
                    );

            row.setBackground(
                    active
                            ? new Color(231, 237, 218)
                            : PAPER
            );

            row.setBorder(
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(
                                    0, 0, 1, 0, LINE
                            ),
                            new EmptyBorder(7, 6, 7, 6)
                    )
            );

            row.setMaximumSize(
                    new Dimension(
                            Integer.MAX_VALUE,
                            68
                    )
            );

            String you
                    = player.getName().equals(myName)
                    ? " (you)"
                    : "";

            JLabel name = label(
                    "P" + (index + 1)
                    + "  "
                    + player.getName()
                    + you,
                    14,
                    true
            );

            name.setForeground(
                    BoardPanel.playerColor(
                            player.getColor()
                    )
            );

            row.add(name, BorderLayout.NORTH);

            JProgressBar progress
                    = new JProgressBar(
                            0,
                            Board.LAST_SQUARE
                    );

            progress.setValue(
                    player.getPosition()
            );

            progress.setForeground(
                    BoardPanel.playerColor(
                            player.getColor()
                    )
            );

            progress.setBackground(
                    new Color(225, 229, 215)
            );

            progress.setPreferredSize(
                    new Dimension(100, 5)
            );

            progress.setUI(
                    new javax.swing.plaf.basic.BasicProgressBarUI()
            );

            progress.setBorderPainted(false);

            row.add(
                    progress,
                    BorderLayout.CENTER
            );

            String detail
                    = "Square "
                    + player.getPosition()
                    + " / 100";

            if (ranking.contains(player.getName())) {
                detail += " · #"
                        + (ranking.indexOf(
                                player.getName()
                        ) + 1);

            } else if (active) {
                detail += " · Current turn";
            }

            row.add(
                    label(detail, 11, false),
                    BorderLayout.SOUTH
            );

            playerList.add(row);
        }

        playerList.revalidate();
        playerList.repaint();

        if (current != null) {
            controlPanel.showTurn(
                    current.getName(),
                    BoardPanel.playerColor(
                            current.getColor()
                    )
            );
        }
    }
    // Display the result supplied by GameService or the server.

    private void showTurnResult(
            String name,
            int dice,
            int oldPosition,
            int finalPosition,
            TurnEvent event) {

        String message
                = name + " rolled " + dice
                + " · " + oldPosition
                + " → " + finalPosition;

        if (event == TurnEvent.LADDER) {
            message += " · Ladder up";
        }

        if (event == TurnEvent.SNAKE) {
            message += " · Snake down";
        }

        if (event == TurnEvent.OVERSHOOT) {
            message += " · Exact roll needed";
        }

        logActivity(message);

        dicePanel.rolled(
                name.equals(myName) ? "You" : name,
                dice,
                oldPosition,
                finalPosition,
                event.name()
        );

        screens.show(deck, "dice");

        controlPanel.showRoll(
                dice,
                event == TurnEvent.OVERSHOOT
                        ? "Too far. Stay on square "
                        + oldPosition + "."
                        : "Rolled " + dice
                        + " · square " + oldPosition
                        + " → " + finalPosition
        );
    }

    private void showRanking(List<String> ranking) {
        appendChatLog("Final ranking");

        for (int i = 0; i < ranking.size(); i++) {
            appendChatLog(
                    (i + 1) + ". " + ranking.get(i)
            );
        }
    }

    private void logActivity(String message) {
        activity.append(message + "\n");

        activity.setCaretPosition(
                activity.getDocument().getLength()
        );
    }

    // Start the match or rematch.
    // Actual rolling is handled by sendRoll().
    private void handleButton() {
        if (isLocal()) {
            handleLocalRoll();
            return;
        }

        if (client == null || disconnected) {
            return;
        }

        controlPanel.setRollEnabled(false);

        if (netState == GameState.PLAYING) {
            sendRoll();
        } else {
            client.start();
        }
    }

    private void executeSendMessage(String text) {
        if (isLocal()) {
            Player player
                    = gameService.getCurrentPlayer();

            String sender
                    = player == null
                            ? "Player"
                            : player.getName();

            appendChatLog(sender + ": " + text);

        } else if (client != null && !disconnected) {
            // Wait for the server to broadcast the message.
            client.chat(text);
        }
    }

    public void appendChatLog(String message) {
        chatPanel.appendMessage(message);
    }

    // Local shared-screen game
    private void updateLocalUI() {
        boolean playing
                = gameService.getState() == GameState.PLAYING;

        List<String> ranking
                = new ArrayList<>();

        for (Player player : gameService.getRanking()) {
            ranking.add(player.getName());
        }

        render(
                gameService.getPlayers(),
                playing
                        ? gameService.getCurrentPlayer()
                        : null,
                ranking
        );
    }

    private void handleLocalRoll() {
        if (gameService.getState() != GameState.PLAYING) {
            return;
        }

        GameService.TurnResult result
                = gameService.playTurn();

        showTurnResult(
                result.playerName(),
                result.diceValue(),
                result.oldPosition(),
                result.finalPosition(),
                result.eventType()
        );

        updateLocalUI();

        if (result.gameState() == GameState.FINISHED) {
            controlPanel.showWinner(
                    gameService.getWinner().getName()
            );

            List<String> ranking
                    = new ArrayList<>();

            for (Player player : gameService.getRanking()) {
                ranking.add(player.getName());
            }

            showRanking(ranking);
        }
    }

    // Network game
    @Override
    public void onServerMessage(String line) {
        // Socket callbacks must update Swing on its event thread.
        SwingUtilities.invokeLater(
                () -> applyServerMessage(line)
        );
    }

    @Override
    public void onDisconnected() {
        SwingUtilities.invokeLater(() -> {
            if (closing) {
                return;
            }

            disconnected = true;

            controlPanel.setRollEnabled(false);
            dicePanel.unavailable();
            lobby.disconnected();

            controlPanel.showStatus(
                    "Disconnected from the server",
                    new Color(161, 47, 62)
            );

            JOptionPane.showMessageDialog(
                    this,
                    "The connection to the server was lost.\n"
                    + "The host may have closed the game.",
                    "Disconnected",
                    JOptionPane.WARNING_MESSAGE
            );
        });
    }

    private void applyServerMessage(String line) {
        if (closing) {
            return;
        }

        String[] p = Protocol.parse(line);

        try {
            switch (p[0]) {

                case Protocol.WELCOME -> {
                    myName = p[2];

                    boardPanel.setOwnName(myName);

                    setTitle(
                            "Team 7 · Snakes & Ladders · "
                            + myName
                    );

                    appendChatLog(
                            "Connected as "
                            + myName
                            + " (" + p[3] + ")"
                    );
                }

                case Protocol.BOARD ->
                    boardPanel.setBoardEvents(
                            parseLadders(p[1]),
                            parseSnakes(p[2])
                    );

                case Protocol.PLAYERS ->
                    netPlayers = parsePlayers(p[1]);

                case Protocol.BEGIN -> {
                    netState = GameState.PLAYING;
                    netRanking = new ArrayList<>();
                    currentName = p[1];

                    controlPanel.setButtonText(
                            "View turn →"
                    );

                    dicePanel.stop();
                    activity.setText("");

                    screens.show(deck, "board");

                    logActivity(
                            "Game started · "
                            + currentName
                            + " goes first"
                    );
                }

                case Protocol.TURN -> {
                    showTurnResult(
                            p[1],
                            Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]),
                            Integer.parseInt(p[4]),
                            TurnEvent.valueOf(p[5])
                    );

                    currentName
                            = p[6].isEmpty() ? null : p[6];

                    netState
                            = GameState.valueOf(p[7]);
                }

                case Protocol.CURRENT -> {
                    currentName = p[1];

                    dicePanel.ready(
                            currentName,
                            currentName.equals(myName)
                    );
                }

                case Protocol.RANKING -> {
                    netState = GameState.FINISHED;

                    netRanking
                            = p[1].isEmpty()
                            ? new ArrayList<>()
                            : List.of(p[1].split(","));

                    currentName = null;

                    showRanking(netRanking);
                }

                case Protocol.CHAT ->
                    appendChatLog(
                            Protocol.SERVER_NAME.equals(p[1])
                            ? "· " + p[2]
                            : p[1] + ": " + p[2]
                    );

                case Protocol.LEAVE ->
                    logActivity(
                            p[1] + " left the game"
                    );

                case Protocol.ERROR ->
                    handleError(p[1]);

                default ->
                    System.out.println(
                            "[client] unknown message: " + line
                    );
            }

        } catch (RuntimeException exception) {
            System.out.println(
                    "[client] could not read message: "
                    + line + " · " + exception
            );
        }

        refreshNetworkUI();
    }

    private void refreshNetworkUI() {
        Player current
                = netState == GameState.PLAYING
                        ? findPlayer(currentName)
                        : null;

        render(
                netPlayers,
                current,
                netRanking
        );

        if (myName == null || disconnected || closing) {
            return;
        }

        if (netState == GameState.WAITING) {
            lobby.update(netPlayers, myName);

            controlPanel.setButtonText("Start game");

            controlPanel.showStatus(
                    "Lobby · "
                    + netPlayers.size()
                    + "/4 players",
                    INK
            );

            controlPanel.setRollEnabled(
                    isRoomHost()
                    && netPlayers.size() >= 2
            );

        } else if (netState == GameState.PLAYING) {
            boolean myTurn
                    = myName.equals(currentName);

            controlPanel.setRollEnabled(myTurn);

            dicePanel.updateTurn(
                    currentName == null
                            ? "Another player"
                            : currentName,
                    myTurn
            );

            if (myTurn) {
                controlPanel.showStatus(
                        "Your turn · roll the dice!",
                        BoardPanel.playerColor(
                                colorOf(myName)
                        )
                );
            }

        } else {
            String winner
                    = netRanking.isEmpty()
                    ? "Nobody"
                    : netRanking.get(0);

            controlPanel.showWinner(winner);
            controlPanel.setButtonText("Play again");

            controlPanel.setRollEnabled(
                    isRoomHost()
                    && netPlayers.size() >= 2
            );
        }
    }

    private boolean isRoomHost() {
        return myName != null
                && !netPlayers.isEmpty()
                && myName.equals(
                        netPlayers.get(0).getName()
                );
    }

    private void handleError(String message) {
        dicePanel.stop();

        if (myName != null) {
            logActivity("! " + message);

            dicePanel.ready(
                    currentName == null
                            ? "Another player"
                            : currentName,
                    myName.equals(currentName)
                    && netState == GameState.PLAYING
            );

            return;
        }

        JOptionPane.showMessageDialog(
                this,
                message,
                "Cannot join",
                JOptionPane.WARNING_MESSAGE
        );

        cancelConnection();

        if (joinRetry != null) {
            joinRetry.run();
        }
    }

    private Player findPlayer(String name) {
        for (Player player : netPlayers) {
            if (player.getName().equals(name)) {
                return player;
            }
        }

        return null;
    }

    private String colorOf(String name) {
        Player player = findPlayer(name);

        return player == null
                ? null
                : player.getColor();
    }

    // Convert server message fields into drawing data.
    private static List<Ladder> parseLadders(
            String field) {

        List<Ladder> list
                = new ArrayList<>();

        for (String pair : splitList(field)) {
            String[] values = pair.split(":");

            list.add(
                    new Ladder(
                            Integer.parseInt(values[0]),
                            Integer.parseInt(values[1])
                    )
            );
        }

        return list;
    }

    private static List<Snake> parseSnakes(
            String field) {

        List<Snake> list
                = new ArrayList<>();

        for (String pair : splitList(field)) {
            String[] values = pair.split(":");

            list.add(
                    new Snake(
                            Integer.parseInt(values[0]),
                            Integer.parseInt(values[1])
                    )
            );
        }

        return list;
    }

    private static List<Player> parsePlayers(
            String field) {

        List<Player> list
                = new ArrayList<>();

        for (String entry : splitList(field)) {
            String[] values = entry.split(":");

            Player player
                    = new Player(
                            values[0],
                            values[1]
                    );

            player.moveTo(
                    Integer.parseInt(values[2])
            );

            list.add(player);
        }

        return list;
    }

    private static String[] splitList(String field) {
        return field == null || field.isEmpty()
                ? new String[0]
                : field.split(",");
    }

    // Shared styling helpers
    private static JPanel card(String title) {
        JPanel panel
                = new JPanel(
                        new BorderLayout(0, 10)
                );

        panel.setBackground(PAPER);

        panel.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(LINE),
                        new EmptyBorder(14, 14, 14, 14)
                )
        );

        panel.add(
                label(title, 17, true),
                BorderLayout.NORTH
        );

        return panel;
    }

    private static JLabel label(
            String text,
            int size,
            boolean bold) {

        JLabel label = new JLabel(text);

        label.setForeground(INK);

        label.setFont(
                new Font(
                        "SansSerif",
                        bold ? Font.BOLD : Font.PLAIN,
                        size
                )
        );

        return label;
    }

    private static void configureText(
            JTextArea text) {

        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);

        text.setBackground(PAPER);
        text.setForeground(INK);

        text.setFont(
                new Font(
                        "SansSerif",
                        Font.PLAIN,
                        12
                )
        );
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(GameFrame::new);
    }
}
