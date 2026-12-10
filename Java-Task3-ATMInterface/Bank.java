import java.util.HashMap;

public class Bank {
    private HashMap<String, Account> accounts = new HashMap<>();

    public Bank() {
        // sample accounts for testing
        accounts.put("user1", new Account("user1", "1234", "Krish", 10000.0));
        accounts.put("user2", new Account("user2", "5678", "Aman", 5000.0));
    }

    public Account authenticate(String userId, String pin) {
        Account acc = accounts.get(userId);
        if (acc != null && acc.checkPin(pin)) {
            return acc;
        }
        return null;
    }

    public Account findAccount(String userId) {
        return accounts.get(userId);
    }
}
