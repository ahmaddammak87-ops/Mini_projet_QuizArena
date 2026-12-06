package quizarena.net;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.security.KeyStore;

/**
 * Chiffrement SSL/TLS du canal TCP du jeu.
 * - serveur : keystore "serveur.jks" (cle privee + certificat auto-signe)
 * - client  : truststore "client-truststore.jks" (certificat public uniquement)
 * Mots de passe de demonstration : a changer en production.
 */
public final class SslUtil {
    private static final char[] MOT_DE_PASSE = "quizarena".toCharArray();

    private SslUtil() { }

    public static SSLServerSocketFactory fabriqueServeur() throws Exception {
        KeyStore ks = charger("/serveur.jks");
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(ks, MOT_DE_PASSE);
        SSLContext ctx = SSLContext.getInstance("TLSv1.2");
        ctx.init(kmf.getKeyManagers(), null, null);
        return ctx.getServerSocketFactory();
    }

    public static SSLSocketFactory fabriqueClient() throws Exception {
        KeyStore ts = charger("/client-truststore.jks");
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(ts);
        SSLContext ctx = SSLContext.getInstance("TLSv1.2");
        ctx.init(null, tmf.getTrustManagers(), null);
        return ctx.getSocketFactory();
    }

    private static KeyStore charger(String ressource) throws Exception {
        KeyStore ks = KeyStore.getInstance("JKS");
        try (InputStream in = SslUtil.class.getResourceAsStream(ressource)) {
            if (in == null) {
                throw new IllegalStateException("Fichier introuvable dans le classpath : " + ressource);
            }
            ks.load(in, MOT_DE_PASSE);
        }
        return ks;
    }
}
