package team7.model;

//Represents one player in the game, stores inly player data
public class Player{
    //Player name
    private final String name;

    //Color of the player
    private final String color;

    //The player's current position(the game starts from square 1)
    private int position;

    //Let's create a new player
    public Player(String name, String color) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Player name cannot be empty!");
        }

        this.name = name;
        this.color = color;
        this.position = 1;
    }

    public String getName(){
        return name;
    }
    public String getColor(){
        return color;
    }
    public int getPosition(){
        return position;
    }

    //Let's change the player's position(range 1 to 100)
    public void moveTo(int newPosition) {
        if(newPosition < 1 || newPosition > 100) {
            throw new IllegalArgumentException("Position must be between 1 ~ 100");
        }

        this.position = newPosition;
    }
}