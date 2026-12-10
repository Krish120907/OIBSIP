import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Random;

public class OnlineReservationSystem extends JFrame {
    private static final String DB_URL = "jdbc:sqlite:reservations.db";

    private CardLayout cardLayout = new CardLayout();
    private JPanel rootPanel = new JPanel(cardLayout);

    private HashMap<String, String> trainMap = new HashMap<>();
    private Random rand = new Random();

    // cancellation state
    private String fetchedPnr = null;

    public OnlineReservationSystem() {
        setTitle("Online Reservation System");
        setSize(560, 440);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        initTrains();
        initDatabase();

        rootPanel.add(createLoginPanel(), "LOGIN");
        rootPanel.add(createMainTabs(), "MAIN");

        add(rootPanel);
        cardLayout.show(rootPanel, "LOGIN");
    }

    private void initTrains() {
        trainMap.put("12951", "Mumbai Rajdhani Express");
        trainMap.put("12002", "Bhopal Shatabdi Express");
        trainMap.put("12627", "Karnataka Express");
        trainMap.put("11013", "Coimbatore Express");
        trainMap.put("12301", "Howrah Rajdhani Express");
    }

    private void initDatabase() {
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement()) {
            stmt.execute(
                "CREATE TABLE IF NOT EXISTS users (" +
                "username TEXT PRIMARY KEY, " +
                "password TEXT NOT NULL)"
            );
            stmt.execute(
                "CREATE TABLE IF NOT EXISTS reservations (" +
                "pnr TEXT PRIMARY KEY, " +
                "passenger_name TEXT NOT NULL, " +
                "train_number TEXT NOT NULL, " +
                "train_name TEXT NOT NULL, " +
                "class_type TEXT NOT NULL, " +
                "journey_date TEXT NOT NULL, " +
                "source_station TEXT NOT NULL, " +
                "destination_station TEXT NOT NULL)"
            );
            stmt.execute("INSERT OR IGNORE INTO users (username, password) VALUES ('admin', 'admin123')");
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Database error: " + e.getMessage());
        }
    }

    private JPanel createLoginPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Login", SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 20));

        JTextField userField = new JTextField(15);
        JPasswordField passField = new JPasswordField(15);
        JButton loginBtn = new JButton("Login");

        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        panel.add(title, gbc);

        gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = 1;
        panel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        panel.add(userField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        panel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        panel.add(passField, gbc);

        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        panel.add(loginBtn, gbc);

        loginBtn.addActionListener(e -> {
            String user = userField.getText().trim();
            String pass = new String(passField.getPassword());

            if (checkLogin(user, pass)) {
                userField.setText("");
                passField.setText("");
                cardLayout.show(rootPanel, "MAIN");
            } else {
                JOptionPane.showMessageDialog(this, "Invalid username or password.", "Access Denied", JOptionPane.ERROR_MESSAGE);
            }
        });

        return panel;
    }

    private boolean checkLogin(String username, String password) {
        String sql = "SELECT 1 FROM users WHERE username = ? AND password = ?";
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, password);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    private JTabbedPane createMainTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Book Ticket", createReservationPanel());
        tabs.addTab("Cancel Ticket", createCancellationPanel());
        return tabs;
    }

    private JPanel createReservationPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 8, 5, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField nameField = new JTextField(18);
        JTextField trainNoField = new JTextField(18);
        JTextField trainNameField = new JTextField(18);
        trainNameField.setEditable(false);

        String[] classes = {"Sleeper (SL)", "AC 3 Tier (3A)", "AC 2 Tier (2A)", "AC First Class (1A)"};
        JComboBox<String> classBox = new JComboBox<>(classes);
        JTextField dateField = new JTextField("2026-12-20", 18);
        JTextField fromField = new JTextField(18);
        JTextField toField = new JTextField(18);
        JButton bookBtn = new JButton("Insert / Book Ticket");

        // auto-populate train name when train number changes
        trainNoField.getDocument().addDocumentListener(new DocumentListener() {
            private void updateName() {
                String num = trainNoField.getText().trim();
                String name = trainMap.get(num);
                if (name != null) {
                    trainNameField.setText(name);
                } else if (num.matches("\\d{4,5}")) {
                    trainNameField.setText("Special Express (" + num + ")");
                } else {
                    trainNameField.setText("");
                }
            }
            public void insertUpdate(DocumentEvent e) { updateName(); }
            public void removeUpdate(DocumentEvent e) { updateName(); }
            public void changedUpdate(DocumentEvent e) { updateName(); }
        });

        int row = 0;
        addRow(panel, gbc, row++, "Passenger Name:", nameField);
        addRow(panel, gbc, row++, "Train Number (e.g. 12951):", trainNoField);
        addRow(panel, gbc, row++, "Train Name:", trainNameField);
        addRow(panel, gbc, row++, "Class Type:", classBox);
        addRow(panel, gbc, row++, "Date (YYYY-MM-DD):", dateField);
        addRow(panel, gbc, row++, "From Station:", fromField);
        addRow(panel, gbc, row++, "To Station:", toField);

        gbc.gridx = 0; gbc.gridy = row; gbc.gridwidth = 2;
        panel.add(bookBtn, gbc);

        bookBtn.addActionListener(e -> {
            String name = nameField.getText().trim();
            String trainNo = trainNoField.getText().trim();
            String trainName = trainNameField.getText().trim();
            String classType = (String) classBox.getSelectedItem();
            String date = dateField.getText().trim();
            String from = fromField.getText().trim();
            String to = toField.getText().trim();

            if (name.isEmpty() || trainNo.isEmpty() || from.isEmpty() || to.isEmpty() || date.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Please fill in all required fields.");
                return;
            }
            if (!trainNo.matches("\\d+")) {
                JOptionPane.showMessageDialog(this, "Train number must be numeric.");
                return;
            }
            try {
                LocalDate.parse(date);
            } catch (DateTimeParseException ex) {
                JOptionPane.showMessageDialog(this, "Invalid date format. Use YYYY-MM-DD.");
                return;
            }
            if (trainName.isEmpty()) {
                trainName = "Express (" + trainNo + ")";
            }

            String pnr = "PNR" + (100000 + rand.nextInt(900000));
            String sql = "INSERT INTO reservations (pnr, passenger_name, train_number, train_name, class_type, journey_date, source_station, destination_station) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

            try (Connection conn = DriverManager.getConnection(DB_URL);
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, pnr);
                ps.setString(2, name);
                ps.setString(3, trainNo);
                ps.setString(4, trainName);
                ps.setString(5, classType);
                ps.setString(6, date);
                ps.setString(7, from);
                ps.setString(8, to);
                ps.executeUpdate();

                String msg = "Booking Confirmed!\n\n"
                        + "PNR: " + pnr + "\n"
                        + "Passenger: " + name + "\n"
                        + "Train: " + trainNo + " - " + trainName + "\n"
                        + "Class: " + classType + "\n"
                        + "Date: " + date + "\n"
                        + "Route: " + from + " -> " + to;
                JOptionPane.showMessageDialog(this, msg, "Booking Confirmation", JOptionPane.INFORMATION_MESSAGE);

                nameField.setText("");
                trainNoField.setText("");
                fromField.setText("");
                toField.setText("");
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Error saving booking: " + ex.getMessage());
            }
        });

        return panel;
    }

    private JPanel createCancellationPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JTextField pnrField = new JTextField(14);
        JButton fetchBtn = new JButton("Fetch");
        top.add(new JLabel("PNR Number:"));
        top.add(pnrField);
        top.add(fetchBtn);

        JTextArea detailsArea = new JTextArea();
        detailsArea.setEditable(false);
        detailsArea.setFont(new Font("Monospaced", Font.PLAIN, 13));

        JButton cancelBtn = new JButton("Confirm Cancellation");
        cancelBtn.setEnabled(false);

        fetchBtn.addActionListener(e -> {
            String pnr = pnrField.getText().trim();
            if (pnr.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Enter a PNR number.");
                return;
            }
            String sql = "SELECT * FROM reservations WHERE pnr = ?";
            try (Connection conn = DriverManager.getConnection(DB_URL);
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, pnr);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        fetchedPnr = rs.getString("pnr");
                        String info = "PNR: " + fetchedPnr + "\n"
                                + "Passenger: " + rs.getString("passenger_name") + "\n"
                                + "Train: " + rs.getString("train_number") + " - " + rs.getString("train_name") + "\n"
                                + "Class: " + rs.getString("class_type") + "\n"
                                + "Date: " + rs.getString("journey_date") + "\n"
                                + "From: " + rs.getString("source_station") + "\n"
                                + "To: " + rs.getString("destination_station");
                        detailsArea.setText(info);
                        cancelBtn.setEnabled(true);
                    } else {
                        fetchedPnr = null;
                        detailsArea.setText("No booking found for PNR: " + pnr);
                        cancelBtn.setEnabled(false);
                    }
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage());
            }
        });

        cancelBtn.addActionListener(e -> {
            if (fetchedPnr == null) return;
            int choice = JOptionPane.showConfirmDialog(
                    this,
                    "Are you sure you want to cancel booking " + fetchedPnr + "?",
                    "Confirm Cancellation",
                    JOptionPane.YES_NO_OPTION
            );
            if (choice == JOptionPane.YES_OPTION) {
                String sql = "DELETE FROM reservations WHERE pnr = ?";
                try (Connection conn = DriverManager.getConnection(DB_URL);
                     PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, fetchedPnr);
                    ps.executeUpdate();
                    JOptionPane.showMessageDialog(this, "Booking " + fetchedPnr + " cancelled.");
                    detailsArea.setText("");
                    pnrField.setText("");
                    fetchedPnr = null;
                    cancelBtn.setEnabled(false);
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(this, "Error cancelling booking: " + ex.getMessage());
                }
            }
        });

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(cancelBtn);

        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(detailsArea), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);

        return panel;
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = row;
        panel.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        panel.add(field, gbc);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new OnlineReservationSystem().setVisible(true));
    }
}
