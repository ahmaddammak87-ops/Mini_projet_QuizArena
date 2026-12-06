package quizarena.game;

import java.util.ArrayList;
import java.util.List;

/** Banque de 20 questions sur le cours Developpement d'applications reparties. */
public final class QuestionBank {
    private QuestionBank() { }

    /** {categorie, texte, choixA, choixB, choixC, choixD, indexBonneReponse} */
    public static List<String[]> brut() {
        List<String[]> q = new ArrayList<>();
        q.add(new String[]{"Sockets", "Quelle classe Java cree un serveur TCP ?", "DatagramSocket", "URL", "ServerSocket", "Thread", "2"});
        q.add(new String[]{"Sockets", "Quel protocole est en mode non connecte ?", "TCP", "HTTP", "UDP", "FTP", "2"});
        q.add(new String[]{"Sockets", "Quelle classe Java represente un paquet UDP ?", "Socket", "DatagramPacket", "ServerSocket", "InetAddress", "1"});
        q.add(new String[]{"Sockets", "Quelle methode du ServerSocket attend un client ?", "listen()", "connect()", "accept()", "bind()", "2"});
        q.add(new String[]{"Sockets", "Dans un serveur multi-thread, combien de threads de service par client ?", "Un seul pour tous", "Un par client", "Aucun", "Un par message", "1"});
        q.add(new String[]{"RMI", "Quel est le port par defaut du RMIRegistry ?", "8080", "1099", "9999", "1521", "1"});
        q.add(new String[]{"RMI", "Quelle interface doit etendre une interface distante RMI ?", "Serializable", "Runnable", "Remote", "Comparable", "2"});
        q.add(new String[]{"RMI", "Quelle exception declarent les methodes distantes ?", "IOException", "RemoteException", "SQLException", "InterruptedException", "1"});
        q.add(new String[]{"RMI", "Quelle classe demarre un registre RMI ?", "LocateRegistry", "Thread", "InitialContext", "ServerSocket", "0"});
        q.add(new String[]{"RMI", "Que represente le stub cote client ?", "Le serveur de noms", "Le broker JMS", "Un thread", "Le mandataire local de l'objet distant", "3"});
        q.add(new String[]{"Objets", "Quelle interface permet d'envoyer un objet par copie (socket, RMI) ?", "Runnable", "Serializable", "Comparable", "Cloneable", "1"});
        q.add(new String[]{"CORBA", "Quel langage decrit les interfaces CORBA ?", "WSDL", "JSON", "XML", "IDL", "3"});
        q.add(new String[]{"CORBA", "Que signifie ORB ?", "Object Request Broker", "Online Remote Bus", "Object Remote Binding", "Open Request Bridge", "0"});
        q.add(new String[]{"CORBA", "Quel outil du JDK 8 compile un fichier IDL ?", "javac", "rmic", "idlj", "jar", "2"});
        q.add(new String[]{"JNDI", "A quoi sert JNDI ?", "Annuaire de noms (lookup d'objets)", "Compiler du Java", "Chiffrer les flux", "Dessiner une interface", "0"});
        q.add(new String[]{"JNDI", "Quelle methode JNDI recherche un objet dans l'annuaire ?", "bind()", "lookup()", "rebind()", "close()", "1"});
        q.add(new String[]{"JMS", "Quel modele JMS envoie un message a tous les abonnes ?", "Queue", "Topic", "Socket", "Stub", "1"});
        q.add(new String[]{"JMS", "Quel est le port par defaut du broker ActiveMQ ?", "61616", "3306", "5000", "1234", "0"});
        q.add(new String[]{"JMS", "Quelle interface recoit les messages JMS de facon asynchrone ?", "MessageProducer", "Connection", "Session", "MessageListener", "3"});
        q.add(new String[]{"Threads", "Quel mot-cle protege une ressource partagee entre threads ?", "synchronized", "static", "final", "volatile", "0"});
        return q;
    }
}
