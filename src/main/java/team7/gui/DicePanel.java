package team7.gui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

// Large dice screen. The server supplies the actual result.
public class DicePanel extends JPanel {

    private final JLabel title
            = Ui.title("Your turn.");

    private final JLabel detail
            = new JLabel(
                    "A new turn. A little possibility."
            );

    private final JButton roll
            = Ui.button("Roll dice →");

    private final JButton back
            = Ui.button("Continue to board →");

    private final Die die = new Die();

    private final Timer animation;

    private boolean waiting;
    private boolean result;

    public DicePanel(
            Runnable onRoll,
            Runnable onBack) {

        super(new GridBagLayout());
        setBackground(Ui.PAPER);

        JPanel box = Ui.stack();

        box.add(title);
        Ui.gap(box);
        box.add(detail);
        box.add(die);
        box.add(roll);
        Ui.gap(box);
        box.add(back);

        add(box);

        // Rotate while waiting for the server response.
        animation = new Timer(50, event -> {
            die.angle += 0.16;
            die.repaint();
        });

        roll.addActionListener(event -> {
            if (waiting) {
                return;
            }

            waiting = true;
            roll.setEnabled(false);
            animation.start();

            onRoll.run();
        });

        back.addActionListener(
                event -> onBack.run()
        );
    }

    public void ready(String name, boolean mine) {
        stop();

        result = false;

        die.value = 0;
        die.angle = -0.10;
        die.repaint();

        title.setText(
                mine
                        ? "Your turn."
                        : name + " is playing."
        );

        detail.setText(
                mine
                        ? "Roll the dice to move your pawn."
                        : "Waiting for their roll…"
        );

        roll.setVisible(true);
        roll.setEnabled(mine);
        back.setEnabled(true);
    }

    public void updateTurn(
            String name,
            boolean mine) {

        // Keep the last result visible until the user returns.
        if (!result && !waiting) {
            ready(name, mine);
        }
    }

    public void rolled(
            String name,
            int value,
            int from,
            int to,
            String event) {

        stop();

        result = true;

        die.value = value;
        die.angle = -0.10;
        die.repaint();

        title.setText(
                name + " rolled " + value + "."
        );

        detail.setText(
                "Square "
                + from
                + " → "
                + to
                + " · "
                + event.toLowerCase()
        );

        roll.setVisible(false);
        back.setEnabled(true);
    }

    public void unavailable() {
        stop();

        result = true;

        roll.setEnabled(false);

        title.setText("Connection lost.");

        detail.setText(
                "Return to the board to see the connection message."
        );

        back.setEnabled(true);
    }

    public void stop() {
        animation.stop();
        waiting = false;
    }

    private static class Die extends JPanel {

        private int value;
        private double angle;

        Die() {
            setOpaque(false);

            setPreferredSize(
                    new Dimension(320, 300)
            );
        }

        @Override
        protected void paintComponent(
                Graphics graphics) {

            super.paintComponent(graphics);

            Graphics2D g
                    = (Graphics2D) graphics.create();

            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g.translate(
                    getWidth() / 2.0,
                    getHeight() / 2.0
            );

            g.rotate(angle);

            // Shadow.
            g.setColor(
                    new Color(182, 174, 147)
            );

            g.fillRoundRect(
                    -79, -73,
                    180, 180,
                    34, 34
            );

            // Front face.
            g.setColor(
                    new Color(242, 237, 218)
            );

            g.fillRoundRect(
                    -90, -90,
                    180, 180,
                    34, 34
            );

            g.setColor(Ui.INK);

            if (value % 2 == 1) {
                dot(g, 0, 0);
            }

            if (value >= 2) {
                dot(g, -47, -47);
                dot(g, 47, 47);
            }

            if (value >= 4) {
                dot(g, 47, -47);
                dot(g, -47, 47);
            }

            if (value == 6) {
                dot(g, -47, 0);
                dot(g, 47, 0);
            }

            g.dispose();
        }

        private void dot(
                Graphics2D g,
                int x,
                int y) {

            g.fillOval(
                    x - 12,
                    y - 12,
                    24,
                    24
            );
        }
    }
}
