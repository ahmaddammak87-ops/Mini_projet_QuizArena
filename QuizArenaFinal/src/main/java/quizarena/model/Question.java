package quizarena.model;

import java.io.Serializable;

/** Question envoyee aux joueurs par socket TCP sous forme d'objet (cf. TP2-2). */
public class Question implements Serializable {
    private static final long serialVersionUID = 2L;

    public final int id;
    public final int numero;
    public final int total;
    public final String categorie;
    public final String texte;
    public final String[] choix;
    public final int dureeSec;

    public Question(int id, int numero, int total, String categorie, String texte, String[] choix, int dureeSec) {
        this.id = id;
        this.numero = numero;
        this.total = total;
        this.categorie = categorie;
        this.texte = texte;
        this.choix = choix;
        this.dureeSec = dureeSec;
    }
}
