package quizarena.rmi;

import quizarena.game.GameEngine;
import quizarena.model.Score;
import quizarena.net.UdpTickServer;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;

public class GameServiceImpl extends UnicastRemoteObject implements IGameService {
    private static final long serialVersionUID = 1L;

    private final transient GameEngine engine;
    private final transient UdpTickServer udp;

    public GameServiceImpl(GameEngine engine, UdpTickServer udp) throws RemoteException {
        super(1100); // port fixe de l objet distant (a ouvrir dans le pare-feu)
        this.engine = engine;
        this.udp = udp;
    }

    @Override
    public boolean rejoindre(String pseudo) {
        return engine.rejoindre(pseudo);
    }

    @Override
    public String demarrerPartie() {
        return engine.demarrer();
    }

    @Override
    public Score[] getClassement() {
        return engine.classement();
    }

    @Override
    public String getEtat() {
        return engine.etat();
    }

    @Override
    public String[] getJoueursEnLigne() {
        return udp.getEnLigne().toArray(new String[0]);
    }
}
