package team7.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

// Displays messages and passes submitted text to the owning window.
public class ChatPanel extends JPanel {

    private final JTextArea messages = new JTextArea(6, 20);
    private final JTextField input = new JTextField();
    private final Consumer<String> onSend;

    public ChatPanel(Consumer<String> onSend) {
        this.onSend = onSend;
        setLayout(new BorderLayout(8, 10));
        setBackground(new Color(249, 246, 234));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(215, 216, 199)),
                new EmptyBorder(12, 12, 12, 12)));

        JLabel title = new JLabel("Chat");
        title.setFont(new Font("SansSerif", Font.BOLD, 16));
        title.setForeground(new Color(48, 65, 54));
        add(title, BorderLayout.NORTH);

        messages.setEditable(false);
        messages.setLineWrap(true);
        messages.setWrapStyleWord(true);
        messages.setFont(new Font("SansSerif", Font.PLAIN, 13));
        messages.setBackground(getBackground());
        messages.setForeground(new Color(48, 65, 54));
        JScrollPane scroll = new JScrollPane(messages);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        add(scroll, BorderLayout.CENTER);

        JPanel entry = new JPanel(new BorderLayout(7, 0));
        entry.setOpaque(false);
        input.setFont(new Font("SansSerif", Font.PLAIN, 13));
        input.setToolTipText("Type a message and press Enter");
        input.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(190, 195, 179)),
                new EmptyBorder(8, 8, 8, 8)));
        JButton send = new JButton("Send");
        send.setFont(new Font("SansSerif", Font.BOLD, 12));
        send.setBackground(new Color(52, 83, 63));
        send.setForeground(Color.WHITE);
        send.setOpaque(true);
        send.setBorder(new EmptyBorder(8, 12, 8, 12));
        send.addActionListener(event -> submit());
        input.addActionListener(event -> submit());
        entry.add(input, BorderLayout.CENTER);
        entry.add(send, BorderLayout.EAST);
        add(entry, BorderLayout.SOUTH);
    }

    private void submit() {
        String text = input.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        onSend.accept(text);
        input.setText("");
    }

    // A network receiver can also call this safely later.
    public void appendMessage(String message) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> appendMessage(message));
            return;
        }
        messages.append(message + "\n");
        messages.setCaretPosition(messages.getDocument().getLength());
    }
}
