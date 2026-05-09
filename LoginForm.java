import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.io.*;
import java.net.*;

/**
 * LoginForm.java - Modern Login Interface
 * WhatsApp-inspired dark theme login with smooth rounded UI components.
 * Entry point for client application.
 */
public class LoginForm extends JFrame {

    // ===== WhatsApp Dark Theme Colors =====
    private static final Color BG_DARK = new Color(17, 27, 33);
    private static final Color CARD_BG = new Color(32, 44, 51);
    private static final Color INPUT_BG = new Color(42, 57, 66);
    private static final Color ACCENT = new Color(0, 168, 132);
    private static final Color ACCENT_HOVER = new Color(0, 190, 150);
    private static final Color TEXT_PRIMARY = new Color(233, 237, 239);
    private static final Color TEXT_SECONDARY = new Color(134, 150, 160);
    private static final Color ERROR_COLOR = new Color(255, 82, 82);

    private JTextField usernameField;
    private JPasswordField passwordField;
    private JLabel statusLabel;
    private JButton loginButton;

    public LoginForm() {
        setTitle("ChatApp - Login");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(420, 580);
        setLocationRelativeTo(null);
        setResizable(false);
        setUndecorated(false);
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
        card.setPreferredSize(new Dimension(360, 480));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createEmptyBorder(35, 35, 35, 35));

        // Logo
        JLabel logoLabel = new JLabel("💬", SwingConstants.CENTER);
        logoLabel.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 52));
        logoLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(logoLabel);
        card.add(Box.createVerticalStrut(8));

        // Title
        JLabel title = new JLabel("ChatApp", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 26));
        title.setForeground(TEXT_PRIMARY);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(title);

        // Subtitle
        JLabel subtitle = new JLabel("Sign in to continue", SwingConstants.CENTER);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        subtitle.setForeground(TEXT_SECONDARY);
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(subtitle);
        card.add(Box.createVerticalStrut(30));

        // Username
        card.add(createLabel("USERNAME"));
        card.add(Box.createVerticalStrut(6));
        usernameField = createStyledTextField("Enter your username");
        card.add(usernameField);
        card.add(Box.createVerticalStrut(18));

        // Password
        card.add(createLabel("PASSWORD"));
        card.add(Box.createVerticalStrut(6));
        passwordField = createStyledPasswordField("Enter your password");
        card.add(passwordField);
        card.add(Box.createVerticalStrut(8));

        // Status
        statusLabel = new JLabel(" ");
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        statusLabel.setForeground(ERROR_COLOR);
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(statusLabel);
        card.add(Box.createVerticalStrut(12));

        // Login button
        loginButton = createStyledButton("Sign In");
        loginButton.addActionListener(e -> attemptLogin());
        card.add(loginButton);
        card.add(Box.createVerticalStrut(16));

        // Register link
        JPanel linkPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        linkPanel.setOpaque(false);
        JLabel noAccount = new JLabel("Don't have an account?");
        noAccount.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        noAccount.setForeground(TEXT_SECONDARY);
        JLabel registerLink = new JLabel("Create one");
        registerLink.setFont(new Font("Segoe UI", Font.BOLD, 12));
        registerLink.setForeground(ACCENT);
        registerLink.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        registerLink.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) { dispose(); new RegisterForm(); }
            public void mouseEntered(MouseEvent e) { registerLink.setForeground(ACCENT_HOVER); }
            public void mouseExited(MouseEvent e) { registerLink.setForeground(ACCENT); }
        });
        linkPanel.add(noAccount);
        linkPanel.add(registerLink);
        linkPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(linkPanel);

        // Enter key bindings
        passwordField.addActionListener(e -> attemptLogin());
        usernameField.addActionListener(e -> passwordField.requestFocus());

        return card;
    }

    /** Attempt to login by connecting to the server. */
    private void attemptLogin() {
        String user = usernameField.getText().trim();
        String pass = new String(passwordField.getPassword()).trim();

        if (user.isEmpty() || pass.isEmpty() || user.equals("Enter your username") || pass.equals("Enter your password")) {
            showError("Please fill in all fields");
            return;
        }
        if (user.length() < 3) {
            showError("Username must be at least 3 characters");
            return;
        }

        loginButton.setEnabled(false);
        loginButton.setText("Connecting...");
        statusLabel.setText(" ");

        // Connect in background thread to keep UI responsive
        new Thread(() -> {
            try {
                Socket socket = new Socket("localhost", 12345);
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true);

                out.println("LOGIN|||" + user + "|||" + pass);
                String response = in.readLine();

                if (response != null && response.startsWith("AUTH_OK")) {
                    SwingUtilities.invokeLater(() -> {
                        dispose();
                        new ClientGUI(socket, in, out, user);
                    });
                } else {
                    String reason = "Login failed";
                    if (response != null && response.contains("|||")) {
                        reason = response.split("\\|\\|\\|", 2)[1];
                    }
                    final String msg = reason;
                    socket.close();
                    SwingUtilities.invokeLater(() -> {
                        showError(msg);
                        loginButton.setEnabled(true);
                        loginButton.setText("Sign In");
                    });
                }
            } catch (ConnectException e) {
                SwingUtilities.invokeLater(() -> {
                    showError("Cannot connect to server. Is it running?");
                    loginButton.setEnabled(true);
                    loginButton.setText("Sign In");
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    showError("Connection error: " + e.getMessage());
                    loginButton.setEnabled(true);
                    loginButton.setText("Sign In");
                });
            }
        }).start();
    }

    private void showError(String msg) {
        statusLabel.setForeground(ERROR_COLOR);
        statusLabel.setText("⚠ " + msg);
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

    // ===== Entry Point =====
    public static void main(String[] args) {
        SwingUtilities.invokeLater(LoginForm::new);
    }
}
