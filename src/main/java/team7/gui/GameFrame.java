package team7.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import team7.model.Board;
import team7.model.GameState;
import team7.model.Ladder;
import team7.model.Player;
import team7.model.Snake;
import team7.model.TurnEvent;
import team7.service.GameService;


public class GameFrame extends JFrame {

    // The board always contains 100 squares.

    private static final int BOARD_SIZE = Board.GRID_SIZE; //changed 10 to receive grid size from Board model

    // Each button represents one square from 1 to 100.
        private final JButton[] spaces = new JButton[101];

    //This array is used only for displaying arrows and information.
        //The real game rules are now inside Board and GameService.

        private final int[] boardEvents = new int[101];

    // Dice symbols used by the professor's original GUI.
        private final String[] diceIcons = {
                "⚀", "⚁", "⚂", "⚃", "⚄", "⚅"
        };

        /*
     * New game logic object.
     *
     * GameFrame displays the result,
     * but GameService calculates the rules.
     */
        private final GameService gameService;

    // GUI components
        private JLabel statusLabel;
        private JLabel diceLabel;
        private JButton rollButton;
        private JTextArea infoTextArea;
        private JTextArea chatTextArea;
        private JTextField chatInputField;

        // [Module 5/8 - Eya] Connection bar + network behind the chat above.
        private ChatPanel chatNetwork;

    //Creates the game window.
        public GameFrame() {

        gameService = new GameService();

        gameService.addPlayer(
                new Player("Player 1", "blue")
        );

        gameService.addPlayer(
                new Player("Player 2", "red")
        );

        gameService.startGame();

        setTitle("[Team7] 뱀과 사다리 보드게임");
        setSize(1100, 900);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        setupBoardEvents();

        // Create the 10x10 board.
        JPanel boardPanel =
                new JPanel(new GridLayout(
                        BOARD_SIZE,
                        BOARD_SIZE
                ));

        createBoardUI(boardPanel);

        add(boardPanel, BorderLayout.CENTER);

        // Create the right information panel.
        JPanel rightPanel =
                createRightInfoPanel();

        add(rightPanel, BorderLayout.EAST);

        // Create the bottom dice and chat panel.
        JPanel bottomPanel =
                createBottomControlPanel();

        add(bottomPanel, BorderLayout.SOUTH);

        // Display players at their initial positions.
        updatePlayerUI();

        setLocationRelativeTo(null);
        setVisible(true);
        }

        private void setupBoardEvents() {

        Board board = gameService.getBoard();

        //A ladder moves a player from a lower square to a higher square.
        for (Ladder ladder : board.getLadders()) {
                boardEvents[ladder.getBottom()] =
                ladder.getTop();
        }

        //A snake moves a player from a higher square to a lower square.
        for (Snake snake : board.getSnakes()) {
                boardEvents[snake.getHead()] =
                snake.getTail();
        }
        }

    //Creates the 100 buttons in the zigzag order.
        private void createBoardUI(JPanel panel) {

        for (int row = BOARD_SIZE - 1;
                row >= 0;
                row--) {
                //Odd rows are created from left to right.
                //Even rows are created from right to left.
                boolean leftToRight = row % 2 == 1;
                
                createBoardRow(panel, row, leftToRight);
                }
        }
// Create one row of the board,
//this method calculates the starting column, ending column, and direction
private void createBoardRow(JPanel panel, int row, boolean leftToRight){
        int startColumn;
        int endColumn;
        int step;

        if(leftToRight) {
                startColumn = 0;
                endColumn = BOARD_SIZE;
                step = 1;
        } else {
                startColumn = BOARD_SIZE - 1;
                endColumn = -1;
                step = -1;
        }

        for(int col = startColumn; col != endColumn; col += step) {
                int number = row * BOARD_SIZE + col + 1;
                makeBoardButton(panel, number);
        }
}


