package quizarena.net;

import quizarena.model.Question;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.function.Consumer;

/** Client TCP : un thread lit les objets du serveur, l'interface envoie les reponses. */
public class TcpGameClient extends Thread {
    private Socket socket;
    private final String host;
    private final Consumer<Question> onQuestion;
    private final Consumer<String> onMessage;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    public TcpGameClient(String host, Consumer<Question> onQuestion, Consumer<String> onMessage) {
        super("tcp-game-client");
        this.host = host;
        this.onQuestion = onQuestion;
        this.onMessage = onMessage;
        setDaemon(true);
    }

    public void connecter(String pseudo) throws IOException {
        try {
            socket = SslUtil.fabriqueClient().createSocket(); // TLS : verifie le certificat du serveur
        } catch (Exception e) {
            throw new IOException("Configuration SSL impossible : " + e.getMessage(), e);
        }
        socket.connect(new InetSocketAddress(host, TcpGameServer.PORT), 3000);
        ((javax.net.ssl.SSLSocket) socket).startHandshake();
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();
        in = new ObjectInputStream(socket.getInputStream());
        envoyer("JOIN|" + pseudo);
        start();
    }

    public synchronized void envoyer(String message) throws IOException {
        out.writeObject(message);
        out.flush();
    }

    @Override
    public void run() {
        try {
            while (true) {
                Object o = in.readObject();
                if (o instanceof Question) {
                    onQuestion.accept((Question) o);
                } else if (o instanceof String) {
                    onMessage.accept((String) o);
                }
            }
        } catch (IOException | ClassNotFoundException e) {
            onMessage.accept("Connexion au serveur perdue.");
        }
    }

    public void fermer() {
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
            // deja ferme
        }
    }
}
