import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.io.*;
import java.net.*;

/**
 * RegisterForm.java - Modern Registration Interface
 * WhatsApp-inspired dark theme with input validation and smooth UI.
 */
public class RegisterForm extends JFrame {

    // ===== WhatsApp Dark Theme Colors =====
    private static final Color BG_DARK = new Color(17, 27, 33);
    private static final Color CARD_BG = new Color(32, 44, 51);
    private static final Color INPUT_BG = new Color(42, 57, 66);
    private static final Color ACCENT = new Color(0, 168, 132);
    private static final Color ACCENT_HOVER = new Color(0, 190, 150);
    private static final Color TEXT_PRIMARY = new Color(233, 237, 239);
    private static final Color TEXT_SECONDARY = new Color(134, 150, 160);
    private static final Color ERROR_COLOR = new Color(255, 82, 82);
    private static final Color SUCCESS_COLOR = new Color(0, 200, 120);

    private JTextField usernameField;
    private JPasswordField passwordField;
    private JPasswordField confirmField;
    private JLabel statusLabel;
    private JButton registerButton;

    public RegisterForm() {
        setTitle("ChatApp - Register");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(420, 620);
        setLocationRelativeTo(null);
        setResizable(false);
        getContentPane().setBackground(BG_DARK);
        setLayout(new GridBagLayout());

        JPanel card = createCard();
        add(card);
        setVisible(true);
    }