    //Creates one board square.
        private void makeBoardButton(JPanel panel, int number) {
        spaces[number] =
                new JButton(String.valueOf(number));

        spaces[number].setFont(
                new Font(
                        "Arial",
                        Font.BOLD,
                        12
                )
        );

        spaces[number].setForeground(
                Color.DARK_GRAY
        );

        /*
         * The square color depends on whether
         * it contains a snake or a ladder.
         */
        if (boardEvents[number] > 0) {

                if (boardEvents[number] > number) {

                // Ladder square.
                spaces[number].setBackground(
                        new Color(220, 245, 220)
                );

                spaces[number].setText(
                        number + " ▲"
                );

                } else {

                // Snake square.
                spaces[number].setBackground(
                        new Color(255, 230, 200)
                );

                spaces[number].setText(
                        number + " ▼"
                );
                }

        } else {

            // Normal square.
                spaces[number].setBackground(
                        Color.WHITE
                );
        }

        panel.add(spaces[number]);
}

//Creates the right-side information panel.
        private JPanel createRightInfoPanel() {

        JPanel panel =
                new JPanel(new BorderLayout());

        panel.setBorder(
                BorderFactory.createTitledBorder(
                        " 뱀▼ & 사다리▲ 위치 안내"
                )
        );

        panel.setPreferredSize(
                new Dimension(280, 0)
        );

        infoTextArea = new JTextArea();
        infoTextArea.setEditable(false);
        infoTextArea.setFont(
                new Font(
                        "맑은 고딕",
                        Font.PLAIN,
                        15
                )
        );

        infoTextArea.setBackground(
                new Color(250, 250, 250)
        );

        refreshInfoPanelText();

        JScrollPane scrollPane =
                new JScrollPane(infoTextArea);

        panel.add(
                scrollPane,
                BorderLayout.CENTER
        );

        return panel;
        }

//Creates the text shown in the right information panel. One loop checks every board square
//If the destination is higher, it is a ladder
//If the destinanion is lower, it is a snake
        private void refreshInfoPanelText() {
                StringBuilder ladderText = new StringBuilder();
                StringBuilder snakeText = new StringBuilder();

                //Check both snakes and ladders
                for (int number = Board.FIRST_SQUARE; number <= Board.LAST_SQUARE; number++) {
                int destination = boardEvents[number];
                
                if (destination > number) {
                        ladderText.append(String.format("%2d번 -> %2d번 칸으로 Up ↑\n", number, destination));
                } else if (destination > 0 && destination < number) {
                        snakeText.append(String.format("%2d번 -> %2d번 칸으로 Down ↓\n", number, destination));
                }
        }

                StringBuilder result = new StringBuilder();
                appendInfoSection(result, "[사다리 리스트]", ladderText);
                result.append("\n");
                appendInfoSection(result, "[뱀 리스트]", snakeText);

                infoTextArea.setText(result.toString());
        }
//Add one formatted section to the information panel
        private void appendInfoSection(StringBuilder result, String title, StringBuilder content) {
                result.append("=======================\n");
                result.append(" ").append(title).append("\n");
                result.append("=======================\n");

                if (content.length() == 0) {result.append("No entries\n");
                } else {result.append(content);}
}


    /**
     * Creates the professor's bottom control area
     * and the local chat window.
     */
    private JPanel createBottomControlPanel() {

        JPanel mainBottomPanel =
                new JPanel(new BorderLayout());

        mainBottomPanel.setBorder(
                BorderFactory.createEmptyBorder(
                        10,
                        20,
                        10,
                        20
                )
        );

        mainBottomPanel.setBackground(
                new Color(245, 245, 245)
        );

        // Status message.
        statusLabel =
                new JLabel(
                        gameService.getCurrentPlayer().getName() + "'s turn. Roll the dice!"
                );

        statusLabel.setFont(
                new Font(
                        "맑은 고딕",
                        Font.BOLD,
                        15
                )
        );

        statusLabel.setForeground(
                getPlayerColor(gameService.getCurrentPlayer().getColor())
        );

        mainBottomPanel.add(
                statusLabel,
                BorderLayout.NORTH
        );

        // Dice area.
        JPanel diceControlPanel =
                new JPanel(
                        new FlowLayout(
                                FlowLayout.CENTER,
                                20,
                                5
                        )
                );

        diceControlPanel.setOpaque(false);

        diceLabel =
                new JLabel(
                        "🎲",
                        SwingConstants.CENTER
                );

        diceLabel.setFont(
                new Font(
                        "Segoe UI Symbol",
                        Font.PLAIN,
                        55
                )
        );

        rollButton =
                new JButton("주사위 굴리기");

        rollButton.setFont(
                new Font(
                        "맑은 고딕",
                        Font.BOLD,
                        16
                )
        );

        rollButton.setPreferredSize(
                new Dimension(140, 45)
        );

        /*
         * The professor's button remains.
         * Only the method called by the button is changed.
         */
        rollButton.addActionListener(
                event -> handleDiceRoll()
        );

        diceControlPanel.add(diceLabel);
        diceControlPanel.add(rollButton);

        mainBottomPanel.add(
                diceControlPanel,
                BorderLayout.CENTER
        );

        // Chat panel.
        JPanel chatPanel =
                new JPanel(new BorderLayout());

        chatPanel.setBorder(
                BorderFactory.createTitledBorder(
                        ">>> 실시간 채팅창 <<<"
                )
        );

        chatPanel.setPreferredSize(
                new Dimension(0, 150)
        );

        chatTextArea = new JTextArea();
        chatTextArea.setEditable(false);
        chatTextArea.setBackground(Color.WHITE);

        JScrollPane chatScroll =
                new JScrollPane(chatTextArea);

        chatInputPanel(chatPanel);

        // [Module 5 - Eya] Connection bar above the existing chat log.
        chatNetwork = new ChatPanel(
                chatTextArea,
                chatInputField,
                gameService.getCurrentPlayer().getName()
        );

        chatPanel.add(
                chatNetwork,
                BorderLayout.NORTH
        );

        chatPanel.add(
                chatScroll,
                BorderLayout.CENTER
        );

        mainBottomPanel.add(
                chatPanel,
                BorderLayout.SOUTH
        );

        return mainBottomPanel;
    }

