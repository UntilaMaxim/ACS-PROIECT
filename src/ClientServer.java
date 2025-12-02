import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import java.net.InetSocketAddress;
import java.sql.Timestamp;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ClientServer extends WebSocketServer {

    private final Map<WebSocket, String> users = new ConcurrentHashMap<>();

    public ClientServer(int port) {
        super(new InetSocketAddress(port));
    }

    @Override
    public void onStart() {
        System.out.println("Server pornit pe ws://localhost:" + getPort());
        DbUtil.initSchema();
    }

    @Override
    public void onOpen(WebSocket conn, ClientHandshake handshake) {
        System.out.println("Client conectat: " + conn.getRemoteSocketAddress());
        conn.send("INFO|Bun venit pe Chat Multifuncțional!");
        conn.send("INFO|Te rog să te autentifici sau să te înregistrezi.");
        conn.send("INFO|Format: AUTH|REGISTER|user|pass sau AUTH|LOGIN|user|pass");
    }

    @Override
    public void onClose(WebSocket conn, int code, String reason, boolean remote) {
        String nick = users.remove(conn);
        if (nick != null) {
            broadcast("INFO|** " + nick + " a ieșit **");
            broadcastUsers();
            System.out.println("Client deconectat: " + nick);
        } else {
            System.out.println("Client deconectat (neautentificat): " + conn.getRemoteSocketAddress());
        }
    }

    @Override
    public void onMessage(WebSocket conn, String message) {
        try {
            System.out.println("Mesaj primit: " + message);

            if (message.startsWith("AUTH|")) {
                handleAuth(conn, message);
                return;
            }

            String sender = users.get(conn);
            if (sender == null) {
                conn.send("ERROR|Trebuie să fii autentificat.");
                return;
            }

            if (message.startsWith("/w ")) {
                String[] parts = message.split("\\s+", 3);
                if (parts.length < 3) {
                    conn.send("ERROR|Format: /w <user> <mesaj>");
                    return;
                }

                String toUser = parts[1];
                String text = parts[2];

                WebSocket dest = getUserByName(toUser);
                if (dest == null) {
                    conn.send("ERROR|Utilizatorul nu este online.");
                    return;
                }

                String formatted = "PM|" + sender + "|" + toUser + "|" + text;
                dest.send(formatted);
                conn.send(formatted);

                DbUtil.saveMessage(sender, toUser, text);
                return;
            }

            String formatted = "MSG|" + sender + "|" + message;
            broadcast(formatted);
            DbUtil.saveMessage(sender, null, message);

        } catch (Exception ex) {
            System.out.println("SERVER ERROR: " + ex);
            try { conn.send("ERROR|Eroare server: " + ex.getMessage()); } catch (Exception ignored) {}
        }
    }

    private void handleAuth(WebSocket conn, String msg) {
        // AUTH|MODE|username|password
        String[] parts = msg.split("\\|", 4);
        if (parts.length < 4) {
            conn.send("AUTH_FAIL|Format invalid.");
            return;
        }

        String mode = parts[1].trim();
        String username = parts[2].trim();
        String password = parts[3];

        if (username.isEmpty() || password == null || password.isEmpty()) {
            conn.send("AUTH_FAIL|Username/parolă goale.");
            return;
        }

        if (!DbUtil.ping()) {
            conn.send("AUTH_FAIL|Baza de date nu este accesibilă (verifică docker + port).");
            return;
        }

        boolean ok;
        if ("REGISTER".equalsIgnoreCase(mode)) {
            ok = DbUtil.registerUser(username, password);
            if (!ok) {
                conn.send("AUTH_FAIL|Username deja folosit sau eroare DB.");
                return;
            }
        } else if ("LOGIN".equalsIgnoreCase(mode)) {
            ok = DbUtil.checkLogin(username, password);
            if (!ok) {
                conn.send("AUTH_FAIL|Nume sau parolă greșită.");
                return;
            }
        } else {
            conn.send("AUTH_FAIL|Mod necunoscut: " + mode);
            return;
        }

        users.put(conn, username);
        conn.send("AUTH_OK|" + username);

        // trimitem istoric (ultimele 50)
        for (DbUtil.MessageRow r : DbUtil.fetchLastMessages(50)) {
            String ts = (r.sentAt == null) ? "" : Long.toString(r.sentAt.getTime());
            if (r.receiver == null) {
                conn.send("HMSG|" + r.sender + "|" + r.content + "|" + ts);
            } else {
                conn.send("HPM|" + r.sender + "|" + r.receiver + "|" + r.content + "|" + ts);
            }
        }

        broadcast("INFO|** " + username + " a intrat în chat **");
        broadcastUsers();
    }

    private void broadcastUsers() {
        StringBuilder sb = new StringBuilder("USERS|");
        boolean first = true;
        for (String u : users.values()) {
            if (!first) sb.append(",");
            sb.append(u);
            first = false;
        }
        broadcast(sb.toString());
    }

    private WebSocket getUserByName(String name) {
        return users.entrySet()
                .stream()
                .filter(e -> e.getValue().equalsIgnoreCase(name))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
    }

    @Override
    public void onError(WebSocket conn, Exception ex) {
        System.out.println("Eroare server: " + ex);
    }

    public static void main(String[] args) throws Exception {
        int port = 8080;
        ClientServer server = new ClientServer(port);
        server.start();
        System.out.println("Server ascultă pe ws://localhost:" + port);
    }
}
