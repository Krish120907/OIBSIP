import java.util.ArrayList;

public class Account {
    private String userId;
    private String pin;
    private String holderName;
    private double balance;
    private ArrayList<Transaction> history;

    public Account(String userId, String pin, String holderName, double balance) {
        this.userId = userId;
        this.pin = pin;
        this.holderName = holderName;
        this.balance = balance;
        this.history = new ArrayList<>();
    }

    public String getUserId() {
        return userId;
    }

    public String getHolderName() {
        return holderName;
    }

    public double getBalance() {
        return balance;
    }

    public boolean checkPin(String inputPin) {
        return this.pin.equals(inputPin);
    }

    public void deposit(double amount) {
        balance += amount;
        history.add(new Transaction("Deposit", amount, "Balance: Rs. " + String.format("%.2f", balance)));
    }

    public boolean withdraw(double amount) {
        if (amount > balance) {
            return false;
        }
        balance -= amount;
        history.add(new Transaction("Withdraw", amount, "Balance: Rs. " + String.format("%.2f", balance)));
        return true;
    }

    public boolean transfer(Account recipient, double amount) {
        if (amount > balance) {
            return false;
        }
        balance -= amount;
        recipient.receiveTransfer(this.userId, amount);
        history.add(new Transaction("Transfer Out", amount, "To " + recipient.getUserId()));
        return true;
    }

    private void receiveTransfer(String fromUserId, double amount) {
        balance += amount;
        history.add(new Transaction("Transfer In", amount, "From " + fromUserId));
    }

    public ArrayList<Transaction> getHistory() {
        return history;
    }
}