    /**
     * Creates the chat input field and send button.
     */
    private void chatInputPanel(JPanel chatPanel) {

        chatInputField =
                new JTextField();

        JButton sendButton =
                new JButton("전송");

        JPanel inputPanel =
                new JPanel(new BorderLayout());

        ActionListener sendListener =
                new ActionListener() {

                    @Override
                    public void actionPerformed(
                            ActionEvent event
                    ) {
                        executeSendMessage();
                    }
                };

        chatInputField.addActionListener(
                sendListener
        );

        sendButton.addActionListener(
                sendListener
        );

        inputPanel.add(
                chatInputField,
                BorderLayout.CENTER
        );

        inputPanel.add(
                sendButton,
                BorderLayout.EAST
        );

        chatPanel.add(
                inputPanel,
                BorderLayout.SOUTH
        );
    }

    /**
     * Executes one complete turn.
     *
     * The old professor code calculated:
     * - dice value;
     * - new position;
     * - snake and ladder events;
     * - winner.
     *
     * Now GameService performs these rules.
     * GameFrame only displays the result.
     */
    private void handleDiceRoll() {

        if (gameService.getState()
                != GameState.PLAYING) {
            return;
        }

        GameService.TurnResult result =
                gameService.playTurn();

        /*
         * Update the dice symbol.
         */
        diceLabel.setText(
                diceIcons[result.diceValue() - 1]
        );

        /*
         * Update all board buttons.
         */
        updatePlayerUI();

        String logMessage =
                result.playerName()
                + " rolled "
                + result.diceValue()
                + " : "
                + result.oldPosition()
                + " -> "
                + result.finalPosition();

        if (result.eventType() == TurnEvent.LADDER) {
            logMessage +=
                    " | 사다리를 타고 올라갔습니다!";
        }

        if (result.eventType() == TurnEvent.SNAKE) {
            logMessage +=
                    " | 뱀을 만나 내려갔습니다!";
        }

        if (result.eventType() == TurnEvent.OVERSHOOT) {
            logMessage +=
                    " | 100을 넘어서 이동하지 못했습니다.";
        }

        /*
         * Check the victory condition.
         */
        if (result.gameState()
                == GameState.FINISHED) {

            statusLabel.setText(
                    "🎉 "
                    + gameService.getWinner().getName()
                    + " wins!"
            );

            statusLabel.setForeground(
                    Color.RED
            );

            rollButton.setEnabled(false);

            appendChatLog(
                    "🎉 "
                    + gameService.getWinner().getName()
                    + " has won the game!"
            );

            List<Player> ranking = gameService.getRanking();
            for(int i = 0; i < ranking.size(); i++){
                appendChatLog(
                    (i+1) + ". " + ranking.get(i).getName()
                );
            }
            

            return;
        }

        if(result.finalPosition() == Board.LAST_SQUARE){
            int place = gameService.getRanking().size();

            appendChatLog(
                result.playerName()
                + " finished in place "
                + place
                + "!"
            );
        }

        /*
         * GameService has already moved
         * to the next player's turn.
         */
        Player nextPlayer =
                gameService.getCurrentPlayer();

        statusLabel.setText(
                logMessage
                + " | Next: "
                + nextPlayer.getName()
        );

        statusLabel.setForeground(
                getPlayerColor(
                        nextPlayer.getColor()
                )
        );
    }

