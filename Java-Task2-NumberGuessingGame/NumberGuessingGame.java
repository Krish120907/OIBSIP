import java.util.ArrayList;
import java.util.Random;
import java.util.Scanner;

public class NumberGuessingGame {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        Random rand = new Random();
        ArrayList<String> roundHistory = new ArrayList<>();

        int round = 1;
        boolean playAgain = true;

        System.out.println("=== Number Guessing Game ===");

        while (playAgain) {
            System.out.println("\nChoose difficulty:");
            System.out.println("1. Easy (1-50, 10 attempts)");
            System.out.println("2. Medium (1-100, 7 attempts)");
            System.out.println("3. Hard (1-200, 5 attempts)");
            System.out.print("Choice (default 2): ");

            int maxNum = 100;
            int maxAttempts = 7;

            String diffInput = sc.nextLine().trim();
            if (diffInput.equals("1")) {
                maxNum = 50;
                maxAttempts = 10;
            } else if (diffInput.equals("3")) {
                maxNum = 200;
                maxAttempts = 5;
            }

            int target = rand.nextInt(maxNum) + 1;
            int attempts = 0;
            boolean won = false;

            System.out.println("\nRound " + round + ": Guess a number between 1 and " + maxNum + ".");

            while (attempts < maxAttempts) {
                System.out.print("Attempt " + (attempts + 1) + "/" + maxAttempts + " - Enter your guess: ");
                String line = sc.nextLine().trim();

                int guess;
                try {
                    guess = Integer.parseInt(line);
                } catch (NumberFormatException e) {
                    System.out.println("Please enter a valid number.");
                    continue;
                }

                attempts++;

                if (guess > target) {
                    System.out.println("Too High!");
                } else if (guess < target) {
                    System.out.println("Too Low!");
                } else {
                    System.out.println("Correct! You got it in " + attempts + " attempts.");
                    won = true;
                    break;
                }
            }

            if (won) {
                roundHistory.add("Round " + round + " - guessed in " + attempts + " attempts");
            } else {
                System.out.println("You Lost! The number was " + target + ".");
                roundHistory.add("Round " + round + " - lost (number was " + target + ")");
            }

            System.out.print("\nPlay again? (y/n): ");
            String ans = sc.nextLine().trim().toLowerCase();
            playAgain = ans.equals("y") || ans.equals("yes");
            round++;
        }

        System.out.println("\n--- Game Summary ---");
        for (String s : roundHistory) {
            System.out.println(s);
        }
        sc.close();
    }
}
