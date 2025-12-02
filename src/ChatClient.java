import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.URI;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class ChatClient extends JFrame {

    private final Theme theme = Theme.light();

    private JPanel messagesPanel;
    private JScrollPane messagesScroll;
    private JTextField inputField;
    private JButton sendButton;

    private DefaultListModel<String> userListModel;
    private JList<String> userList;

    private JLabel statusLabel;

    private WebSocketClient socket;

    private String username;
    private String password;
    private String mode; // LOGIN / REGISTER
    private final String serverUri;

    private boolean authed = false;

    private static final DateTimeFormatter TS_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    public ChatClient(String serverUri) {
        this.serverUri = serverUri;

        setTitle("CHAT — Client");
        setSize(920, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        initLook();
        initGui();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                try { if (socket != null) socket.close(); } catch (Exception ignored) {}
                dispose();
                System.exit(0);
            }
        });

        if (!showAuthDialog()) {
            dispose();
            System.exit(0);
        }

        connect();
    }

    private void initLook() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) {}
    }

    private void initGui() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(new EmptyBorder(14, 14, 14, 14));
        root.setBackground(theme.bg);
        setContentPane(root);

        // Header
        JPanel header = new RoundedPanel(theme.card, 18);
        header.setLayout(new BorderLayout(12, 12));
        header.setBorder(new EmptyBorder(14, 16, 14, 16));

        JLabel title = new JLabel("Chat Multifuncțional");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(theme.text);

        statusLabel = new JLabel("Deconectat");
        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        statusLabel.setForeground(theme.muted);

        header.add(title, BorderLayout.WEST);
        header.add(statusLabel, BorderLayout.EAST);

        root.add(header, BorderLayout.NORTH);

        // Center split: messages + users
        JPanel center = new JPanel(new BorderLayout(12, 12));
        center.setOpaque(false);

        // Messages card
        JPanel msgCard = new RoundedPanel(theme.card, 18);
        msgCard.setLayout(new BorderLayout(10, 10));
        msgCard.setBorder(new EmptyBorder(12, 12, 12, 12));

        messagesPanel = new JPanel();
        messagesPanel.setLayout(new BoxLayout(messagesPanel, BoxLayout.Y_AXIS));
        messagesPanel.setBackground(theme.card);

        messagesScroll = new JScrollPane(messagesPanel);
        messagesScroll.setBorder(BorderFactory.createEmptyBorder());
        messagesScroll.getViewport().setBackground(theme.card);
        messagesScroll.getVerticalScrollBar().setUnitIncrement(16);

        msgCard.add(messagesScroll, BorderLayout.CENTER);

        // Input row
        JPanel inputRow = new JPanel(new BorderLayout(10, 10));
        inputRow.setOpaque(false);

        inputField = new JTextField();
        inputField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        inputField.setBorder(BorderFactory.createCompoundBorder(
                new RoundedBorder(theme.border, 14),
                new EmptyBorder(10, 12, 10, 12)
        ));
        inputField.setBackground(Color.WHITE);
        inputField.setEnabled(false);

        sendButton = new ModernButton("Trimite", theme.accent);
        sendButton.setEnabled(false);

        inputRow.add(inputField, BorderLayout.CENTER);
        inputRow.add(sendButton, BorderLayout.EAST);

        msgCard.add(inputRow, BorderLayout.SOUTH);

        // Users card
        JPanel usersCard = new RoundedPanel(theme.card, 18);
        usersCard.setLayout(new BorderLayout(10, 10));
        usersCard.setBorder(new EmptyBorder(12, 12, 12, 12));

        JLabel usersTitle = new JLabel("Utilizatori online");
        usersTitle.setFont(new Font("Segoe UI", Font.BOLD, 13));
        usersTitle.setForeground(theme.text);

        userListModel = new DefaultListModel<>();
        userList = new JList<>(userListModel);
        userList.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        userList.setBorder(new EmptyBorder(8, 8, 8, 8));
        userList.setBackground(Color.WHITE);
        userList.setSelectionBackground(new Color(230, 240, 255));
        userList.setSelectionForeground(theme.text);

        JScrollPane us = new JScrollPane(userList);
        us.setBorder(BorderFactory.createCompoundBorder(
                new RoundedBorder(theme.border, 14),
                BorderFactory.createEmptyBorder()
        ));
        us.getViewport().setBackground(Color.WHITE);
        us.setPreferredSize(new Dimension(240, 0));

        usersCard.add(usersTitle, BorderLayout.NORTH);
        usersCard.add(us, BorderLayout.CENTER);

        center.add(msgCard, BorderLayout.CENTER);
        center.add(usersCard, BorderLayout.EAST);

        root.add(center, BorderLayout.CENTER);

        // Actions
        sendButton.addActionListener(e -> sendMessage());
        inputField.addActionListener(e -> sendMessage());

        addSystem("Bun venit pe Chat Multifuncțional!");
        addSystem("Te rog să te autentifici sau să te înregistrezi.");
        addSystem("Format: AUTH|REGISTER|user|pass sau AUTH|LOGIN|user|pass");
    }

    private boolean showAuthDialog() {
        JPanel panel = new JPanel(new GridLayout(3, 2, 8, 8));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        JComboBox<String> modeBox = new JComboBox<>(new String[]{"LOGIN", "REGISTER"});
        JTextField userField = new JTextField();
        JPasswordField passField = new JPasswordField();

        panel.add(new JLabel("Mod:"));
        panel.add(modeBox);
        panel.add(new JLabel("Username:"));
        panel.add(userField);
        panel.add(new JLabel("Parolă:"));
        panel.add(passField);

        int result = JOptionPane.showConfirmDialog(
                this, panel, "Autentificare / Înregistrare",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) return false;

        String u = userField.getText().trim();
        String p = new String(passField.getPassword()).trim();

        if (u.isEmpty() || p.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Completează username și parolă!");
            return showAuthDialog();
        }

        this.mode = (String) modeBox.getSelectedItem();
        this.username = u;
        this.password = p;
        return true;
    }

    private void connect() {
        setStatus("Conectare…", theme.muted);

        try {
            socket = new WebSocketClient(new URI(serverUri)) {
                @Override
                public void onOpen(ServerHandshake handshakedata) {
                    String authMsg = "AUTH|" + mode + "|" + username + "|" + password;
                    send(authMsg);
                }

                @Override
                public void onMessage(String message) {
                    SwingUtilities.invokeLater(() -> handleServerMessage(message));
                }

                @Override
                public void onClose(int code, String reason, boolean remote) {
                    SwingUtilities.invokeLater(() -> {
                        authed = false;
                        setStatus("Deconectat", theme.muted);
                        inputField.setEnabled(false);
                        sendButton.setEnabled(false);
                        addSystem("Conexiune închisă: " + (reason == null ? "" : reason));
                    });
                }

                @Override
                public void onError(Exception ex) {
                    SwingUtilities.invokeLater(() -> addError("Eroare: " + ex.getMessage()));
                }
            };

            // nu blocăm UI
            new Thread(socket::connect, "ws-connect").start();

        } catch (Exception e) {
            addError("URI invalid: " + e.getMessage());
            setStatus("Deconectat", theme.muted);
        }
    }

    private void handleServerMessage(String msg) {
        if (msg == null) return;

        if (msg.startsWith("INFO|")) {
            addSystem(msg.substring(5));
            return;
        }

        if (msg.startsWith("ERROR|")) {
            addError(msg.substring(6));
            return;
        }

        if (msg.startsWith("AUTH_OK|")) {
            authed = true;
            setStatus("Conectat ca " + msg.substring(8), theme.ok);
            inputField.setEnabled(true);
            sendButton.setEnabled(true);
            addSystem("Autentificat cu succes.");
            return;
        }

        if (msg.startsWith("AUTH_FAIL|")) {
            authed = false;
            setStatus("Autentificare eșuată", theme.bad);
            inputField.setEnabled(false);
            sendButton.setEnabled(false);
            JOptionPane.showMessageDialog(this, "Autentificare eșuată: " + msg.substring(10));
            return;
        }

        if (msg.startsWith("USERS|")) {
            updateUsers(msg.substring(6));
            return;
        }

        // Istoric global: HMSG|sender|text|tsMillis
        if (msg.startsWith("HMSG|")) {
            String[] p = msg.split("\\|", 4);
            if (p.length >= 3) {
                String sender = p[1];
                String text = p[2];
                String ts = (p.length == 4) ? p[3] : "";
                addChat(sender, text, sender.equalsIgnoreCase(username), parseTs(ts));
            }
            return;
        }

        // Istoric PM: HPM|from|to|text|tsMillis
        if (msg.startsWith("HPM|")) {
            String[] p = msg.split("\\|", 5);
            if (p.length >= 4) {
                String from = p[1];
                String to = p[2];
                String text = p[3];
                String ts = (p.length == 5) ? p[4] : "";
                boolean mine = from.equalsIgnoreCase(username);
                addPm(from, to, text, mine, parseTs(ts));
            }
            return;
        }

        // MSG|sender|text
        if (msg.startsWith("MSG|")) {
            String[] p = msg.split("\\|", 3);
            if (p.length == 3) {
                String sender = p[1];
                String text = p[2];
                addChat(sender, text, sender.equalsIgnoreCase(username), System.currentTimeMillis());
            }
            return;
        }

        // PM|from|to|text
        if (msg.startsWith("PM|")) {
            String[] p = msg.split("\\|", 4);
            if (p.length == 4) {
                String from = p[1];
                String to = p[2];
                String text = p[3];
                boolean mine = from.equalsIgnoreCase(username);
                addPm(from, to, text, mine, System.currentTimeMillis());
            }
            return;
        }

        addSystem(msg);
    }

    private long parseTs(String tsMillis) {
        try { return Long.parseLong(tsMillis); } catch (Exception e) { return System.currentTimeMillis(); }
    }

    private void updateUsers(String csv) {
        userListModel.clear();
        if (csv == null || csv.isBlank()) return;
        String[] arr = csv.split(",");
        for (String u : arr) {
            u = u.trim();
            if (!u.isEmpty()) userListModel.addElement(u);
        }
    }

    private void setStatus(String text, Color color) {
        statusLabel.setText(text);
        statusLabel.setForeground(color);
    }

    private void sendMessage() {
        if (!authed || socket == null || !socket.isOpen()) return;

        String text = inputField.getText().trim();
        if (text.isEmpty()) return;

        String selected = userList.getSelectedValue();
        if (selected != null && !selected.isBlank() && !selected.equalsIgnoreCase(username)) {
            socket.send("/w " + selected + " " + text);
        } else {
            socket.send(text);
        }
        inputField.setText("");
    }

    // ===== UI helpers (bubbles) =====

    private void addSystem(String text) {
        addBubble(makeBubble("SISTEM", text, theme.sysBubble, false, System.currentTimeMillis()));
    }

    private void addError(String text) {
        addBubble(makeBubble("EROARE", text, theme.errBubble, false, System.currentTimeMillis()));
    }

    private void addChat(String sender, String text, boolean mine, long tsMillis) {
        Color bg = mine ? theme.myBubble : theme.otherBubble;
        addBubble(makeBubble(sender, text, bg, mine, tsMillis));
    }

    private void addPm(String from, String to, String text, boolean mine, long tsMillis) {
        String title = "[PM] " + from + " → " + to;
        Color bg = mine ? theme.myPm : theme.otherPm;
        addBubble(makeBubble(title, text, bg, mine, tsMillis));
    }

    private JPanel makeBubble(String title, String text, Color bg, boolean alignRight, long tsMillis) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(6, 6, 6, 6));

        JPanel bubble = new RoundedPanel(bg, 16);
        bubble.setLayout(new BorderLayout(8, 6));
        bubble.setBorder(new EmptyBorder(10, 12, 10, 12));

        JLabel t = new JLabel(title + "  •  " + TS_FMT.format(Instant.ofEpochMilli(tsMillis)));
        t.setFont(new Font("Segoe UI", Font.BOLD, 12));
        t.setForeground(theme.text);

        JTextArea body = new JTextArea(text);
        body.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        body.setForeground(theme.text);
        body.setOpaque(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setEditable(false);

        bubble.add(t, BorderLayout.NORTH);
        bubble.add(body, BorderLayout.CENTER);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(bubble, alignRight ? BorderLayout.EAST : BorderLayout.WEST);

        // limităm lățimea bulei
        bubble.setMaximumSize(new Dimension(520, Integer.MAX_VALUE));

        row.add(wrap, BorderLayout.CENTER);
        return row;
    }

    private void addBubble(JPanel bubbleRow) {
        messagesPanel.add(bubbleRow);
        messagesPanel.add(Box.createVerticalStrut(4));
        messagesPanel.revalidate();
        SwingUtilities.invokeLater(() -> {
            JScrollBar bar = messagesScroll.getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        });
    }

    // ===== small UI classes =====

    private static final class Theme {
        final Color bg, card, text, muted, border, accent, ok, bad;
        final Color myBubble, otherBubble, sysBubble, errBubble, myPm, otherPm;

        private Theme(Color bg, Color card, Color text, Color muted, Color border, Color accent) {
            this.bg = bg;
            this.card = card;
            this.text = text;
            this.muted = muted;
            this.border = border;
            this.accent = accent;
            this.ok = new Color(28, 140, 88);
            this.bad = new Color(190, 45, 45);

            this.myBubble = new Color(226, 242, 255);
            this.otherBubble = new Color(245, 245, 245);
            this.sysBubble = new Color(238, 248, 240);
            this.errBubble = new Color(255, 235, 235);
            this.myPm = new Color(235, 230, 255);
            this.otherPm = new Color(250, 238, 220);
        }

        static Theme light() {
            return new Theme(
                    new Color(245, 246, 248),
                    Color.WHITE,
                    new Color(25, 28, 33),
                    new Color(110, 116, 128),
                    new Color(220, 224, 231),
                    new Color(45, 126, 255)
            );
        }
    }

    private static final class RoundedPanel extends JPanel {
        private final Color bg;
        private final int radius;

        RoundedPanel(Color bg, int radius) {
            this.bg = bg;
            this.radius = radius;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), radius, radius);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class RoundedBorder extends LineBorder {
        private final int radius;

        RoundedBorder(Color color, int radius) {
            super(color, 1, true);
            this.radius = radius;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(lineColor);
            g2.drawRoundRect(x, y, width - 1, height - 1, radius, radius);
            g2.dispose();
        }
    }

    private static final class ModernButton extends JButton {
        private final Color fill;

        ModernButton(String text, Color fill) {
            super(text);
            this.fill = fill;
            setFont(new Font("Segoe UI", Font.BOLD, 13));
            setForeground(Color.WHITE);
            setFocusPainted(false);
            setBorder(new EmptyBorder(10, 16, 10, 16));
            setContentAreaFilled(false);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            Color bg = isEnabled() ? fill : new Color(170, 176, 188);
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);

            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ChatClient("ws://localhost:8080").setVisible(true));
    }
}