    /**
     * Synchronizes the buttons with the current positions
     * of all players.
     */
    private void updatePlayerUI() {

        /*
         * First restore every square
         * to its original board appearance.
         */
        for (int number = 1;
             number <= 100;
             number++) {

            if (boardEvents[number] > 0) {

                if (boardEvents[number] > number) {
                    spaces[number].setBackground(
                            new Color(220, 245, 220)
                    );

                    spaces[number].setText(
                            number + " ▲"
                    );

                } else {
                    spaces[number].setBackground(
                            new Color(255, 230, 200)
                    );

                    spaces[number].setText(
                            number + " ▼"
                    );
                }

            } else {
                spaces[number].setBackground(
                        Color.WHITE
                );

                spaces[number].setText(
                        String.valueOf(number)
                );
            }
        }

        List<Player> players =
                gameService.getPlayers();

        /*
         * Add player labels to their squares.
         * This version supports any number of players; colors are the limit
         */
        for (int number = 1;
             number <= 100;
             number++) {

            StringBuilder playersOnSquare =
                    new StringBuilder();

            int playerCount = 0;
            Player singlePlayer = null;

            for (int index = 0;
                 index < players.size();
                 index++) {

                Player player =
                        players.get(index);

                if (player.getPosition() == number) {

                    if (playerCount > 0) {
                        playersOnSquare.append(", ");
                    }

                    playersOnSquare.append(
                            "P" + (index + 1)
                    );

                    playerCount++;
                    singlePlayer = player;
                }
            }

            if (playerCount == 1) {

                spaces[number].setBackground(
                        getPlayerColor(
                                singlePlayer.getColor()
                        )
                );

                spaces[number].setText(
                        number
                        + " ["
                        + playersOnSquare
                        + "]"
                );

            } else if (playerCount > 1) {

                // Purple means that players share one square.
                spaces[number].setBackground(
                        new Color(180, 150, 255)
                );

                spaces[number].setText(
                        number
                        + " ["
                        + playersOnSquare
                        + "]"
                );
            }
        }
    }

    /**
     * Converts a player's color name into a Color object.
     */
    private Color getPlayerColor(String color) {

        if (color == null) {
            return Color.GRAY;
        }

        return switch (color.toLowerCase()) {
            case "blue" ->
                    new Color(135, 206, 250);

            case "red" ->
                    new Color(255, 182, 193);

            case "green" ->
                    new Color(150, 210, 160);

            case "yellow" ->
                    new Color(245, 210, 100);

            default ->
                    Color.GRAY;
        };
    }

    /**
     * Sends a local chat message.
     *
     * At this stage the message appears only
     * in the current window.
     */
    private void executeSendMessage() {

        String text =
                chatInputField.getText().trim();

        /*
         * [Module 8 - Eya] While connected, send over the network instead.
         * Offline, this is skipped and the local chat below runs as before.
         */
        if (!text.isEmpty()
                && chatNetwork != null
                && chatNetwork.isConnected()) {

            chatNetwork.send(text);
            chatInputField.setText("");
            return;
        }

        if (!text.isEmpty()) {

            Player currentPlayer =
                    gameService.getCurrentPlayer();

            String sender =
                    currentPlayer == null
                            ? "Player"
                            : currentPlayer.getName();

            appendChatLog(
                    "[" + sender + "]: " + text
            );

            chatInputField.setText("");
        }
    }

    /**
     * Adds a new line to the chat.
     */
    public void appendChatLog(String message) {

        chatTextArea.append(
                message + "\n"
        );

        chatTextArea.setCaretPosition(
                chatTextArea.getDocument().getLength()
        );
    }

    /**
     * Program entry point.
     */
    public static void main(String[] args) {

        SwingUtilities.invokeLater(
                () -> new GameFrame()
        );
    }
}