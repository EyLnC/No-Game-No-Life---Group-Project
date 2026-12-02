package team7.gui;

import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import team7.net.GameClient;
import team7.net.ServerMessageListener;
import team7.service.GameService;

/**
 * Owns the window and the public entry points used by Main.
 */
public class GameFrame extends JFrame implements ServerMessageListener {

    private final GameView view;
    private final SwingGameController controller;

    public GameFrame() {
        this(SwingGameController.createLocalGame());
    }

    public static GameFrame forNetwork() {
        return new GameFrame(null);
    }

    private GameFrame(GameService localGame) {
        super("Team 7 · Snakes & Ladders");

        view = new GameView(
                localGame != null,
                this::openTurn,
                this::roll,
                this::start,
                this::chat,
                this::back
        );

        controller = new SwingGameController(this, view, localGame);

        setContentPane(view);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(940, 720));
        setSize(1120, 820);
        setLocationRelativeTo(null);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                controller.close();
            }
        });

        controller.initialize();
        setVisible(localGame != null);
    }

    public void attach(GameClient client, String nickname) {
        attach(client, nickname, "");
    }

    public void attach(
            GameClient client,
            String nickname,
            String color) {

        controller.attach(client, nickname, color);
        setVisible(true);
    }

    public void setJoinRetry(Runnable retry) {
        controller.setJoinRetry(retry);
    }

    public void showShareAddress(String address) {
        view.lobby.setAddress("Friends join with " + address);
        appendChatLog("You are hosting. Others join with: " + address);
    }

    public void appendChatLog(String message) {
        view.chat.appendMessage(message);
    }

    public void cancelConnection() {
        controller.close();
        dispose();
    }

    private void openTurn() {
        controller.openTurn();
    }

    private void roll() {
        controller.roll();
    }

    private void start() {
        controller.start();
    }

    private void chat(String text) {
        controller.chat(text);
    }

    private void back() {
        controller.back();
    }

    @Override
    public void onServerMessage(String line) {
        SwingUtilities.invokeLater(() -> controller.receive(line));
    }

    @Override
    public void onDisconnected() {
        SwingUtilities.invokeLater(controller::disconnected);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(GameFrame::new);
    }
}
