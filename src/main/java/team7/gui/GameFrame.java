package team7.gui;

import java.awt.BorderLayout;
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

/**
 * Builds the window. It runs in one of two modes:
 *
 *   LOCAL   - new GameFrame(). The window owns a GameService and four players
 *             share one screen (the original behaviour).
 *   NETWORK - GameFrame.forNetwork() + attach(client, nickname). The server owns
 *             the GameService; this window only sends commands and draws the
 *             messages that come back (see docs/protocol.md).
 *
 * In both modes the game rules stay in GameService. The drawing code is shared:
 * both modes end in render(...).
 */
public class GameFrame extends JFrame implements ServerMessageListener {

    private static final Color PAPER = new Color(249, 246, 234);
    private static final Color INK = new Color(48, 65, 54);
    private static final Color LINE = new Color(215, 216, 199);

    private final BoardPanel boardPanel;
    private final JPanel playerList = new JPanel();
    private final JTextArea activity = new JTextArea(4, 20);
    private final ChatPanel chatPanel;
    private final ControlPanel controlPanel;

    // ----- LOCAL mode: null in network mode -----
    private final GameService gameService;

    // ----- NETWORK mode: what this client knows from the server's messages -----
    private GameClient client;
    private String myName;                                 // set by WELCOME
    private List<Player> netPlayers = new ArrayList<>();   // from PLAYERS
    private String currentName;                            // from BEGIN, TURN, CURRENT
    private List<String> netRanking = new ArrayList<>();   // from RANKING
    private GameState netState = GameState.WAITING;
    private boolean closing;

    /** Local mode: four players on one screen. */
    public GameFrame() {
        this(createLocalGame());
    }

    /** Network mode. Call attach() once the GameClient is connected. */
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
        controlPanel = new ControlPanel(this::handleButton);

