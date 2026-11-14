package team7;

import javax.swing.SwingUtilities;
import team7.service.BoardEventService;

public class Main {
    public static void main(String[] args){
        SwingUtilities.invokelater(() -> new BoardEventService());
    }
}