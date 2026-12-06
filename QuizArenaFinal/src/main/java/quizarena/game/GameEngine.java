package quizarena.game;

import quizarena.model.Question;
import quizarena.model.Score;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Moteur de jeu. Ressource partagee entre les threads TCP et les appels RMI :
 * les methodes d'etat sont synchronisees (cf. TP3-2).
 *
 * Regles : 100 pts + 5 pts/seconde restante + 50 pts au premier + 25 pts par bonne reponse
 * consecutive deja realisee (plafonne a 100). Un joker 50/50 par partie : la question vaut alors 100 pts.
 * La question se termine des que tous les joueurs connectes ont repondu.
 */
public class GameEngine {
    private static final java.util.regex.Pattern PSEUDO = java.util.regex.Pattern.compile("[A-Za-z0-9_\\-]{1,15}");

    private final List<String[]> bank = QuestionBank.brut();
    private final Random random = new Random();
    private final int dureeSec;
    private final int nbQuestions;
    private final long pauseMs;
    private final Consumer<String> events;      // JMS : Topic d'evenements
    private final Consumer<Object> diffuseur;   // TCP : objet Question ou message texte
    private final IntConsumer tick;             // UDP : compte a rebours

    private final Map<String, Integer> scores = new LinkedHashMap<>();
    private final Map<String, Integer> series = new HashMap<>();
    private final Set<String> connectes = new HashSet<>();
    private final Set<String> dejaRepondu = new HashSet<>();
    private final Set<String> jokerUtilise = new HashSet<>();
    private final Set<String> jokerCetteQuestion = new HashSet<>();
    private Question courante;
    private int bonne;
    private long finMs;
    private boolean premier;
    private boolean enCours;
    private int numero;
    private int total;
    private int totalReponses;

    public GameEngine(int dureeSec, long pauseMs, int nbQuestions, Consumer<String> events,
                      Consumer<Object> diffuseur, IntConsumer tick) {
        this.dureeSec = dureeSec;
        this.pauseMs = pauseMs;
        this.nbQuestions = nbQuestions;
        this.events = events;
        this.diffuseur = diffuseur;
        this.tick = tick;
    }

    // ------------------------------------------------------------ joueurs

    public synchronized boolean rejoindre(String pseudo) {
        if (pseudo == null) {
            return false;
        }
        String p = pseudo.trim();
        if (!PSEUDO.matcher(p).matches() || scores.containsKey(p)) {
            return false;
        }
        scores.put(p, 0);
        events.accept("JOUEUR|" + p);
        return true;
    }

    public synchronized void setConnecte(String pseudo, boolean connecte) {
        if (connecte) {
            connectes.add(pseudo);
        } else {
            connectes.remove(pseudo);
        }
    }

    public synchronized String demarrer() {
        if (enCours) {
            return "Une partie est deja en cours.";
        }
        if (scores.isEmpty()) {
            return "Aucun joueur inscrit.";
        }
        for (String p : scores.keySet()) {
            scores.put(p, 0);
        }
        enCours = true;
        new Thread(this::jouer, "game-loop").start();
        return "Partie lancee.";
    }

    // ------------------------------------------------------------ reponses

    public synchronized String repondre(String pseudo, int idQuestion, int choix) {
        if (courante == null || courante.id != idQuestion || System.currentTimeMillis() > finMs) {
            return "HORS_TEMPS";
        }
        if (!scores.containsKey(pseudo)) {
            return "INCONNU";
        }
        if (!dejaRepondu.add(pseudo)) {
            return "DEJA_REPONDU";
        }
        totalReponses++;
        System.out.println("[Serveur] reponse n" + totalReponses + " de " + pseudo);
        int serie = series.getOrDefault(pseudo, 0);
        if (choix != bonne) {
            series.put(pseudo, 0);
            return "FAUX";
        }
        boolean joker = jokerCetteQuestion.contains(pseudo);
        int points;
        if (joker) {
            points = 100;
        } else {
            int restant = (int) Math.max(0, (finMs - System.currentTimeMillis()) / 1000);
            points = 100 + restant * 5 + (premier ? 0 : 50) + Math.min(100, 25 * serie);
            premier = true;
        }
        series.put(pseudo, serie + 1);
        scores.merge(pseudo, points, Integer::sum);
        events.accept("BONNE_REPONSE|" + pseudo + "|" + points + "|" + (serie + 1));
        return "BON|" + points + "|" + (serie + 1);
    }

