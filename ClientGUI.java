import javax.swing.*;
import javax.swing.border.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.Base64;
import java.util.List;

/**
 * ClientGUI.java - WhatsApp-Style Chat Interface
 * Features: chat bubbles, dark/light mode, typing indicator, emoji picker,
 * file sharing, online users sidebar, group chat, auto-reconnect.
 */
public class ClientGUI extends JFrame {
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String username;
    private String currentChat = "ALL";
    private boolean isDarkMode = true;
    private volatile boolean connected = true;

    // UI Components
    private JPanel chatPanel, sidebarPanel, headerPanel, inputPanel, mainRight;
    private JScrollPane chatScroll;
    private JTextField inputField;
    private JLabel typingLabel, chatTitle, chatSubtitle;
    private DefaultListModel<String> userListModel;
    private JList<String> userList;
    private DefaultListModel<String> groupListModel;
    private JList<String> groupList;
    private javax.swing.Timer typingTimer;

    // Theme colors
    private Color bgMain, bgSidebar, bgHeader, bgInput, bgBubbleSent, bgBubbleRecv;
    private Color textPrimary, textSecondary, accent, divider;

    // Emoji quick-pick list
    private static final String[] EMOJI_LIST = {
        "😊","😁","😂","🤣","😍","😎","😢","😭","😮","😉",
        "😛","😘","🤔","👍","👏","🎉","🔥","❤️","⭐","🚀",
        "👋","✅","💬","📎","👀","🙏","💪","🌟","😇","🥳"
    };

    public ClientGUI(Socket socket, BufferedReader in, PrintWriter out, String username) {
        this.socket = socket;
        this.in = in;
        this.out = out;
        this.username = username;
        applyTheme();
        buildUI();
        startListening();
        out.println("FETCH_HISTORY|||ALL");
        out.println("FETCH_GROUPS");
    }

    private void applyTheme() {
        if (isDarkMode) {
            bgMain = new Color(11, 20, 26);
            bgSidebar = new Color(17, 27, 33);
            bgHeader = new Color(32, 44, 51);
            bgInput = new Color(42, 57, 66);
            bgBubbleSent = new Color(0, 92, 75);
            bgBubbleRecv = new Color(32, 44, 51);
            textPrimary = new Color(233, 237, 239);
            textSecondary = new Color(134, 150, 160);
            accent = new Color(0, 168, 132);
            divider = new Color(34, 45, 52);
        } else {
            bgMain = new Color(229, 221, 213);
            bgSidebar = Color.WHITE;
            bgHeader = new Color(240, 242, 245);
            bgInput = Color.WHITE;
            bgBubbleSent = new Color(217, 253, 211);
            bgBubbleRecv = Color.WHITE;
            textPrimary = new Color(17, 27, 33);
            textSecondary = new Color(100, 110, 120);
            accent = new Color(0, 168, 132);
            divider = new Color(220, 220, 220);
        }
    }

