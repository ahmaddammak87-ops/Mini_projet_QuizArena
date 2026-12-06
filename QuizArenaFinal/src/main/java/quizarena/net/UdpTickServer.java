package quizarena.net;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Serveur UDP (cf. TP4) : recoit les sondes "HB|pseudo" des joueurs, retient leur adresse,
 * puis leur envoie le compte a rebours "TICK|n". Un paquet perdu n'est pas grave.
 */
public class UdpTickServer extends Thread {
    public static final int PORT = 9999;
    private static final long DELAI_MS = 15_000;

    private final int port;
    private final Map<SocketAddress, Object[]> joueurs = new ConcurrentHashMap<>(); // {pseudo, dernierVu}
    private volatile DatagramSocket socket;

    public UdpTickServer(int port) {
        super("udp-tick-server");
        this.port = port;
        setDaemon(true);
    }

    @Override
    public void run() {
        try (DatagramSocket s = new DatagramSocket(null)) {
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(port));
            socket = s;
            byte[] buf = new byte[256];
            while (!isInterrupted()) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                s.receive(p);
                String msg = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
                if (msg.startsWith("HB|")) {
                    joueurs.put(p.getSocketAddress(), new Object[]{msg.substring(3), System.currentTimeMillis()});
                }
            }
        } catch (Exception e) {
            if (!isInterrupted()) {
                System.err.println("[UDP] arret : " + e.getMessage());
            }
        }
    }

    /** Envoie le temps restant a tous les joueurs recemment vus. */
    public void tick(int secondes) {
        DatagramSocket s = socket;
        if (s == null) {
            return;
        }
        byte[] data = ("TICK|" + secondes).getBytes(StandardCharsets.UTF_8);
        long now = System.currentTimeMillis();
        for (Map.Entry<SocketAddress, Object[]> e : joueurs.entrySet()) {
            if (now - (Long) e.getValue()[1] <= DELAI_MS) {
                try {
                    s.send(new DatagramPacket(data, data.length, e.getKey()));
                } catch (Exception ignored) {
                    // paquet perdu : sans consequence en UDP
                }
            }
        }
    }

    public List<String> getEnLigne() {
        long now = System.currentTimeMillis();
        Set<String> res = new TreeSet<>();
        for (Object[] v : joueurs.values()) {
            if (now - (Long) v[1] <= DELAI_MS) {
                res.add((String) v[0]);
            }
        }
        return new ArrayList<>(res);
    }
}