    /** Joker 50/50 : retourne les indices de deux mauvaises reponses, ou null si impossible. */
    public synchronized int[] joker(String pseudo, int idQuestion) {
        if (courante == null || courante.id != idQuestion || !scores.containsKey(pseudo)
                || dejaRepondu.contains(pseudo) || jokerUtilise.contains(pseudo)) {
            return null;
        }
        jokerUtilise.add(pseudo);
        jokerCetteQuestion.add(pseudo);
        List<Integer> mauvaises = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            if (i != bonne) {
                mauvaises.add(i);
            }
        }
        Collections.shuffle(mauvaises, random);
        return new int[]{mauvaises.get(0), mauvaises.get(1)};
    }

    public synchronized Score[] classement() {
        List<Score> l = new ArrayList<>();
        for (Map.Entry<String, Integer> e : scores.entrySet()) {
            l.add(new Score(e.getKey(), e.getValue()));
        }
        l.sort((a, b) -> Integer.compare(b.points, a.points));
        return l.toArray(new Score[0]);
    }

    public synchronized String etat() {
        return enCours ? "Partie en cours (question " + numero + "/" + total + ")" : "En attente de joueurs";
    }

    // ------------------------------------------------------------ boucle de jeu

    private void jouer() {
        try {
            List<String[]> tirage = new ArrayList<>(bank);
            Collections.shuffle(tirage, random);
            tirage = tirage.subList(0, Math.min(nbQuestions, tirage.size()));
            synchronized (this) {
                total = tirage.size();
                jokerUtilise.clear();
                series.clear();
            }
            events.accept("DEBUT|" + tirage.size());

            for (int i = 0; i < tirage.size(); i++) {
                String[] b = tirage.get(i);
                String[] originaux = {b[2], b[3], b[4], b[5]};
                int bonneOrigine = Integer.parseInt(b[6]);
                List<Integer> ordre = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
                Collections.shuffle(ordre, random);
                String[] melanges = new String[4];
                int nouvelleBonne = 0;
                for (int k = 0; k < 4; k++) {
                    melanges[k] = originaux[ordre.get(k)];
                    if (ordre.get(k) == bonneOrigine) {
                        nouvelleBonne = k;
                    }
                }
                Question q = new Question(i + 1, i + 1, tirage.size(), b[0], b[1], melanges, dureeSec);
                synchronized (this) {
                    courante = q;
                    bonne = nouvelleBonne;
                    numero = i + 1;
                    premier = false;
                    dejaRepondu.clear();
                    jokerCetteQuestion.clear();
                    finMs = System.currentTimeMillis() + dureeSec * 1000L;
                }
                events.accept("QUESTION|" + (i + 1) + "/" + tirage.size());
                diffuseur.accept(q);

                int dernierTick = -1;
                while (true) {
                    int restant;
                    boolean fini;
                    synchronized (this) {
                        long reste = finMs - System.currentTimeMillis();
                        restant = (int) Math.ceil(reste / 1000.0);
                        fini = reste <= 0 || (!connectes.isEmpty() && dejaRepondu.containsAll(connectes));
                        if (fini) {
                            for (String p : scores.keySet()) {
                                if (!dejaRepondu.contains(p)) {
                                    series.put(p, 0); // pas de reponse : la serie retombe
                                }
                            }
                            courante = null;
                        }
                    }
                    if (fini) {
                        break;
                    }
                    if (restant != dernierTick) {
                        dernierTick = restant;
                        tick.accept(restant);
                    }
                    Thread.sleep(100);
                }
                events.accept("REPONSE|" + melanges[nouvelleBonne]);
                diffuseur.accept("REVEAL|" + nouvelleBonne + "|" + melanges[nouvelleBonne]);
                Thread.sleep(pauseMs);
            }

            Score[] c = classement();
            events.accept("FIN|" + (c.length > 0 ? c[0].pseudo + "|" + c[0].points : "-|0"));
            StringBuilder podium = new StringBuilder("PODIUM|");
            for (int i = 0; i < c.length; i++) {
                podium.append(i > 0 ? "," : "").append(c[i].pseudo).append(':').append(c[i].points);
            }
            diffuseur.accept(podium.toString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            synchronized (this) {
                enCours = false;
                courante = null;
            }
        }
    }
}
