package team7.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

// Shared appearance for the setup, lobby, and dice screens.
final class Ui {

    static final Color PAPER = new Color(249, 246, 234);
    static final Color INK = new Color(48, 65, 54);
    static final Color GREEN = new Color(52, 83, 63);

    static JPanel panel() {
        JPanel panel = new JPanel();
        panel.setBackground(PAPER);
        return panel;
    }

    static JPanel stack() {
        JPanel panel = panel();
        panel.setLayout(
                new BoxLayout(panel, BoxLayout.Y_AXIS)
        );
        panel.setBorder(
                new EmptyBorder(25, 25, 25, 25)
        );
        return panel;
    }

    static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Serif", Font.BOLD, 32));
        label.setForeground(INK);
        return label;
    }

    static JButton button(String text) {
        JButton button = new JButton(text);

        button.setBackground(GREEN);
        button.setForeground(Color.WHITE);
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setBorder(
                new EmptyBorder(12, 18, 12, 18)
        );

        return button;
    }

    static void gap(JPanel panel) {
        panel.add(Box.createVerticalStrut(14));
    }

    // Reuse the existing board's pawn drawing.
    static Icon pawn(String color) {
        return new Icon() {

            @Override
            public int getIconWidth() {
                return 52;
            }

            @Override
            public int getIconHeight() {
                return 55;
            }

            @Override
            public void paintIcon(
                    Component component,
                    Graphics graphics,
                    int x,
                    int y) {

                Graphics2D g
                        = (Graphics2D) graphics.create();

                g.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                BoardPanel.drawPawn(
                        g,
                        x + 26,
                        y + 27,
                        46,
                        BoardPanel.playerColor(color)
                );

                g.dispose();
            }
        };
    }
}
