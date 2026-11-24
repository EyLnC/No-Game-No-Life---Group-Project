package team7.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import team7.model.Board;
import team7.model.GameState;
import team7.model.Player;
import team7.model.TurnEvent;
import team7.service.GameService;

/**
 * Builds the window. GameService remains responsible for all game rules.
 */
public class GameFrame extends JFrame {

    private static final Color PAPER = new Color(249, 246, 234);
    private static final Color INK = new Color(48, 65, 54);
    private static final Color LINE = new Color(215, 216, 199);
    private final GameService gameService;
    private final BoardPanel boardPanel;
    private final JPanel playerList = new JPanel();
    private final JTextArea activity = new JTextArea(4, 20);
    private final ChatPanel chatPanel;
    private final ControlPanel controlPanel;

    public GameFrame() {
        gameService = new GameService();
        gameService.addPlayer(new Player("Player 1", "blue"));
        gameService.addPlayer(new Player("Player 2", "red"));
        gameService.addPlayer(new Player("Player 3", "green"));
        gameService.addPlayer(new Player("Player 4", "yellow"));
        gameService.startGame();
        boardPanel = new BoardPanel(gameService);
        chatPanel = new ChatPanel(this::executeSendMessage);
        controlPanel = new ControlPanel(this::handleDiceRoll);
        chatPanel.appendMessage("Local chat · shared game window");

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
        updatePlayerUI();
        setSize(1080, 790);
        setLocationRelativeTo(null);
        setVisible(true);
    }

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

    // Part 7 now refreshes the painted board and the player sidebar together.
    private void updatePlayerUI() {
        boardPanel.repaint();
        playerList.removeAll();
        Player current = gameService.getCurrentPlayer();
        List<Player> ranking = gameService.getRanking();
        List<Player> players = gameService.getPlayers();
        for (int index = 0; index < players.size(); index++) {
            Player player = players.get(index);
            boolean active = player == current && gameService.getState() == GameState.PLAYING;
            JPanel row = new JPanel(new BorderLayout(8, 4));
            row.setBackground(active ? new Color(231, 237, 218) : PAPER);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, LINE), new EmptyBorder(7, 6, 7, 6)));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
            JLabel name = label("P" + (index + 1) + "  " + player.getName(), 14, true);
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
            if (ranking.contains(player)) {
                detail += " · #" + (ranking.indexOf(player) + 1); 
            }else if (active) {
                detail += " · Current turn";
            }
            row.add(label(detail, 11, false), BorderLayout.SOUTH);
            playerList.add(row);
        }
        playerList.revalidate();
        playerList.repaint();
        if (gameService.getState() == GameState.PLAYING && current != null) {
            controlPanel.showTurn(current.getName(), BoardPanel.playerColor(current.getColor()));
        }
    }

    private void handleDiceRoll() {
        if (gameService.getState() != GameState.PLAYING) {
            return;
        }
        GameService.TurnResult result = gameService.playTurn();
        String message = result.playerName() + " rolled " + result.diceValue()
                + " · " + result.oldPosition() + " → " + result.finalPosition();
        if (result.eventType() == TurnEvent.LADDER) {
            message += " · Ladder up";
        }
        if (result.eventType() == TurnEvent.SNAKE) {
            message += " · Snake down";
        }
        if (result.eventType() == TurnEvent.OVERSHOOT) {
            message += " · Exact roll needed";
        }
        activity.append(message + "\n");
        activity.setCaretPosition(activity.getDocument().getLength());
        controlPanel.showRoll(result.diceValue(), result.eventType() == TurnEvent.OVERSHOOT
                ? "Too far. Stay on square " + result.oldPosition() + "."
                : "Rolled " + result.diceValue() + " · square " + result.oldPosition()
                + " → " + result.finalPosition());
        updatePlayerUI();
        if (result.gameState() == GameState.FINISHED) {
            controlPanel.showWinner(gameService.getWinner().getName());
            appendChatLog("Final ranking");
            List<Player> ranking = gameService.getRanking();
            for (int i = 0; i < ranking.size(); i++) {
                appendChatLog((i + 1) + ". " + ranking.get(i).getName());
            }
        }
    }

    private void executeSendMessage(String text) {
        Player player = gameService.getCurrentPlayer();
        appendChatLog((player == null ? "Player" : player.getName()) + ": " + text);
    }

    public void appendChatLog(String message) {
        chatPanel.appendMessage(message);
    }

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
