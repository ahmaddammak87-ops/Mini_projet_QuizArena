package quizarena.net;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.function.IntConsumer;

/** Client UDP : une sonde toutes les 3 s, et ecoute du compte a rebours sur le meme socket. */
public class UdpClient {
    private final DatagramSocket socket;
    private final InetAddress serveur;
    private final String pseudo;
    private final IntConsumer onTick;

    public UdpClient(String host, String pseudo, IntConsumer onTick) throws Exception {
        this.socket = new DatagramSocket();
        this.serveur = InetAddress.getByName(host);
        this.pseudo = pseudo;
        this.onTick = onTick;
    }

    public void demarrer() {
        Thread emetteur = new Thread(() -> {
            byte[] data = ("HB|" + pseudo).getBytes(StandardCharsets.UTF_8);
            try {
                while (!socket.isClosed()) {
                    socket.send(new DatagramPacket(data, data.length, serveur, UdpTickServer.PORT));
                    Thread.sleep(3000);
                }
            } catch (Exception ignored) {
                // arret
            }
        }, "udp-sonde");
        Thread recepteur = new Thread(() -> {
            byte[] buf = new byte[256];
            try {
                while (!socket.isClosed()) {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    socket.receive(p);
                    String m = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
                    if (m.startsWith("TICK|")) {
                        onTick.accept(Integer.parseInt(m.substring(5)));
                    }
                }
            } catch (Exception ignored) {
                // arret
            }
        }, "udp-tick");
        emetteur.setDaemon(true);
        recepteur.setDaemon(true);
        emetteur.start();
        recepteur.start();
    }

    public void fermer() {
        socket.close();
    }
}
