package quizarena.rmi;

import quizarena.model.Score;

import java.rmi.Remote;
import java.rmi.RemoteException;

/** Interface distante du jeu (RMI), publiee dans l'annuaire via JNDI. */
public interface IGameService extends Remote {
    String NOM_JNDI = "GameService";

    boolean rejoindre(String pseudo) throws RemoteException;

    String demarrerPartie() throws RemoteException;

    Score[] getClassement() throws RemoteException;

    String getEtat() throws RemoteException;

    String[] getJoueursEnLigne() throws RemoteException;
}