        setTitle("Team 7 · Snakes & Ladders");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(940, 720));
        JPanel content = new JPanel(new BorderLayout(16, 12));
        content.setBackground(PAPER);
        content.setBorder(new EmptyBorder(16, 18, 16, 18));
        setContentPane(content);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, LINE));
        header.add(label("Snakes & Ladders", 25, true), BorderLayout.WEST);
        header.add(label("TEAM 7   /   BOARD GAME", 12, false), BorderLayout.EAST);
        content.add(header, BorderLayout.NORTH);

        JPanel boardArea = new JPanel(new BorderLayout(0, 7));
        boardArea.setOpaque(false);
        boardArea.add(label("THE BOARD     ·     Red ring marks the current turn", 12, false), BorderLayout.NORTH);
        boardArea.add(boardPanel, BorderLayout.CENTER);
        boardArea.add(controlPanel, BorderLayout.SOUTH);
        content.add(boardArea, BorderLayout.CENTER);

        JPanel sidebar = new JPanel(new BorderLayout(0, 12));
        sidebar.setOpaque(false);
        sidebar.setPreferredSize(new Dimension(280, 600));
        JPanel playersAndNotes = new JPanel(new BorderLayout(0, 12));
        playersAndNotes.setOpaque(false);
        playersAndNotes.add(createPlayerPanel(), BorderLayout.NORTH);
        playersAndNotes.add(createActivityPanel(), BorderLayout.CENTER);
        sidebar.add(playersAndNotes, BorderLayout.NORTH);
        sidebar.add(chatPanel, BorderLayout.CENTER);
        content.add(sidebar, BorderLayout.EAST);

        if (isLocal()) {
            chatPanel.appendMessage("Local chat · shared game window");
            Board board = gameService.getBoard();
            boardPanel.setBoardEvents(board.getLadders(), board.getSnakes());
            updateLocalUI();
        } else {
            controlPanel.showStatus("Connecting…", INK);
            controlPanel.setRollEnabled(false);
            // Tell the server we are leaving, so the others are not left waiting.
            addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    closing = true;
                    if (client != null) {
                        client.close();
                    }
                }
            });
        }

        setSize(1080, 790);
        setLocationRelativeTo(null);
        setVisible(true);
    }

    private boolean isLocal() {
        return gameService != null;
    }

    /** Network mode: start talking to the server. */
    public void attach(GameClient client, String nickname) {
        this.client = client;
        client.join(nickname);
    }

    // ==================================================================
    // Building blocks shared by both modes
    // ==================================================================

    private JPanel createPlayerPanel() {
        JPanel panel = card("Players");
        playerList.setOpaque(false);
        playerList.setLayout(new BoxLayout(playerList, BoxLayout.Y_AXIS));
        panel.add(playerList, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createActivityPanel() {
        JPanel panel = card("Last moves");
        configureText(activity);
        JScrollPane scroll = new JScrollPane(activity);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    /**
     * Redraws the board tokens and the player sidebar.
     * current is the player whose turn it is, or null when nobody is playing.
     */
    private void render(List<Player> players, Player current, List<String> ranking) {
        boardPanel.setPlayers(players, current);
        playerList.removeAll();
        for (int index = 0; index < players.size(); index++) {
            Player player = players.get(index);
            boolean active = player == current;
            JPanel row = new JPanel(new BorderLayout(8, 4));
            row.setBackground(active ? new Color(231, 237, 218) : PAPER);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, LINE), new EmptyBorder(7, 6, 7, 6)));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
            String you = player.getName().equals(myName) ? "  (you)" : "";
            JLabel name = label("P" + (index + 1) + "  " + player.getName() + you, 14, true);
            name.setForeground(BoardPanel.playerColor(player.getColor()));
            row.add(name, BorderLayout.NORTH);
            JProgressBar progress = new JProgressBar(0, Board.LAST_SQUARE);
            progress.setValue(player.getPosition());
            progress.setForeground(BoardPanel.playerColor(player.getColor()));
            progress.setBackground(new Color(225, 229, 215));
            progress.setPreferredSize(new Dimension(100, 5));
            progress.setUI(new javax.swing.plaf.basic.BasicProgressBarUI());
            progress.setBorderPainted(false);
            row.add(progress, BorderLayout.CENTER);
            String detail = "Square " + player.getPosition() + " / 100";
            if (ranking.contains(player.getName())) {
                detail += " · #" + (ranking.indexOf(player.getName()) + 1);
            } else if (active) {
                detail += " · Current turn";
            }
            row.add(label(detail, 11, false), BorderLayout.SOUTH);
            playerList.add(row);
        }
        playerList.revalidate();
        playerList.repaint();
        if (current != null) {
            controlPanel.showTurn(current.getName(), BoardPanel.playerColor(current.getColor()));
        }
    }

    /** Writes one played turn into the activity log and the dice area. */
    private void showTurnResult(String name, int dice, int oldPosition, int finalPosition, TurnEvent event) {
        String message = name + " rolled " + dice + " · " + oldPosition + " → " + finalPosition;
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
        controlPanel.showRoll(dice, event == TurnEvent.OVERSHOOT
                ? "Too far. Stay on square " + oldPosition + "."
                : "Rolled " + dice + " · square " + oldPosition + " → " + finalPosition);
    }

    private void showRanking(List<String> ranking) {
        appendChatLog("Final ranking");
        for (int i = 0; i < ranking.size(); i++) {
            appendChatLog((i + 1) + ". " + ranking.get(i));
        }
    }

    private void logActivity(String message) {
        activity.append(message + "\n");
        activity.setCaretPosition(activity.getDocument().getLength());
    }

    /** The one button under the board: "Roll dice", or "Start game" in the network lobby. */
    private void handleButton() {
        if (isLocal()) {
            handleLocalRoll();
            return;
        }
        // Disable at once so a double click cannot send two commands.
        controlPanel.setRollEnabled(false);
        if (netState == GameState.PLAYING) {
            client.roll();
        } else {
            client.start(); // first game, or "Play again" after a finish
        }
    }

    private void executeSendMessage(String text) {
        if (isLocal()) {
            Player player = gameService.getCurrentPlayer();
            appendChatLog((player == null ? "Player" : player.getName()) + ": " + text);
        } else {
            // Shown only when the server echoes it back, so every player
            // sees the same messages in the same order.
            client.chat(text);
        }
    }

    public void appendChatLog(String message) {
        chatPanel.appendMessage(message);
    }

    // ==================================================================
    // LOCAL mode
    // ==================================================================

    private void updateLocalUI() {
        boolean playing = gameService.getState() == GameState.PLAYING;
        List<String> ranking = new ArrayList<>();
        for (Player p : gameService.getRanking()) {
            ranking.add(p.getName());
        }
        render(gameService.getPlayers(), playing ? gameService.getCurrentPlayer() : null, ranking);
    }

    private void handleLocalRoll() {
        if (gameService.getState() != GameState.PLAYING) {
            return;
        }
        GameService.TurnResult result = gameService.playTurn();
        showTurnResult(result.playerName(), result.diceValue(),
                result.oldPosition(), result.finalPosition(), result.eventType());
        updateLocalUI();
        if (result.gameState() == GameState.FINISHED) {
            controlPanel.showWinner(gameService.getWinner().getName());
            List<String> ranking = new ArrayList<>();
            for (Player p : gameService.getRanking()) {
                ranking.add(p.getName());
            }
            showRanking(ranking);
        }
    }

    // ==================================================================
    // NETWORK mode
    // ==================================================================

    /** Called on the socket reader thread: hand the work to the Swing thread. */
    @Override
    public void onServerMessage(String line) {
        SwingUtilities.invokeLater(() -> applyServerMessage(line));
    }

    @Override
    public void onDisconnected() {
        SwingUtilities.invokeLater(() -> {
            if (closing) {
                return; // we closed it ourselves
            }
            controlPanel.setRollEnabled(false);
            controlPanel.showStatus("Disconnected from the server", new Color(161, 47, 62));
            JOptionPane.showMessageDialog(this,
                    "The connection to the server was lost.\nThe host may have closed the game.",
                    "Disconnected", JOptionPane.WARNING_MESSAGE);
        });
    }

    /** Runs on the Swing thread. One case per server message in docs/protocol.md. */
    private void applyServerMessage(String line) {
        String[] p = Protocol.parse(line);
        try {
            switch (p[0]) {
                case Protocol.WELCOME -> {
                    myName = p[2];
                    setTitle("Team 7 · Snakes & Ladders · " + myName);
                    appendChatLog("Connected as " + myName + " (" + p[3] + ")");
                }
                case Protocol.BOARD -> boardPanel.setBoardEvents(parseLadders(p[1]), parseSnakes(p[2]));
                case Protocol.PLAYERS -> netPlayers = parsePlayers(p[1]);
                case Protocol.BEGIN -> {
                    netState = GameState.PLAYING;
                    netRanking = new ArrayList<>();
                    currentName = p[1];
                    controlPanel.setButtonText("Roll dice");
                    logActivity("Game started · " + currentName + " goes first");
                }
                case Protocol.TURN -> {
                    showTurnResult(p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]),
                            Integer.parseInt(p[4]), TurnEvent.valueOf(p[5]));
                    currentName = p[6].isEmpty() ? null : p[6];
                }
                case Protocol.CURRENT -> currentName = p[1];
                case Protocol.RANKING -> {
                    netState = GameState.FINISHED;
                    netRanking = p[1].isEmpty() ? new ArrayList<>() : List.of(p[1].split(","));
                    currentName = null;
                    showRanking(netRanking);
                }
                case Protocol.CHAT -> appendChatLog(Protocol.SERVER_NAME.equals(p[1])
                        ? "· " + p[2]
                        : p[1] + ": " + p[2]);
                case Protocol.LEAVE -> logActivity(p[1] + " left the game");
                case Protocol.ERROR -> handleError(p[1]);
                default -> System.out.println("[client] unknown message: " + line);
            }
        } catch (RuntimeException e) {
            // A malformed line must not kill the Swing thread.
            System.out.println("[client] could not read \"" + line + "\": " + e);
        }
        refreshNetworkUI();
    }

    /** Redraws everything from what the server has told us so far. */
    private void refreshNetworkUI() {
        Player current = (netState == GameState.PLAYING) ? findPlayer(currentName) : null;
        render(netPlayers, current, netRanking);

        if (myName == null) {
            return; // not joined yet
        }
        if (netState == GameState.WAITING) {
            controlPanel.setButtonText("Start game");
            controlPanel.showStatus("Lobby · " + netPlayers.size() + "/4 players"
                    + (netPlayers.size() < 2 ? " · waiting for at least 2" : " · ready"), INK);
            controlPanel.setRollEnabled(netPlayers.size() >= 2);
        } else if (netState == GameState.PLAYING) {
            boolean myTurn = myName.equals(currentName);
            controlPanel.setRollEnabled(myTurn);
            if (myTurn) {
                controlPanel.showStatus("Your turn · roll the dice!", BoardPanel.playerColor(colorOf(myName)));
            }
        } else {
            String winner = netRanking.isEmpty() ? "Nobody" : netRanking.get(0);
            controlPanel.showWinner(winner);
            // Same board, same players: anyone can start a rematch.
            controlPanel.setButtonText("Play again");
            controlPanel.setRollEnabled(netPlayers.size() >= 2);
        }
    }

    private void handleError(String message) {
        if (myName != null) {
            logActivity("! " + message);
            return;
        }
        // Refused before we even joined: name taken, room full, or game already running.
        if (message.contains("name")) {
            String again = JOptionPane.showInputDialog(this,
                    "That nickname is already taken. Choose another one:", "Nickname",
                    JOptionPane.WARNING_MESSAGE);
            if (again != null && !again.isBlank()) {
                client.join(again);
                return;
            }
        } else {
            JOptionPane.showMessageDialog(this, message, "Cannot join", JOptionPane.ERROR_MESSAGE);
        }
        closing = true;
        client.close();
        dispose();
    }

    private Player findPlayer(String name) {
        for (Player p : netPlayers) {
            if (p.getName().equals(name)) {
                return p;
            }
        }
        return null;
    }

    private String colorOf(String name) {
        Player p = findPlayer(name);
        return p == null ? null : p.getColor();
    }

    // ----- parsing the comma lists inside a message -----

    /** "2:22,9:31" -> ladders (bottom:top). */
    private static List<Ladder> parseLadders(String field) {
        List<Ladder> list = new ArrayList<>();
        for (String pair : splitList(field)) {
            String[] n = pair.split(":");
            list.add(new Ladder(Integer.parseInt(n[0]), Integer.parseInt(n[1])));
        }
        return list;
    }

    /** "95:12,47:26" -> snakes (head:tail). */
    private static List<Snake> parseSnakes(String field) {
        List<Snake> list = new ArrayList<>();
        for (String pair : splitList(field)) {
            String[] n = pair.split(":");
            list.add(new Snake(Integer.parseInt(n[0]), Integer.parseInt(n[1])));
        }
        return list;
    }

    /** "Eya:blue:14,Sarah:red:3" -> players with their positions. */
    private static List<Player> parsePlayers(String field) {
        List<Player> list = new ArrayList<>();
        for (String entry : splitList(field)) {
            String[] n = entry.split(":");
            Player player = new Player(n[0], n[1]);
            player.moveTo(Integer.parseInt(n[2]));
            list.add(player);
        }
        return list;
    }

    private static String[] splitList(String field) {
        return (field == null || field.isEmpty()) ? new String[0] : field.split(",");
    }

    // ==================================================================

    private static JPanel card(String title) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(PAPER);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE), new EmptyBorder(14, 14, 14, 14)));
        panel.add(label(title, 17, true), BorderLayout.NORTH);
        return panel;
    }

    private static JLabel label(String text, int size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setForeground(INK);
        label.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size));
        return label;
    }

    private static void configureText(JTextArea text) {
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setBackground(PAPER);
        text.setForeground(INK);
        text.setFont(new Font("SansSerif", Font.PLAIN, 12));
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(GameFrame::new);
    }
}
