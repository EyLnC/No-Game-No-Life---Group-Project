package team7.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicProgressBarUI;

import team7.model.Board;
import team7.model.Player;

/**
 * Renders the sidebar roster and progress bars.
 */
final class PlayerListPanel extends JPanel {

    PlayerListPanel() {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
    }

    void showPlayers(
            List<Player> roster,
            Player current,
            List<String> ranking,
            String ownName) {

        removeAll();

        for (int i = 0; i < roster.size(); i++) {
            Player player = roster.get(i);
            boolean active = player == current;

            Color color = BoardPanel.playerColor(player.getColor());

            JPanel row = new JPanel(new BorderLayout(8, 4));

            row.setBackground(
                    active
                            ? new Color(231, 237, 218)
                            : GameView.PAPER
            );

            row.setBorder(
                    BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(
                                    0, 0, 1, 0, GameView.LINE
                            ),
                            new EmptyBorder(7, 6, 7, 6)
                    )
            );

            row.setMaximumSize(
                    new Dimension(Integer.MAX_VALUE, 68)
            );

            String you = player.getName().equals(ownName)
                    ? " (you)"
                    : "";

            JLabel name = GameView.label(
                    "P" + (i + 1) + "  " + player.getName() + you,
                    14,
                    true
            );

            name.setForeground(color);
            row.add(name, BorderLayout.NORTH);

            JProgressBar progress = new JProgressBar(
                    0,
                    Board.LAST_SQUARE
            );

            progress.setValue(player.getPosition());
            progress.setForeground(color);
            progress.setBackground(new Color(225, 229, 215));
            progress.setPreferredSize(new Dimension(100, 5));
            progress.setUI(new BasicProgressBarUI());
            progress.setBorderPainted(false);

            row.add(progress, BorderLayout.CENTER);

            int rank = ranking.indexOf(player.getName());

            String detail = "Square "
                    + player.getPosition()
                    + " / 100";

            if (rank >= 0) {
                detail += " · #" + (rank + 1);
            } else if (active) {
                detail += " · Current turn";
            }

            row.add(
                    GameView.label(detail, 11, false),
                    BorderLayout.SOUTH
            );

            add(row);
        }

        revalidate();
        repaint();
    }
}
