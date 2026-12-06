package quizarena.server;

import quizarena.game.GameEngine;
import quizarena.jms.BrokerStarter;
import quizarena.jms.EventPublisher;
import quizarena.net.TcpGameServer;
import quizarena.net.UdpTickServer;
import quizarena.rmi.GameServiceImpl;
import quizarena.rmi.IGameService;

import javax.naming.Context;

import javax.naming.InitialContext;
import java.rmi.registry.LocateRegistry;

/** Demarre le broker JMS, les serveurs TCP/UDP, le RMIRegistry puis publie le service par JNDI. */
public class ServerMain {
    public static void main(String[] args) throws Exception {
        // Option -Dquizarena.hote=<IP> : adresse annoncee aux clients RMI (reseau local ou Docker)
        String hote = System.getProperty("quizarena.hote");
        if (hote != null) {
            System.setProperty("java.rmi.server.hostname", hote);
        }

        BrokerStarter broker = new BrokerStarter();
        broker.demarrer();
        EventPublisher evenements = new EventPublisher("tcp://localhost:61616");

        TcpGameServer tcp = new TcpGameServer(TcpGameServer.PORT);
        UdpTickServer udp = new UdpTickServer(UdpTickServer.PORT);
        GameEngine engine = new GameEngine(15, 4000, 10, evenements, tcp::diffuser, udp::tick);
        tcp.setEngine(engine);
        tcp.start();
        udp.start();
        System.out.println("[UDP] Compte a rebours et sondes sur le port " + UdpTickServer.PORT);

        LocateRegistry.createRegistry(1099);
        System.out.println("[RMI] RMIRegistry actif sur le port 1099");
        Context ctx = new InitialContext(); // lit jndi.properties
        ctx.rebind(IGameService.NOM_JNDI, new GameServiceImpl(engine, udp));
        System.out.println("[JNDI] Service publie sous le nom \"" + IGameService.NOM_JNDI + "\"");

        System.out.println("=== QuizArena : serveur pret ===");
        Thread.currentThread().join();
    }
}
