import java.util.ArrayList;
import java.util.Scanner;

public class ATM {
    private Bank bank;
    private Scanner sc;

    public ATM(Bank bank) {
        this.bank = bank;
        this.sc = new Scanner(System.in);
    }

    public void start() {
        System.out.println("=== Welcome to ATM ===");
        Account currentAccount = login();
        if (currentAccount == null) {
            System.out.println("Too many failed attempts. Access denied.");
            return;
        }

        System.out.println("\nHello, " + currentAccount.getHolderName() + "!");
        boolean running = true;

        while (running) {
            System.out.println("\n--- Menu ---");
            System.out.println("1. Transaction History");
            System.out.println("2. Withdraw");
            System.out.println("3. Deposit");
            System.out.println("4. Transfer");
            System.out.println("5. Quit");
            System.out.println("Current Balance: Rs. " + String.format("%.2f", currentAccount.getBalance()));
            System.out.print("Choose option: ");

            String choice = sc.nextLine().trim();
            switch (choice) {
                case "1":
                    showHistory(currentAccount);
                    break;
                case "2":
                    handleWithdraw(currentAccount);
                    break;
                case "3":
                    handleDeposit(currentAccount);
                    break;
                case "4":
                    handleTransfer(currentAccount);
                    break;
                case "5":
                    System.out.println("Thank you for using the ATM. Goodbye!");
                    running = false;
                    break;
                default:
                    System.out.println("Invalid option. Try again.");
            }
        }
    }

    private Account login() {
        int attempts = 0;
        while (attempts < 3) {
            System.out.print("Enter User ID: ");
            String userId = sc.nextLine().trim();
            System.out.print("Enter PIN: ");
            String pin = sc.nextLine().trim();

            Account acc = bank.authenticate(userId, pin);
            if (acc != null) {
                return acc;
            }
            attempts++;
            System.out.println("Invalid User ID or PIN. Attempts left: " + (3 - attempts));
        }
        return null;
    }

    private void showHistory(Account acc) {
        ArrayList<Transaction> list = acc.getHistory();
        if (list.isEmpty()) {
            System.out.println("No transactions yet.");
            return;
        }
        System.out.println("\n--- Transaction History ---");
        for (Transaction t : list) {
            System.out.println(t);
        }
    }

    private void handleWithdraw(Account acc) {
        double amount = readPositiveAmount("Enter amount to withdraw: ");
        if (amount <= 0) return;

        if (acc.withdraw(amount)) {
            System.out.println("Withdrawal successful.");
        } else {
            System.out.println("Insufficient Funds.");
        }
    }

    private void handleDeposit(Account acc) {
        double amount = readPositiveAmount("Enter amount to deposit: ");
        if (amount <= 0) return;

        acc.deposit(amount);
        System.out.println("Deposit successful.");
    }

    private void handleTransfer(Account acc) {
        System.out.print("Enter recipient User ID: ");
        String targetId = sc.nextLine().trim();

        if (targetId.equals(acc.getUserId())) {
            System.out.println("Cannot transfer to your own account.");
            return;
        }

        Account recipient = bank.findAccount(targetId);
        if (recipient == null) {
            System.out.println("Recipient account not found.");
            return;
        }

        double amount = readPositiveAmount("Enter amount to transfer: ");
        if (amount <= 0) return;

        if (acc.transfer(recipient, amount)) {
            System.out.println("Transfer successful.");
        } else {
            System.out.println("Insufficient Funds.");
        }
    }

    private double readPositiveAmount(String prompt) {
        System.out.print(prompt);
        try {
            double val = Double.parseDouble(sc.nextLine().trim());
            if (val <= 0) {
                System.out.println("Amount must be greater than zero.");
                return -1;
            }
            return val;
        } catch (NumberFormatException e) {
            System.out.println("Invalid amount.");
            return -1;
        }
    }
}
