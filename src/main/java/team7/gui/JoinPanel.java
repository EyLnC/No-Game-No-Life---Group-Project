package team7.gui;

import java.awt.GridBagLayout;
import java.util.function.Consumer;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;

import team7.model.PawnColor;
import team7.net.Protocol;

// Setup screen shown before joining the lobby.
public class JoinPanel extends JPanel {

    public record Settings(
            String mode,
            String name,
            String color,
            String host,
            int port) {

    }

    // Only network play is offered.
    private final JComboBox<String> mode
            = new JComboBox<>(
                    new String[]{
                        "Host a game",
                        "Join a game"
                    }
            );

    private final JTextField name
            = new JTextField("", 18);

    private final JTextField host
            = new JTextField("localhost", 18);

    private final JTextField port
            = new JTextField("5050", 6);

    private final JButton enter
            = Ui.button("Take a seat →");

    private final JLabel status
            = new JLabel("Choose your name and pawn.");

    private String color = PawnColor.values()[0].id();

    public JoinPanel(Consumer<Settings> onEnter) {
        super(new GridBagLayout());

        setBackground(Ui.PAPER);

        JPanel form = Ui.stack();

        form.add(Ui.title("Snakes & Ladders"));

        Ui.gap(form);

        form.add(
                new JLabel("A little luck. Good company.")
        );

        Ui.gap(form);

        form.add(mode);

        Ui.gap(form);

        form.add(new JLabel("Your name"));
        form.add(name);

        Ui.gap(form);

        form.add(new JLabel("Choose your pawn"));

        JPanel pawns = Ui.panel();
        ButtonGroup group = new ButtonGroup();

        for (PawnColor pawn : PawnColor.values()) {
            String option = pawn.id();    
            JToggleButton button
                    = new JToggleButton(
                            option,
                            Ui.pawn(option)
                    );

            button.setSelected(
                    option.equals(color)
            );

            button.addActionListener(
                    event -> color = option
            );

            group.add(button);
            pawns.add(button);
        }

        form.add(pawns);

        Ui.gap(form);

        form.add(
                new JLabel(
                        "Host IP — only needed when joining"
                )
        );

        form.add(host);

        Ui.gap(form);

        form.add(new JLabel("Server port"));
        form.add(port);

        Ui.gap(form);

        form.add(enter);

        Ui.gap(form);

        form.add(status);

        add(form);

        mode.addActionListener(
                event -> updateFields()
        );

        updateFields();

        enter.addActionListener(event -> {
            try {
                String nickname
                        = name.getText().trim();

                if (nickname.isEmpty()
                        || nickname.codePointCount(0, nickname.length()) > Protocol.MAX_NAME_LENGTH
                        || nickname.matches(
                                ".*[|,:\\r\\n].*"
                        )) {

                    throw new IllegalArgumentException(
                            "Use 1-" + Protocol.MAX_NAME_LENGTH + " characters without | , or :."
                    );
                }

                int number
                        = Integer.parseInt(
                                port.getText().trim()
                        );

                if (number < 1 || number > 65535) {
                    throw new IllegalArgumentException(
                            "Use a port from 1 to 65535."
                    );
                }

                boolean joining
                        = mode.getSelectedIndex() == 1;

                String address
                        = joining
                                ? host.getText().trim()
                                : "localhost";

                if (joining && address.isEmpty()) {
                    throw new IllegalArgumentException(
                            "Enter the host's IP address."
                    );
                }

                onEnter.accept(
                        new Settings(
                                (String) mode.getSelectedItem(),
                                nickname,
                                color,
                                address,
                                number
                        )
                );

            } catch (NumberFormatException exception) {
                busy(
                        false,
                        "Enter a numeric port, for example 5050."
                );

            } catch (IllegalArgumentException exception) {
                busy(false, exception.getMessage());
            }
        });
    }

    private void updateFields() {
        // Name and port remain editable in both modes.
        name.setEnabled(true);
        port.setEnabled(true);

        // Hosting automatically connects to localhost.
        host.setEnabled(
                mode.getSelectedIndex() == 1
        );
    }

    public void busy(
            boolean busy,
            String message) {

        enter.setEnabled(!busy);
        status.setText(message);
    }
}
