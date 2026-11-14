package team7.service;

import java.util.Random;

//Generate dice values
public class DiceService {
    //Let's randomly generate values from 1 to 6
    private final Random random;

    //Create a dice service
    public DiceService() {
        this.random = new Random();
    }

    //Rolls a dice and return a random number from 1 to 6
    public int roll() {
        return random.nextInt(6) + 1;
    }
}