    private void buildUI() {
        setTitle("ChatApp - " + username);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(1000, 650);
        setMinimumSize(new Dimension(700, 450));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // Graceful close
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                try { out.println("LOGOUT"); } catch (Exception ex) {}
                System.exit(0);
            }
        });

        // === Sidebar ===
        sidebarPanel = new JPanel(new BorderLayout());
        sidebarPanel.setPreferredSize(new Dimension(260, 0));
        sidebarPanel.setBackground(bgSidebar);
        sidebarPanel.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, divider));

        JPanel sideHead = new JPanel(new BorderLayout());
        sideHead.setBackground(bgHeader);
        sideHead.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 12));
        JLabel userLabel = new JLabel("\uD83D\uDC64 " + username);
        userLabel.setFont(new Font("Segoe UI", Font.BOLD, 15));
        userLabel.setForeground(textPrimary);
        JButton themeBtn = makeIconBtn(isDarkMode ? "☀️" : "🌙");
        themeBtn.setToolTipText("Toggle Dark/Light Mode");
        themeBtn.addActionListener(e -> toggleTheme());
        sideHead.add(userLabel, BorderLayout.CENTER);
        sideHead.add(themeBtn, BorderLayout.EAST);
        sidebarPanel.add(sideHead, BorderLayout.NORTH);

        // Tabs
        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(bgSidebar);
        tabs.setForeground(textPrimary);
        tabs.setFont(new Font("Segoe UI", Font.BOLD, 12));

        userListModel = new DefaultListModel<>();
        userListModel.addElement("📢 Everyone");
        userList = new JList<>(userListModel);
        styleList(userList);
        userList.setSelectedIndex(0);
        userList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && userList.getSelectedValue() != null) {
                groupList.clearSelection();
                String sel = userList.getSelectedValue();
                currentChat = sel.equals("📢 Everyone") ? "ALL" : sel.replaceAll("^[🟢⚫] ", "");
                updateHeader();
                loadHistory();
            }
        });
        JScrollPane uScroll = new JScrollPane(userList);
        uScroll.setBorder(null);
        tabs.addTab("Online", uScroll);

        groupListModel = new DefaultListModel<>();
        groupList = new JList<>(groupListModel);
        styleList(groupList);
        groupList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && groupList.getSelectedValue() != null) {
                userList.clearSelection();
                currentChat = "#" + groupList.getSelectedValue().replaceAll("^👥 ", "");
                updateHeader();
                loadHistory();
            }
        });
        JPanel groupPanel = new JPanel(new BorderLayout());
        groupPanel.setBackground(bgSidebar);
        JButton newGroupBtn = makeIconBtn("➕ New Group");
        newGroupBtn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        newGroupBtn.addActionListener(e -> createGroupDialog());
        groupPanel.add(newGroupBtn, BorderLayout.NORTH);
        groupPanel.add(new JScrollPane(groupList), BorderLayout.CENTER);
        tabs.addTab("Groups", groupPanel);
        sidebarPanel.add(tabs, BorderLayout.CENTER);

        // === Header ===
        headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(bgHeader);
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, divider),
            BorderFactory.createEmptyBorder(10, 16, 10, 16)));
        JPanel headerText = new JPanel();
        headerText.setLayout(new BoxLayout(headerText, BoxLayout.Y_AXIS));
        headerText.setOpaque(false);
        chatTitle = new JLabel("📢 Everyone");
        chatTitle.setFont(new Font("Segoe UI", Font.BOLD, 16));
        chatTitle.setForeground(textPrimary);
        chatSubtitle = new JLabel("Broadcast channel");
        chatSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        chatSubtitle.setForeground(textSecondary);
        headerText.add(chatTitle);
        headerText.add(chatSubtitle);
        headerPanel.add(headerText, BorderLayout.CENTER);

        typingLabel = new JLabel(" ");
        typingLabel.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        typingLabel.setForeground(accent);
        headerPanel.add(typingLabel, BorderLayout.SOUTH);

        // === Chat area ===
        chatPanel = new JPanel();
        chatPanel.setLayout(new BoxLayout(chatPanel, BoxLayout.Y_AXIS));
        chatPanel.setBackground(bgMain);
        chatPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        chatScroll = new JScrollPane(chatPanel);
        chatScroll.setBorder(null);
        chatScroll.getVerticalScrollBar().setUnitIncrement(16);
        chatScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        // === Input area ===
        inputPanel = new JPanel(new BorderLayout(6, 0));
        inputPanel.setBackground(bgHeader);
        inputPanel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JButton emojiBtn = makeIconBtn("😊");
        emojiBtn.setToolTipText("Emoji Picker");
        emojiBtn.addActionListener(e -> showEmojiPicker(emojiBtn));

        JButton fileBtn = makeIconBtn("📎");
        fileBtn.setToolTipText("Send File");
        fileBtn.addActionListener(e -> sendFile());

        JPanel leftBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
        leftBtns.setOpaque(false);
        leftBtns.add(emojiBtn);
        leftBtns.add(fileBtn);

        inputField = new JTextField();
        inputField.setBackground(bgInput);
        inputField.setForeground(textPrimary);
        inputField.setCaretColor(accent);
        inputField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        inputField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(divider),
            BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        inputField.addActionListener(e -> sendMessage());
        inputField.addKeyListener(new KeyAdapter() {
            public void keyTyped(KeyEvent e) { sendTyping(); }
        });

        JButton sendBtn = makeIconBtn("➤");
        sendBtn.setFont(new Font("Segoe UI", Font.BOLD, 18));
        sendBtn.setToolTipText("Send Message");
        sendBtn.addActionListener(e -> sendMessage());

        inputPanel.add(leftBtns, BorderLayout.WEST);
        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(sendBtn, BorderLayout.EAST);

        // === Assemble ===
        mainRight = new JPanel(new BorderLayout());
        mainRight.add(headerPanel, BorderLayout.NORTH);
        mainRight.add(chatScroll, BorderLayout.CENTER);
        mainRight.add(inputPanel, BorderLayout.SOUTH);

        add(sidebarPanel, BorderLayout.WEST);
        add(mainRight, BorderLayout.CENTER);

        typingTimer = new javax.swing.Timer(2000, e -> {
            out.println("STOP_TYPING|||" + currentChat);
            typingTimer.stop();
        });
        typingTimer.setRepeats(false);

        setVisible(true);
        inputField.requestFocusInWindow();
    }

    // ==================== Chat Bubble ====================

    private void addBubble(String sender, String message, String time, boolean isSent, boolean isSystem) {
        SwingUtilities.invokeLater(() -> {
            if (isSystem) {
                JLabel sysLabel = new JLabel(message);
                sysLabel.setFont(new Font("Segoe UI", Font.ITALIC, 11));
                sysLabel.setForeground(textSecondary);
                sysLabel.setHorizontalAlignment(SwingConstants.CENTER);
                JPanel sysRow = new JPanel(new FlowLayout(FlowLayout.CENTER));
                sysRow.setOpaque(false);
                sysRow.setAlignmentX(Component.LEFT_ALIGNMENT);
                sysRow.add(sysLabel);
                sysRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
                chatPanel.add(sysRow);
                chatPanel.add(Box.createVerticalStrut(2));
            } else {
                JPanel row = new JPanel();
                row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
                row.setOpaque(false);
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                int maxW = Math.min(420, (int)(getWidth() * 0.55));

                JPanel bubble = new JPanel() {
                    protected void paintComponent(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(isSent ? bgBubbleSent : bgBubbleRecv);
                        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                        g2.dispose();
                    }
                };
                bubble.setOpaque(false);
                bubble.setLayout(new BorderLayout(0, 2));
                bubble.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

                if (!isSent && sender != null && !sender.isEmpty()) {
                    JLabel nameL = new JLabel(sender);
                    nameL.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    nameL.setForeground(new Color(60, 200, 150));
                    bubble.add(nameL, BorderLayout.NORTH);
                }

                String htmlMsg = "<html><body style='width:" + (maxW - 40) + "px'>" + escapeHtml(message) + "</body></html>";
                JLabel msgL = new JLabel(htmlMsg);
                msgL.setFont(new Font("Segoe UI", Font.PLAIN, 14));
                msgL.setForeground(isDarkMode ? new Color(233, 237, 239) : new Color(17, 27, 33));
                bubble.add(msgL, BorderLayout.CENTER);

                // Time + checkmarks for sent
                String timeText = (time != null ? time : "");
                if (isSent) timeText += " ✓✓";
                JLabel timeL = new JLabel(timeText);
                timeL.setFont(new Font("Segoe UI", Font.PLAIN, 10));
                timeL.setForeground(textSecondary);
                timeL.setHorizontalAlignment(SwingConstants.RIGHT);
                bubble.add(timeL, BorderLayout.SOUTH);

                Dimension pref = bubble.getPreferredSize();
                int w = Math.min(pref.width, maxW);
                bubble.setMaximumSize(new Dimension(w, pref.height + 8));
                bubble.setPreferredSize(new Dimension(w, pref.height + 8));

                if (isSent) {
                    row.add(Box.createHorizontalGlue());
                    row.add(bubble);
                } else {
                    row.add(bubble);
                    row.add(Box.createHorizontalGlue());
                }
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height + 6));
                chatPanel.add(row);
                chatPanel.add(Box.createVerticalStrut(4));
            }
            chatPanel.revalidate();
            chatPanel.repaint();
            SwingUtilities.invokeLater(() ->
                chatScroll.getVerticalScrollBar().setValue(chatScroll.getVerticalScrollBar().getMaximum()));
        });
    }

    // ==================== Network ====================

    private void startListening() {
        Thread listener = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    handleServer(line);
                }
            } catch (IOException e) {
                if (connected) {
                    addBubble("", "⚠ Connection lost. Reconnecting...", "", false, true);
                    reconnect();
                }
            }
        });
        listener.setDaemon(true);
        listener.start();
    }

    private void handleServer(String raw) {
        String[] p = raw.split("\\|\\|\\|", -1);
        String cmd = p[0];
        switch (cmd) {
            case "MSG":
                if (p.length >= 5 && currentChat.equals("ALL")) {
                    addBubble(p[1], p[3], p[4], p[1].equals(username), false);
                }
                break;
            case "PRIVATE_MSG":
                if (p.length >= 4) {
                    String sender = p[1];
                    boolean isSent = sender.equals(username);
                    String chatWith = isSent ? currentChat : sender;
                    if (currentChat.equals(chatWith) || (isSent && !currentChat.equals("ALL") && !currentChat.startsWith("#"))) {
                        addBubble(sender, p[2], p[3], isSent, false);
                    } else if (!isSent) {
                        SwingUtilities.invokeLater(() ->
                            chatSubtitle.setText("💬 New message from " + sender));
                    }
                }
                break;
            case "GROUP_MSG":
                if (p.length >= 5 && currentChat.equals("#" + p[1])) {
                    addBubble(p[2], p[3], p[4], p[2].equals(username), false);
                }
                break;
            case "TYPING":
                if (p.length >= 2) {
                    SwingUtilities.invokeLater(() -> typingLabel.setText(p[1] + " is typing..."));
                    javax.swing.Timer t = new javax.swing.Timer(3000, e -> typingLabel.setText(" "));
                    t.setRepeats(false); t.start();
                }
                break;
            case "STOP_TYPING":
                SwingUtilities.invokeLater(() -> typingLabel.setText(" "));
                break;
            case "USERS":
                if (p.length >= 2) updateUsers(p[1]);
                break;
            case "NOTIFY":
                if (p.length >= 2) addBubble("", p[1], "", false, true);
                break;
            case "FILE_MSG":
                if (p.length >= 5) handleFileReceived(p[1], p[2], p[3], p[4]);
                break;
            case "HISTORY":
                if (p.length >= 6) addBubble(p[1], p[3], p[4], p[1].equals(username), false);
                break;
            case "HISTORY_END":
                break;
            case "GROUPS":
                if (p.length >= 2) updateGroups(p[1]);
                break;
        }
    }

    private void sendMessage() {
        String msg = inputField.getText().trim();
        if (msg.isEmpty()) return;
        out.println("MSG|||" + currentChat + "|||" + msg);
        inputField.setText("");
        out.println("STOP_TYPING|||" + currentChat);
    }

    private void sendTyping() {
        out.println("TYPING|||" + currentChat);
        typingTimer.restart();
    }

    private void sendFile() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Supported files", "txt", "pdf", "jpg", "jpeg", "png"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = fc.getSelectedFile();
            if (file.length() > 2 * 1024 * 1024) {
                addBubble("", "⚠ File too large (max 2MB)", "", false, true);
                return;
            }
            try {
                byte[] data = java.nio.file.Files.readAllBytes(file.toPath());
                String b64 = Base64.getEncoder().encodeToString(data);
                out.println("FILE|||" + currentChat + "|||" + file.getName() + "|||" + b64);
                addBubble(username, "📎 Sent: " + file.getName(), "", true, false);
            } catch (IOException e) {
                addBubble("", "⚠ Failed to read file", "", false, true);
            }
        }
    }

    private void handleFileReceived(String sender, String fileName, String b64, String time) {
        addBubble(sender, "📎 File: " + fileName, time, sender.equals(username), false);
        if (!sender.equals(username)) {
            int opt = JOptionPane.showConfirmDialog(this,
                "Save '" + fileName + "' from " + sender + "?", "File Received", JOptionPane.YES_NO_OPTION);
            if (opt == JOptionPane.YES_OPTION) {
                try {
                    byte[] data = Base64.getDecoder().decode(b64);
                    File dir = new File("received_files");
                    dir.mkdirs();
                    File outF = new File(dir, fileName);
                    java.nio.file.Files.write(outF.toPath(), data);
                    addBubble("", "✅ Saved: " + outF.getAbsolutePath(), "", false, true);
                } catch (Exception e) {
                    addBubble("", "⚠ Failed to save file", "", false, true);
                }
            }
        }
    }

    // ==================== Emoji Picker ====================

    private void showEmojiPicker(Component anchor) {
        JPopupMenu popup = new JPopupMenu();
        popup.setBackground(bgHeader);
        popup.setBorder(BorderFactory.createLineBorder(divider));
        JPanel grid = new JPanel(new GridLayout(3, 10, 2, 2));
        grid.setBackground(bgHeader);
        grid.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        for (String emoji : EMOJI_LIST) {
            JButton btn = new JButton(emoji);
            btn.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 20));
            btn.setMargin(new Insets(2, 2, 2, 2));
            btn.setBackground(bgInput);
            btn.setForeground(textPrimary);
            btn.setBorderPainted(false);
            btn.setFocusPainted(false);
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.addActionListener(e -> {
                inputField.setText(inputField.getText() + emoji);
                inputField.requestFocusInWindow();
                popup.setVisible(false);
            });
            grid.add(btn);
        }
        popup.add(grid);
        popup.show(anchor, 0, -popup.getPreferredSize().height);
    }

    // ==================== UI Updates ====================

    private void updateUsers(String csv) {
        SwingUtilities.invokeLater(() -> {
            userListModel.clear();
            userListModel.addElement("📢 Everyone");
            if (csv != null && !csv.isEmpty()) {
                String[] users = csv.split(",");
                Arrays.sort(users);
                for (String u : users) {
                    if (!u.trim().isEmpty()) userListModel.addElement("🟢 " + u.trim());
                }
            }
        });
    }

    private void updateGroups(String csv) {
        SwingUtilities.invokeLater(() -> {
            groupListModel.clear();
            if (csv != null && !csv.isEmpty()) {
                for (String g : csv.split(",")) {
                    if (!g.trim().isEmpty()) groupListModel.addElement("👥 " + g.trim());
                }
            }
        });
    }

    private void updateHeader() {
        SwingUtilities.invokeLater(() -> {
            if (currentChat.equals("ALL")) {
                chatTitle.setText("📢 Everyone");
                chatSubtitle.setText("Broadcast channel");
            } else if (currentChat.startsWith("#")) {
                chatTitle.setText("👥 " + currentChat.substring(1));
                chatSubtitle.setText("Group chat");
            } else {
                chatTitle.setText("💬 " + currentChat);
                chatSubtitle.setText("Private conversation");
            }
            typingLabel.setText(" ");
        });
    }

    private void loadHistory() {
        SwingUtilities.invokeLater(() -> {
            chatPanel.removeAll();
            chatPanel.revalidate();
            chatPanel.repaint();
        });
        out.println("FETCH_HISTORY|||" + currentChat);
    }

    private void toggleTheme() {
        isDarkMode = !isDarkMode;
        applyTheme();
        getContentPane().removeAll();
        buildUI();
        revalidate();
        repaint();
    }

    private void createGroupDialog() {
        JTextField nameF = new JTextField();
        JTextField membersF = new JTextField();
        Object[] msg = {"Group Name:", nameF, "Members (comma-separated):", membersF};
        int opt = JOptionPane.showConfirmDialog(this, msg, "Create Group", JOptionPane.OK_CANCEL_OPTION);
        if (opt == JOptionPane.OK_OPTION) {
            String name = nameF.getText().trim();
            String members = membersF.getText().trim();
            if (!name.isEmpty() && !members.isEmpty()) {
                if (!members.contains(username)) members += "," + username;
                out.println("CREATE_GROUP|||" + name + "|||" + members);
            }
        }
    }

    private void reconnect() {
        connected = false;
        new Thread(() -> {
            for (int i = 0; i < 10; i++) {
                try {
                    Thread.sleep(3000 + i * 1000);
                    socket = new Socket("localhost", 12345);
                    in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                    out = new PrintWriter(socket.getOutputStream(), true);
                    out.println("LOGIN|||" + username + "|||auto");
                    String resp = in.readLine();
                    if (resp != null && resp.startsWith("AUTH_OK")) {
                        connected = true;
                        addBubble("", "✅ Reconnected!", "", false, true);
                        startListening();
                        return;
                    }
                } catch (Exception e) { /* retry */ }
            }
            addBubble("", "❌ Could not reconnect. Please restart.", "", false, true);
        }).start();
    }

    // ==================== Helpers ====================

    private void styleList(JList<String> list) {
        list.setBackground(bgSidebar);
        list.setForeground(textPrimary);
        list.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        list.setFixedCellHeight(44);
        list.setSelectionBackground(accent.darker());
        list.setSelectionForeground(Color.WHITE);
        list.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
    }

    private JButton makeIconBtn(String icon) {
        JButton btn = new JButton(icon);
        btn.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 16));
        btn.setForeground(textSecondary);
        btn.setBackground(bgHeader);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { btn.setForeground(accent); }
            public void mouseExited(MouseEvent e) { btn.setForeground(textSecondary); }
        });
        return btn;
    }

    private String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}