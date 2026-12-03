package team7.gui;

import java.awt.GridBagLayout;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import team7.model.Player;
import team7.service.GameService;

// Waiting screen, updated from the server's player roster.
public class LobbyPanel extends JPanel {

    private final JPanel roster = Ui.stack();

    private final JLabel status
            = new JLabel("Connecting…");

    private final JLabel address
            = new JLabel(" ");

    private final JButton start
            = Ui.button("Start match →");

    public LobbyPanel(Runnable onStart) {
        super(new GridBagLayout());

        setBackground(Ui.PAPER);

        JPanel box = Ui.stack();

        box.add(
                Ui.title("Gather around the table.")
        );
        Ui.gap(box);

        box.add(address);
        box.add(roster);
        box.add(status);
        Ui.gap(box);
        box.add(start);

        add(box);

        start.setEnabled(false);

        start.addActionListener(event -> {
            start.setEnabled(false);
            onStart.run();
        });
    }

    public void setAddress(String value) {
        address.setText(value);
    }

    public void update(
            List<Player> players,
            String me) {

        roster.removeAll();

        // The first remaining joined player is the host.
        String host = players.isEmpty()
                ? ""
                : players.get(0).getName();

        for (Player player : players) {
            String text = player.getName();

            if (player.getName().equals(me)) {
                text += " · YOU";
            }

            if (player.getName().equals(host)) {
                text += " · HOST";
            }

            roster.add(
                    new JLabel(
                            text,
                            Ui.pawn(player.getColor()),
                            JLabel.LEFT
                    )
            );
        }

        boolean mine
                = me != null && me.equals(host);

        status.setText(
                players.size()
                + " / " + GameService.DEFAULT_MAX_PLAYERS + "players · "
                + (mine
                        ? "Start once everyone has joined."
                        : "Waiting for the host.")
        );

        start.setEnabled(
                mine && players.size() >= 2
        );

        roster.revalidate();
        roster.repaint();
    }

    public void disconnected() {
        start.setEnabled(false);
        status.setText(
                "Disconnected from the server."
        );
    }
}
