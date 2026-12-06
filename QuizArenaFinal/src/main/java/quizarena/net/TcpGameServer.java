package quizarena.net;

import quizarena.game.GameEngine;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Serveur TCP multi-threads (cf. TP2 et TP3) : un thread ClientProcess par joueur.
 * Serveur -> client : objets Question et chaines. Client -> serveur : "JOIN|pseudo", "ANS|id|choix", "JOKER|id", "CHAT|texte", "MP|cible|texte".
 */
public class TcpGameServer extends Thread {
    public static final int PORT = 5000;

    private final int port;
    private final List<ClientProcess> joueurs = new CopyOnWriteArrayList<>();
    private GameEngine engine;
    private int nbClients = 0;

    public TcpGameServer(int port) {
        super("tcp-game-server");
        this.port = port;
        setDaemon(true);
    }

    public void setEngine(GameEngine engine) {
        this.engine = engine;
    }

    @Override
    public void run() {
        try (ServerSocket serveur = SslUtil.fabriqueServeur().createServerSocket(port)) { // TLS
            System.out.println("[TCP] Serveur de jeu (SSL/TLS) sur le port " + port);
            while (!isInterrupted()) {
                Socket s = serveur.accept();
                ClientProcess cp = new ClientProcess(s, ++nbClients);
                joueurs.add(cp);
                cp.start();
            }
        } catch (Exception e) {
            System.err.println("[TCP] arret : " + e.getMessage());
        }
    }

    /** Envoie un objet (Question) a tous les joueurs connectes. */
    public void diffuser(Object o) {
        for (ClientProcess c : joueurs) {
            c.envoyer(o);
        }
    }

    private class ClientProcess extends Thread {
        private final Socket socket;
        private final int numero;
        private ObjectOutputStream out;
        private volatile String pseudo;

        ClientProcess(Socket socket, int numero) {
            super("joueur-" + numero);
            this.socket = socket;
            this.numero = numero;
        }

        @Override
        public void run() {
            System.out.println("[TCP] joueur n" + numero + " connecte : " + socket.getRemoteSocketAddress());
            try {
                out = new ObjectOutputStream(socket.getOutputStream());
                out.flush();
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
                envoyer("Vous etes le joueur numero " + numero);
                while (true) {
                    String msg = (String) in.readObject();
                    String[] p = msg.split("\\|");
                    if (p[0].equals("JOIN")) {
                        pseudo = p[1];
                        engine.setConnecte(pseudo, true);
                        diffuser("SYS|" + pseudo + " a rejoint le chat");
                    } else if (p[0].equals("ANS") && pseudo != null) {
                        envoyer("RESULTAT|" + engine.repondre(pseudo, Integer.parseInt(p[1]), Integer.parseInt(p[2])));
                    } else if (p[0].equals("JOKER") && pseudo != null) {
                        int[] cache = engine.joker(pseudo, Integer.parseInt(p[1]));
                        envoyer(cache == null ? "JOKER|NON" : "JOKER|" + cache[0] + "|" + cache[1]);
                    } else if (p[0].equals("MP") && pseudo != null) {
                        messagePrive(msg.split("\\|", 3)); // MP|cible|texte
                    } else if (p[0].equals("CHAT") && pseudo != null && msg.length() > 5) {
                        diffuser("CHAT|" + pseudo + "|" + msg.substring(5)); // chat entre joueurs
                    }
                }
            } catch (IOException | ClassNotFoundException | RuntimeException e) {
                // deconnexion du joueur
            } finally {
                joueurs.remove(this);
                if (pseudo != null) {
                    engine.setConnecte(pseudo, false);
                    diffuser("SYS|" + pseudo + " a quitte le chat");
                }
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // deja ferme
                }
                System.out.println("[TCP] joueur n" + numero + " deconnecte");
            }
        }

        /** Message prive : seuls l'expediteur et le destinataire le recoivent. */
        private void messagePrive(String[] parts) {
            if (parts.length < 3 || parts[2].trim().isEmpty()) {
                envoyer("SYS|Usage : /w pseudo message");
                return;
            }
            for (ClientProcess c : joueurs) {
                if (parts[1].equals(c.pseudo)) {
                    String m = "MP|" + pseudo + "|" + parts[1] + "|" + parts[2];
                    c.envoyer(m);
                    if (c != this) {
                        envoyer(m);
                    }
                    return;
                }
            }
            envoyer("SYS|Joueur introuvable ou hors ligne : " + parts[1]);
        }

        synchronized void envoyer(Object o) {
            try {
                if (out != null) {
                    out.writeObject(o);
                    out.flush();
                    out.reset();
                }
            } catch (IOException e) {
                // le thread de lecture nettoiera
            }
        }
    }
}
