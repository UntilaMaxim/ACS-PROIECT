import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class Launcher extends JFrame {

    private ClientServer server;
    private JLabel status;

    public Launcher() {
        setTitle("CHAT — Launcher");
        setSize(520, 320);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(new EmptyBorder(16, 16, 16, 16));
        root.setBackground(new Color(245, 246, 248));
        setContentPane(root);

        JLabel title = new JLabel("Chat Multifuncțional — Launcher");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        root.add(title, BorderLayout.NORTH);

        status = new JLabel("Status: oprit");
        status.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        JButton start = new JButton("Pornește server (8080)");
        JButton stop = new JButton("Oprește server");
        JButton client = new JButton("Deschide client");

        start.setFont(new Font("Segoe UI", Font.BOLD, 13));
        stop.setFont(new Font("Segoe UI", Font.BOLD, 13));
        client.setFont(new Font("Segoe UI", Font.BOLD, 13));

        JPanel actions = new JPanel(new GridLayout(3, 1, 10, 10));
        actions.setOpaque(false);
        actions.add(start);
        actions.add(stop);
        actions.add(client);

        JPanel center = new JPanel(new BorderLayout(10, 10));
        center.setOpaque(false);
        center.add(actions, BorderLayout.CENTER);
        center.add(status, BorderLayout.SOUTH);

        root.add(center, BorderLayout.CENTER);

        start.addActionListener(e -> startServer());
        stop.addActionListener(e -> stopServer());
        client.addActionListener(e -> SwingUtilities.invokeLater(() -> new ChatClient("ws://localhost:8080").setVisible(true)));
    }

    private void startServer() {
        if (server != null) {
            status.setText("Status: server deja pornit");
            return;
        }
        try {
            server = new ClientServer(8080);
            server.start();
            status.setText("Status: server pornit pe ws://localhost:8080");
        } catch (Exception ex) {
            status.setText("Status: eroare la pornire " + ex.getMessage());
            server = null;
        }
    }

    private void stopServer() {
        if (server == null) {
            status.setText("Status: server deja oprit");
            return;
        }
        try {
            server.stop(1000);
        } catch (Exception ignored) {}
        server = null;
        status.setText("Status: oprit");
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Launcher().setVisible(true));
    }
}
