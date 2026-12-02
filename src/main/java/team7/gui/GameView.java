package team7.gui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

import team7.model.Player;

/**
 * Builds and updates visible components.
 * Contains no sockets or game rules.
 */
final class GameView extends JPanel {

    static final Color PAPER = new Color(249, 246, 234);
    static final Color INK = new Color(48, 65, 54);
    static final Color LINE = new Color(215, 216, 199);

    final BoardPanel board = new BoardPanel();
    final ChatPanel chat;
    final ControlPanel controls;
    final DicePanel dice;
    final LobbyPanel lobby;

    private final PlayerListPanel players = new PlayerListPanel();
    private final JTextArea activity = new JTextArea(4, 20);

    private final CardLayout cards = new CardLayout();
    private final JPanel deck = new JPanel(cards);

    private final JLabel notice = label("", 17, true);

    private final Timer noticeTimer = new Timer(4500, event -> {
        notice.setVisible(false);
        revalidate();
        repaint();
    });

    GameView(
            boolean local,
            Runnable openTurn,
            Runnable roll,
            Runnable start,
            Consumer<String> sendChat,
            Runnable back) {

        super(new BorderLayout(16, 12));

        chat = new ChatPanel(sendChat);
        controls = new ControlPanel(openTurn);
        dice = new DicePanel(roll, back);
        lobby = new LobbyPanel(start);

        setBackground(PAPER);
        setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel header = transparent(new BorderLayout());

        header.setBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, LINE)
        );

        header.add(
                label("Snakes & Ladders", 25, true),
                BorderLayout.WEST
        );

        header.add(
                label("TEAM 7 / BOARD GAME", 12, false),
                BorderLayout.EAST
        );

        add(header, BorderLayout.NORTH);

        JPanel boardArea = transparent(new BorderLayout(0, 7));

        String boardNote = local
                ? "THE BOARD · Red ring marks the current turn"
                : "THE BOARD · Red ring and YOU mark your pawn";

        boardArea.add(
                label(boardNote, 12, false),
                BorderLayout.NORTH
        );

        boardArea.add(board, BorderLayout.CENTER);
        boardArea.add(controls, BorderLayout.SOUTH);

        deck.setOpaque(false);
        deck.add(lobby, "lobby");
        deck.add(boardArea, "board");
        deck.add(dice, "dice");

        add(deck, BorderLayout.CENTER);

        JPanel sidebar = transparent(new BorderLayout(0, 12));
        sidebar.setPreferredSize(new Dimension(280, 600));

        JPanel top = transparent(new BorderLayout(0, 12));

        JPanel playerCard = card("Players");
        playerCard.add(players, BorderLayout.CENTER);
        top.add(playerCard, BorderLayout.NORTH);

        activity.setEditable(false);
        activity.setLineWrap(true);
        activity.setWrapStyleWord(true);
        activity.setBackground(PAPER);
        activity.setForeground(INK);
        activity.setFont(new Font("SansSerif", Font.PLAIN, 12));

        JScrollPane scroll = new JScrollPane(activity);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel activityCard = card("Last moves");
        activityCard.add(scroll, BorderLayout.CENTER);

        top.add(activityCard, BorderLayout.CENTER);

        sidebar.add(top, BorderLayout.NORTH);
        sidebar.add(chat, BorderLayout.CENTER);

        add(sidebar, BorderLayout.EAST);

        notice.setOpaque(true);
        notice.setBackground(new Color(232, 237, 220));
        notice.setBorder(new EmptyBorder(10, 14, 10, 14));
        notice.setVisible(false);

        noticeTimer.setRepeats(false);

        add(notice, BorderLayout.SOUTH);

        showScreen(local ? "board" : "lobby");
    }

    void showScreen(String name) {
        cards.show(deck, name);
    }

    void render(
            List<Player> roster,
            Player current,
            List<String> ranking,
            String ownName) {

        board.setPlayers(roster, current);
        players.showPlayers(roster, current, ranking, ownName);

        if (current != null) {
            controls.showTurn(
                    current.getName(),
                    BoardPanel.playerColor(current.getColor())
            );
        }
    }

    void log(String text) {
        activity.append(text + "\n");
        activity.setCaretPosition(activity.getDocument().getLength());
    }

    void resetMatch() {
        activity.setText("");
        noticeTimer.stop();
        notice.setVisible(false);
    }

    void celebrate(String text) {
        notice.setText(text);
        notice.setVisible(true);
        noticeTimer.restart();

        revalidate();
        repaint();
    }

    void stop() {
        dice.stop();
        noticeTimer.stop();
    }

    static JPanel card(String title) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));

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

    static JLabel label(String text, int size, boolean bold) {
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

    private static JPanel transparent(BorderLayout layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }
}
