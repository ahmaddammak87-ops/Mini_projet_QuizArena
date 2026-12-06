package quizarena.client;

import quizarena.jms.EventSubscriber;
import quizarena.net.TcpGameClient;
import quizarena.net.UdpClient;
import quizarena.rmi.IGameService;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.swing.*;
import java.util.Hashtable;

/** Usage : ClientMain [adresseServeur]  (localhost par defaut). */
public class ClientMain {
    public static void main(String[] args) {
        final String host = args.length > 0 ? args[0] : "localhost";
        try {
            // Look and feel Metal : respecte les couleurs des boutons (bonne/mauvaise reponse)
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // look and feel par defaut
        }
        SwingUtilities.invokeLater(() -> demarrer(host));
    }

    private static void demarrer(String host) {
        String pseudo = JOptionPane.showInputDialog(null, "Votre pseudo :", "QuizArena", JOptionPane.QUESTION_MESSAGE);
        if (pseudo == null || pseudo.trim().isEmpty()) {
            return;
        }
        pseudo = pseudo.trim();
        try {
            // JNDI + RMI : recherche du service dans l'annuaire
            Hashtable<String, String> env = new Hashtable<>();
            env.put(Context.PROVIDER_URL, "rmi://" + host + ":1099");
            IGameService service = (IGameService) new InitialContext(env).lookup(IGameService.NOM_JNDI);
            if (!service.rejoindre(pseudo)) {
                JOptionPane.showMessageDialog(null, "Pseudo invalide ou deja pris.\n(1 a 15 caracteres : lettres, chiffres, _ ou -)", "QuizArena", JOptionPane.WARNING_MESSAGE);
                return;
            }

            GameFrame frame = new GameFrame(service, pseudo);
            TcpGameClient tcp = new TcpGameClient(host, frame::afficherQuestion, frame::afficherMessage);
            tcp.connecter(pseudo);
            frame.setTcp(tcp);

            UdpClient udp = new UdpClient(host, pseudo, frame::afficherTick);
            udp.demarrer();

            EventSubscriber jms = new EventSubscriber("tcp://" + host + ":61616", frame::afficherEvenement);
            frame.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override
                public void windowClosing(java.awt.event.WindowEvent e) {
                    try {
                        jms.close();
                    } catch (Exception ignored) {
                        // fermeture
                    }
                    udp.fermer();
                    tcp.fermer();
                }
            });
            frame.setVisible(true);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null,
                    "Connexion impossible a " + host + " :\n" + e.getMessage() + "\n\nLe serveur est-il demarre ?",
                    "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }
}
