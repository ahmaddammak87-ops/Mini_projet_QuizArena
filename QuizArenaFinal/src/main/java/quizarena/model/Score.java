package quizarena.model;

import java.io.Serializable;

/** Ligne du classement, retournee par RMI. */
public class Score implements Serializable {
    private static final long serialVersionUID = 1L;

    public final String pseudo;
    public final int points;

    public Score(String pseudo, int points) {
        this.pseudo = pseudo;
        this.points = points;
    }
}