    private JPanel createCard() {
        JPanel card = new JPanel() {
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(CARD_BG);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 24, 24));
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setPreferredSize(new Dimension(360, 530));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(30, 35, 30, 35));

        // Logo
        JLabel logoLabel = new JLabel("📝", SwingConstants.CENTER);
        logoLabel.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 46));
        logoLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(logoLabel);
        card.add(Box.createVerticalStrut(6));

        // Title
        JLabel title = new JLabel("Create Account", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 24));
        title.setForeground(TEXT_PRIMARY);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(title);

        JLabel subtitle = new JLabel("Join the conversation", SwingConstants.CENTER);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        subtitle.setForeground(TEXT_SECONDARY);
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(subtitle);
        card.add(Box.createVerticalStrut(25));

        // Username
        card.add(createLabel("USERNAME"));
        card.add(Box.createVerticalStrut(5));
        usernameField = createStyledTextField("Choose a username");
        card.add(usernameField);
        card.add(Box.createVerticalStrut(14));

        // Password
        card.add(createLabel("PASSWORD"));
        card.add(Box.createVerticalStrut(5));
        passwordField = createStyledPasswordField("Create a password");
        card.add(passwordField);
        card.add(Box.createVerticalStrut(14));

        // Confirm Password
        card.add(createLabel("CONFIRM PASSWORD"));
        card.add(Box.createVerticalStrut(5));
        confirmField = createStyledPasswordField("Repeat your password");
        card.add(confirmField);
        card.add(Box.createVerticalStrut(6));

        // Status
        statusLabel = new JLabel(" ");
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        statusLabel.setForeground(ERROR_COLOR);
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(statusLabel);
        card.add(Box.createVerticalStrut(10));

        // Register button
        registerButton = createStyledButton("Create Account");
        registerButton.addActionListener(e -> attemptRegister());
        card.add(registerButton);
        card.add(Box.createVerticalStrut(14));

        // Back to login link
        JPanel linkPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        linkPanel.setOpaque(false);
        JLabel hasAccount = new JLabel("Already have an account?");
        hasAccount.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        hasAccount.setForeground(TEXT_SECONDARY);
        JLabel loginLink = new JLabel("Sign in");
        loginLink.setFont(new Font("Segoe UI", Font.BOLD, 12));
        loginLink.setForeground(ACCENT);
        loginLink.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        loginLink.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) { dispose(); new LoginForm(); }
            public void mouseEntered(MouseEvent e) { loginLink.setForeground(ACCENT_HOVER); }
            public void mouseExited(MouseEvent e) { loginLink.setForeground(ACCENT); }
        });
        linkPanel.add(hasAccount);
        linkPanel.add(loginLink);
        linkPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(linkPanel);

        confirmField.addActionListener(e -> attemptRegister());
        return card;
    }

    private void attemptRegister() {
        String user = usernameField.getText().trim();
        String pass = new String(passwordField.getPassword()).trim();
        String confirm = new String(confirmField.getPassword()).trim();

        // Validation
        if (user.isEmpty() || pass.isEmpty() || confirm.isEmpty()
            || user.equals("Choose a username") || pass.equals("Create a password")) {
            showStatus("Please fill in all fields", false); return;
        }
        if (user.length() < 3) { showStatus("Username must be at least 3 characters", false); return; }
        if (pass.length() < 4) { showStatus("Password must be at least 4 characters", false); return; }
        if (!pass.equals(confirm)) { showStatus("Passwords do not match", false); return; }

        registerButton.setEnabled(false);
        registerButton.setText("Creating...");

        new Thread(() -> {
            try {
                Socket socket = new Socket("localhost", 12345);
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true);

                out.println("REGISTER|||" + user + "|||" + pass);
                String response = in.readLine();
                socket.close();

                SwingUtilities.invokeLater(() -> {
                    if (response != null && response.startsWith("REG_OK")) {
                        showStatus("✓ Account created! Redirecting to login...", true);
                        Timer timer = new Timer(1500, e -> { dispose(); new LoginForm(); });
                        timer.setRepeats(false);
                        timer.start();
                    } else {
                        String reason = "Registration failed";
                        if (response != null && response.contains("|||")) {
                            reason = response.split("\\|\\|\\|", 2)[1];
                        }
                        showStatus(reason, false);
                        registerButton.setEnabled(true);
                        registerButton.setText("Create Account");
                    }
                });
            } catch (ConnectException e) {
                SwingUtilities.invokeLater(() -> {
                    showStatus("Cannot connect to server", false);
                    registerButton.setEnabled(true);
                    registerButton.setText("Create Account");
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    showStatus("Error: " + e.getMessage(), false);
                    registerButton.setEnabled(true);
                    registerButton.setText("Create Account");
                });
            }
        }).start();
    }

    private void showStatus(String msg, boolean success) {
        statusLabel.setForeground(success ? SUCCESS_COLOR : ERROR_COLOR);
        statusLabel.setText((success ? "" : "⚠ ") + msg);
    }

    // ==================== Styled Components ====================

    private JLabel createLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Segoe UI", Font.BOLD, 11));
        label.setForeground(TEXT_SECONDARY);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private JTextField createStyledTextField(String placeholder) {
        JTextField field = new JTextField() {
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(INPUT_BG);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        field.setOpaque(false);
        field.setForeground(TEXT_SECONDARY);
        field.setCaretColor(ACCENT);
        field.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        field.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setText(placeholder);
        field.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) {
                if (field.getText().equals(placeholder)) { field.setText(""); field.setForeground(TEXT_PRIMARY); }
            }
            public void focusLost(FocusEvent e) {
                if (field.getText().isEmpty()) { field.setText(placeholder); field.setForeground(TEXT_SECONDARY); }
            }
        });
        return field;
    }

    private JPasswordField createStyledPasswordField(String placeholder) {
        JPasswordField field = new JPasswordField() {
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(INPUT_BG);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        field.setOpaque(false);
        field.setForeground(TEXT_SECONDARY);
        field.setCaretColor(ACCENT);
        field.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        field.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setEchoChar((char) 0);
        field.setText(placeholder);
        field.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) {
                if (new String(field.getPassword()).equals(placeholder)) {
                    field.setText(""); field.setEchoChar('\u25CF'); field.setForeground(TEXT_PRIMARY);
                }
            }
            public void focusLost(FocusEvent e) {
                if (field.getPassword().length == 0) {
                    field.setEchoChar((char) 0); field.setText(placeholder); field.setForeground(TEXT_SECONDARY);
                }
            }
        });
        return field;
    }

    private JButton createStyledButton(String text) {
        JButton btn = new JButton(text) {
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? ACCENT_HOVER : ACCENT);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setForeground(Color.WHITE);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        return btn;
    }
}
