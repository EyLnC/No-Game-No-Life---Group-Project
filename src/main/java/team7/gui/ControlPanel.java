package team7.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

// Owns the roll button, dice drawing, turn label, and last-move message.
public class ControlPanel extends JPanel {

    private final JLabel turn = new JLabel();
    private final JLabel move = new JLabel("Land exactly on 100.");
    private final JButton roll = new JButton("Roll dice");
    private final DiceView dice = new DiceView();

    public ControlPanel(Runnable onRoll) {
        setLayout(new BorderLayout(10, 8));
        setBackground(new Color(232, 237, 220));
        setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel text = new JPanel(new GridLayout(2, 1, 0, 5));
        text.setOpaque(false);
        turn.setFont(new Font("SansSerif", Font.BOLD, 14));
        move.setFont(new Font("SansSerif", Font.PLAIN, 12));
        move.setForeground(new Color(48, 65, 54));
        text.add(turn);
        text.add(move);
        add(text, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        buttons.setOpaque(false);
        buttons.add(dice);
        roll.setBackground(new Color(52, 83, 63));
        roll.setForeground(Color.WHITE);
        roll.setOpaque(true);
        roll.setFocusPainted(false);
        roll.setFont(new Font("SansSerif", Font.BOLD, 13));
        roll.setBorder(new EmptyBorder(10, 14, 10, 14));
        roll.addActionListener(event -> onRoll.run());
        buttons.add(roll);
        add(buttons, BorderLayout.EAST);
    }

    public void showTurn(String name, Color color) {
        turn.setText(name + " to roll");
        turn.setForeground(color);
    }

    public void showRoll(int value, String description) {
        dice.value = value;
        dice.setToolTipText("Rolled " + value);
        dice.repaint();
        move.setText(description);
        move.setToolTipText(description);
    }

    public void showWinner(String name) {
        turn.setText(name + " wins!");
        roll.setEnabled(false);
    }

    // Network mode: the button is only active on your own turn.
    public void setRollEnabled(boolean enabled) {
        roll.setEnabled(enabled);
    }

    // Network mode: the same button reads "Start game" in the lobby, "Roll dice" afterwards.
    public void setButtonText(String text) {
        roll.setText(text);
    }

    // Free text in the turn line, for the lobby and for connection messages.
    public void showStatus(String text, Color color) {
        turn.setText(text);
        turn.setForeground(color);
    }

    private static class DiceView extends JPanel {

        private int value;

        DiceView() {
            setOpaque(false);
            setPreferredSize(new Dimension(44, 44));
            setToolTipText("Waiting for the first roll");
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRoundRect(1, 1, 40, 40, 10, 10);
            g.setColor(new Color(166, 175, 151));
            g.drawRoundRect(1, 1, 40, 40, 10, 10);
            g.setColor(new Color(48, 65, 54));
            if (value % 2 == 1) {
                g.fillOval(18, 18, 7, 7);
            }
            if (value >= 2) {
                g.fillOval(8, 8, 7, 7);
                g.fillOval(28, 28, 7, 7);
            }
            if (value >= 4) {
                g.fillOval(28, 8, 7, 7);
                g.fillOval(8, 28, 7, 7);
            }
            if (value == 6) {
                g.fillOval(8, 18, 7, 7);
                g.fillOval(28, 18, 7, 7);
            }
            g.dispose();
        }
    }
}
