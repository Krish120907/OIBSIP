import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class OnlineExamSystem extends JFrame {
    private CardLayout cardLayout = new CardLayout();
    private JPanel mainPanel = new JPanel(cardLayout);

    // simple in-memory user credentials
    private String username = "student";
    private String password = "password123";
    private String displayName = "Krish";

    // exam state
    private int currentQuestion = 0;
    private int[] userAnswers;
    private boolean examActive = false;
    private int totalSeconds = 30 * 60; // 30 minutes
    private int remainingSeconds = totalSeconds;
    private Timer timer;

    // UI components we update across screens
    private JLabel welcomeLabel;
    private JLabel timerLabel;
    private JLabel qNumberLabel;
    private JTextArea qTextArea;
    private JRadioButton[] optionButtons = new JRadioButton[4];
    private ButtonGroup optionGroup = new ButtonGroup();
    private JButton prevBtn;
    private JButton nextBtn;
    private JLabel scoreLabel;
    private JLabel timeTakenLabel;
    private JTextArea breakdownArea;

    private final String[][] questions = {
        {"Which keyword is used to inherit a class in Java?", "implements", "extends", "inherits", "super", "1"},
        {"What is the size of an int variable in Java?", "2 bytes", "4 bytes", "8 bytes", "Depends on OS", "1"},
        {"Which method is the entry point of a Java program?", "start()", "run()", "main()", "init()", "2"},
        {"Which package contains the Scanner class?", "java.io", "java.lang", "java.util", "java.net", "2"},
        {"Which of these is not a primitive data type in Java?", "boolean", "char", "String", "double", "2"}
    };

    public OnlineExamSystem() {
        setTitle("Online Examination System");
        setSize(620, 440);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

        userAnswers = new int[questions.length];
        for (int i = 0; i < userAnswers.length; i++) {
            userAnswers[i] = -1;
        }

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (examActive) {
                    int choice = JOptionPane.showConfirmDialog(
                            OnlineExamSystem.this,
                            "Exam is in progress. Are you sure you want to quit?",
                            "Confirm Exit",
                            JOptionPane.YES_NO_OPTION
                    );
                    if (choice == JOptionPane.YES_OPTION) {
                        if (timer != null) timer.stop();
                        dispose();
                        System.exit(0);
                    }
                } else {
                    dispose();
                    System.exit(0);
                }
            }
        });

        mainPanel.add(createLoginPanel(), "LOGIN");
        mainPanel.add(createProfilePanel(), "PROFILE");
        mainPanel.add(createExamPanel(), "EXAM");
        mainPanel.add(createResultPanel(), "RESULT");

        add(mainPanel);
        cardLayout.show(mainPanel, "LOGIN");
    }

    private JPanel createLoginPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Student Login", SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 20));

        JTextField userField = new JTextField(16);
        JPasswordField passField = new JPasswordField(16);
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
            String u = userField.getText().trim();
            String p = new String(passField.getPassword());
            if (u.equals(username) && p.equals(password)) {
                userField.setText("");
                passField.setText("");
                welcomeLabel.setText("Welcome, " + displayName);
                cardLayout.show(mainPanel, "PROFILE");
            } else {
                JOptionPane.showMessageDialog(this, "Invalid username or password.", "Login Failed", JOptionPane.ERROR_MESSAGE);
            }
        });

        return panel;
    }

    private JPanel createProfilePanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        welcomeLabel = new JLabel("Welcome, " + displayName, SwingConstants.CENTER);
        welcomeLabel.setFont(new Font("SansSerif", Font.BOLD, 18));

        JTextField nameField = new JTextField(displayName, 16);
        JPasswordField newPassField = new JPasswordField(16);
        JButton updateBtn = new JButton("Update Profile");
        JButton startExamBtn = new JButton("Start Exam (30 mins)");
        JButton logoutBtn = new JButton("Logout");

        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        panel.add(welcomeLabel, gbc);

        gbc.gridwidth = 1;
        gbc.gridx = 0; gbc.gridy = 1;
        panel.add(new JLabel("Display Name:"), gbc);
        gbc.gridx = 1;
        panel.add(nameField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        panel.add(new JLabel("New Password:"), gbc);
        gbc.gridx = 1;
        panel.add(newPassField, gbc);

        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        panel.add(updateBtn, gbc);

        gbc.gridy = 4;
        panel.add(startExamBtn, gbc);

        gbc.gridy = 5;
        panel.add(logoutBtn, gbc);

        updateBtn.addActionListener(e -> {
            String newName = nameField.getText().trim();
            String newPass = new String(newPassField.getPassword()).trim();
            if (!newName.isEmpty()) {
                displayName = newName;
                welcomeLabel.setText("Welcome, " + displayName);
            }
            if (!newPass.isEmpty()) {
                password = newPass;
                newPassField.setText("");
            }
            JOptionPane.showMessageDialog(this, "Profile updated!");
        });

        startExamBtn.addActionListener(e -> startExam());

        logoutBtn.addActionListener(e -> cardLayout.show(mainPanel, "LOGIN"));

        return panel;
    }

    private JPanel createExamPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel topBar = new JPanel(new BorderLayout());
        qNumberLabel = new JLabel("Question 1 of " + questions.length);
        qNumberLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        timerLabel = new JLabel("Time Left: 30:00");
        timerLabel.setFont(new Font("SansSerif", Font.BOLD, 14));
        timerLabel.setForeground(Color.RED);
        topBar.add(qNumberLabel, BorderLayout.WEST);
        topBar.add(timerLabel, BorderLayout.EAST);

        JPanel centerPanel = new JPanel(new BorderLayout(8, 8));
        qTextArea = new JTextArea();
        qTextArea.setEditable(false);
        qTextArea.setLineWrap(true);
        qTextArea.setWrapStyleWord(true);
        qTextArea.setFont(new Font("SansSerif", Font.PLAIN, 15));
        qTextArea.setBackground(panel.getBackground());
        centerPanel.add(qTextArea, BorderLayout.NORTH);

        JPanel optionsPanel = new JPanel(new GridLayout(4, 1, 5, 5));
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            optionButtons[i] = new JRadioButton();
            optionButtons[i].setFont(new Font("SansSerif", Font.PLAIN, 14));
            optionButtons[i].addActionListener(e -> userAnswers[currentQuestion] = idx);
            optionGroup.add(optionButtons[i]);
            optionsPanel.add(optionButtons[i]);
        }
        centerPanel.add(optionsPanel, BorderLayout.CENTER);

        JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        prevBtn = new JButton("Previous");
        nextBtn = new JButton("Next");
        JButton submitBtn = new JButton("Submit Exam");

        prevBtn.addActionListener(e -> {
            if (currentQuestion > 0) {
                currentQuestion--;
                loadQuestion();
            }
        });

        nextBtn.addActionListener(e -> {
            if (currentQuestion < questions.length - 1) {
                currentQuestion++;
                loadQuestion();
            }
        });

        submitBtn.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "Are you sure you want to submit the exam?",
                    "Submit Exam",
                    JOptionPane.YES_NO_OPTION
            );
            if (confirm == JOptionPane.YES_OPTION) {
                finishExam();
            }
        });

        bottomBar.add(prevBtn);
        bottomBar.add(nextBtn);
        bottomBar.add(submitBtn);

        panel.add(topBar, BorderLayout.NORTH);
        panel.add(centerPanel, BorderLayout.CENTER);
        panel.add(bottomBar, BorderLayout.SOUTH);

        return panel;
    }

    private JPanel createResultPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel summaryPanel = new JPanel(new GridLayout(2, 1, 4, 4));
        scoreLabel = new JLabel("Score: 0 / 0");
        scoreLabel.setFont(new Font("SansSerif", Font.BOLD, 18));
        timeTakenLabel = new JLabel("Time Taken: 00:00");
        summaryPanel.add(scoreLabel);
        summaryPanel.add(timeTakenLabel);

        breakdownArea = new JTextArea();
        breakdownArea.setEditable(false);
        breakdownArea.setFont(new Font("Monospaced", Font.PLAIN, 12));

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.addActionListener(e -> cardLayout.show(mainPanel, "LOGIN"));

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(logoutBtn);

        panel.add(summaryPanel, BorderLayout.NORTH);
        panel.add(new JScrollPane(breakdownArea), BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);

        return panel;
    }

    private void startExam() {
        currentQuestion = 0;
        for (int i = 0; i < userAnswers.length; i++) {
            userAnswers[i] = -1;
        }
        remainingSeconds = totalSeconds;
        examActive = true;
        updateTimerLabel();
        loadQuestion();

        if (timer != null) {
            timer.stop();
        }
        timer = new Timer(1000, e -> {
            remainingSeconds--;
            updateTimerLabel();
            if (remainingSeconds <= 0) {
                timer.stop();
                JOptionPane.showMessageDialog(this, "Time is up! Exam auto-submitted.");
                finishExam();
            }
        });
        timer.start();
        cardLayout.show(mainPanel, "EXAM");
    }

    private void updateTimerLabel() {
        int mins = remainingSeconds / 60;
        int secs = remainingSeconds % 60;
        timerLabel.setText(String.format("Time Left: %02d:%02d", mins, secs));
    }

    private void loadQuestion() {
        String[] q = questions[currentQuestion];
        qNumberLabel.setText("Question " + (currentQuestion + 1) + " of " + questions.length);
        qTextArea.setText(q[0]);

        optionGroup.clearSelection();
        for (int i = 0; i < 4; i++) {
            optionButtons[i].setText(q[i + 1]);
            if (userAnswers[currentQuestion] == i) {
                optionButtons[i].setSelected(true);
            }
        }

        prevBtn.setEnabled(currentQuestion > 0);
        nextBtn.setEnabled(currentQuestion < questions.length - 1);
    }

    private void finishExam() {
        examActive = false;
        if (timer != null) {
            timer.stop();
        }

        int score = 0;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < questions.length; i++) {
            int correctIdx = Integer.parseInt(questions[i][5]);
            int chosenIdx = userAnswers[i];
            boolean isCorrect = (chosenIdx == correctIdx);
            if (isCorrect) score++;

            sb.append("Q").append(i + 1).append(": ").append(isCorrect ? "Correct" : "Incorrect")
              .append(" | Your answer: ").append(chosenIdx == -1 ? "Not answered" : questions[i][chosenIdx + 1])
              .append(" | Correct: ").append(questions[i][correctIdx + 1])
              .append("\n");
        }

        int elapsed = totalSeconds - remainingSeconds;
        scoreLabel.setText("Score: " + score + " out of " + questions.length + " (" + displayName + ")");
        timeTakenLabel.setText(String.format("Time Taken: %02d:%02d", elapsed / 60, elapsed % 60));
        breakdownArea.setText(sb.toString());

        cardLayout.show(mainPanel, "RESULT");
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new OnlineExamSystem().setVisible(true));
    }
}
