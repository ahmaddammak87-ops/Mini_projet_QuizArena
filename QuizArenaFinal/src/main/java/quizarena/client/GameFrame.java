package quizarena.client;

import quizarena.model.Question;
import quizarena.model.Score;
import quizarena.net.TcpGameClient;
import quizarena.rmi.IGameService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicProgressBarUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.rmi.RemoteException;
import java.time.LocalTime;

/** Interface Swing du joueur. Les appels venant des threads reseau repassent par le thread Swing. */
public class GameFrame extends JFrame {
    private static final Color BG_TOP = new Color(0x1A, 0x0F, 0x2E);
    private static final Color BG_BOTTOM = new Color(0x2D, 0x18, 0x4D);
    private static final Color SURFACE = new Color(0x27, 0x17, 0x44);
    private static final Color SURFACE_ALT = new Color(0x32, 0x1F, 0x55);
    private static final Color BORDER = new Color(0x4A, 0x37, 0x72);
    private static final Color TEXT = new Color(0xF5, 0xF2, 0xFF);
    private static final Color TEXT_MUTED = new Color(0xB9, 0xAD, 0xD6);

    private static final Color HEADER_A = new Color(0xFF, 0x2E, 0x63);   // rose vif (gradient header)
    private static final Color HEADER_B = new Color(0x7C, 0x3A, 0xED);   // violet

    private static final Color GOLD = new Color(0xFF, 0xD5, 0x4F);
    private static final Color SILVER = new Color(0xD8, 0xDE, 0xE8);
    private static final Color BRONZE = new Color(0xE0, 0xA4, 0x6E);

    // couleurs de reponse facon Kahoot, une par lettre/forme
    private static final Color[] COULEURS_REPONSE = {
            new Color(0xE2, 0x1B, 0x4B), // A - rouge (triangle)
            new Color(0x14, 0x7E, 0xFC), // B - bleu (losange)
            new Color(0xF5, 0xA6, 0x23), // C - orange (cercle)
            new Color(0x2E, 0xB8, 0x72)  // D - vert (carre)
    };

    private static final Color VERT = new Color(0x2E, 0xCC, 0x71);
    private static final Color ROUGE = new Color(0xE7, 0x4C, 0x3C);
    private static final Color BLEU = new Color(0x14, 0x7E, 0xFC);
    private static final Color JAUNE = new Color(0xFF, 0xC9, 0x4D);

    private static final Font FONT_BASE = pickFont(Font.PLAIN, 14f);
    private static final Font FONT_BOLD = pickFont(Font.BOLD, 14f);
    private static final Font FONT_TITLE = pickFont(Font.BOLD, 20f);
    private static final Font FONT_LOGO = pickFont(Font.BOLD, 22f);
    private static final Font FONT_COUNTDOWN = pickFont(Font.BOLD, 34f);

    private static Font pickFont(int style, float size) {
        String[] candidats = {"Segoe UI", "Inter", "SansSerif"};
        for (String nom : candidats) {
            Font f = new Font(nom, style, (int) size);
            if (f.getFamily().equalsIgnoreCase(nom) || nom.equals("SansSerif")) {
                return f.deriveFont(style, size);
            }
        }
        return new Font(Font.SANS_SERIF, style, (int) size);
    }

    private final IGameService service; // stub RMI
    private final String pseudo;
    private TcpGameClient tcp;
    private int idQuestion = -1;
    private int choisi = -1;
    private boolean jokerDispo = true;
    private int streak = 0;

    private final JLabel logo = new JLabel("\uD83C\uDFAE QuizArena", SwingConstants.LEFT);
    private final JLabel titre = new JLabel("En attente du debut de la partie", SwingConstants.CENTER);
    private final JLabel decompte = new JLabel("-", SwingConstants.CENTER);
    private final JLabel serie = new JLabel("Serie : 0");
    private final JProgressBar barre = new JProgressBar(0, 15);
    private final JTextArea texteQuestion = new JTextArea(3, 30);
    private final AnswerButton[] boutons = new AnswerButton[4];
    private final RoundedButton btJoker = new RoundedButton("\u2728 Joker 50/50", SURFACE_ALT, TEXT);
    private final DefaultTableModel modele = new DefaultTableModel(new Object[]{"Rang", "Joueur", "Points"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JTextArea journal = new JTextArea();
    private final JTextArea chat = new JTextArea();
    private final JTextField champChat = new JTextField();
    private final JLabel enLigne = new JLabel("En ligne : -");
    private final JTabbedPane onglets = new JTabbedPane();
    private int nonLus = 0;
    private final JLabel statut = new JLabel(" ");

    public GameFrame(IGameService service, String pseudo) {
        super("QuizArena - " + pseudo);
        this.service = service;
        this.pseudo = pseudo;
        construire();
        actualiserClassement();
        new Timer(3000, e -> actualiserClassement()).start();
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 680);
        setLocationRelativeTo(null);
    }

    public void setTcp(TcpGameClient tcp) {
        this.tcp = tcp;
    }

    // ---------------------------------------------------------------- construction UI

    private void construire() {
        JPanel fond = new GradientPanel(BG_TOP, BG_BOTTOM);
        fond.setLayout(new BorderLayout(14, 14));
        fond.setBorder(new EmptyBorder(14, 14, 14, 14));
        setContentPane(fond);

        // -------- bandeau haut (header degrade rose -> violet)
        JPanel header = new GradientPanel(HEADER_A, HEADER_B) {
            @Override
            protected Shape forme() {
                return new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 18, 18);
            }
        };
        header.setLayout(new BorderLayout(4, 2));
        header.setBorder(new EmptyBorder(12, 18, 12, 18));

        logo.setFont(FONT_LOGO);
        logo.setForeground(Color.WHITE);

        titre.setFont(FONT_TITLE);
        titre.setForeground(Color.WHITE);
        decompte.setFont(FONT_COUNTDOWN);
        decompte.setForeground(Color.WHITE);

        JPanel headerCentre = new JPanel(new GridLayout(2, 1));
        headerCentre.setOpaque(false);
        headerCentre.add(titre);
        headerCentre.add(decompte);

        header.add(logo, BorderLayout.WEST);
        header.add(headerCentre, BorderLayout.CENTER);

        styleProgressBar();
        JPanel haut = new JPanel(new BorderLayout(0, 8));
        haut.setOpaque(false);
        haut.add(header, BorderLayout.CENTER);
        haut.add(barre, BorderLayout.SOUTH);

        // -------- question + reponses
        texteQuestion.setEditable(false);
        texteQuestion.setLineWrap(true);
        texteQuestion.setWrapStyleWord(true);
        texteQuestion.setFont(FONT_BASE.deriveFont(18f));
        texteQuestion.setForeground(TEXT);
        texteQuestion.setBackground(SURFACE);
        texteQuestion.setBorder(new EmptyBorder(16, 18, 16, 18));

        JPanel grille = new JPanel(new GridLayout(2, 2, 14, 14));
        grille.setOpaque(false);
        String[] lettresInit = {"A", "B", "C", "D"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            boutons[i] = new AnswerButton(lettresInit[i] + ".  -", COULEURS_REPONSE[i], i);
            boutons[i].setFont(FONT_BOLD.deriveFont(16f));
            boutons[i].setEnabled(false);
            boutons[i].addActionListener(e -> repondre(idx));
            grille.add(boutons[i]);
        }
        btJoker.setFont(FONT_BOLD.deriveFont(13f));
        btJoker.setEnabled(false);
        btJoker.addActionListener(e -> demanderJoker());

        JPanel questionCard = cardPanel(new BorderLayout());
        questionCard.add(new JScrollPane(texteQuestion), BorderLayout.CENTER);

        JPanel centre = new JPanel(new BorderLayout(10, 14));
        centre.setOpaque(false);
        centre.add(questionCard, BorderLayout.NORTH);
        centre.add(grille, BorderLayout.CENTER);

        // -------- classement + onglets
        JTable table = new JTable(modele);
        styleTable(table);
        JScrollPane classement = new JScrollPane(table);
        classement.setBorder(titledBorder("\uD83C\uDFC6 Classement (RMI)"));
        classement.getViewport().setBackground(SURFACE_ALT);

        journal.setEditable(false);
        journal.setLineWrap(true);
        journal.setFont(FONT_BASE.deriveFont(12.5f));
        journal.setBackground(SURFACE_ALT);
        journal.setForeground(TEXT_MUTED);
        journal.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane zoneJournal = new JScrollPane(journal);
        zoneJournal.setBorder(BorderFactory.createEmptyBorder());

        chat.setEditable(false);
        chat.setLineWrap(true);
        chat.setWrapStyleWord(true);
        chat.setFont(FONT_BASE.deriveFont(12.5f));
        chat.setBackground(SURFACE_ALT);
        chat.setForeground(TEXT);
        chat.setBorder(new EmptyBorder(8, 10, 8, 10));

        champChat.setToolTipText("Message public, ou /w pseudo message pour un message prive");
        champChat.addActionListener(e -> envoyerChat());
        champChat.setFont(FONT_BASE);
        champChat.setBackground(SURFACE_ALT);
        champChat.setForeground(TEXT);
        champChat.setCaretColor(TEXT);
        champChat.setBorder(new EmptyBorder(8, 10, 8, 10));

        enLigne.setFont(FONT_BASE.deriveFont(12f));
        enLigne.setForeground(TEXT_MUTED);
        enLigne.setBorder(new EmptyBorder(4, 6, 4, 6));

        JPanel zoneChat = new JPanel(new BorderLayout());
        zoneChat.setBackground(SURFACE_ALT);
        zoneChat.add(enLigne, BorderLayout.NORTH);
        JScrollPane chatScroll = new JScrollPane(chat);
        chatScroll.setBorder(BorderFactory.createEmptyBorder());
        zoneChat.add(chatScroll, BorderLayout.CENTER);
        zoneChat.add(champChat, BorderLayout.SOUTH);

        onglets.setFont(FONT_BASE.deriveFont(12.5f));
        onglets.setBackground(SURFACE);
        onglets.setForeground(TEXT);
        onglets.addTab("\uD83D\uDCE2 Evenements (JMS)", zoneJournal);
        onglets.addTab("\uD83D\uDCAC Chat (TCP)", zoneChat);
        onglets.addChangeListener(e -> {
            if (onglets.getSelectedIndex() == 1) {
                nonLus = 0;
                onglets.setTitleAt(1, "\uD83D\uDCAC Chat (TCP)");
            }
        });

        JPanel droite = new JPanel(new GridLayout(2, 1, 0, 14));
        droite.setOpaque(false);
        droite.add(classement);
        droite.add(onglets);
        droite.setPreferredSize(new Dimension(360, 100));

        // -------- bas
        RoundedButton demarrer = new RoundedButton("\u25B6 Demarrer la partie", HEADER_A, Color.WHITE);
        demarrer.setFont(FONT_BOLD.deriveFont(13f));
        demarrer.addActionListener(e -> demarrerPartie());

        JPanel gauche = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        gauche.setOpaque(false);
        gauche.add(demarrer);
        gauche.add(btJoker);
        gauche.add(serie);

        serie.setFont(FONT_BOLD.deriveFont(13f));
        serie.setForeground(JAUNE);

        statut.setFont(FONT_BASE.deriveFont(12.5f));
        statut.setForeground(TEXT_MUTED);
        statut.setBorder(new EmptyBorder(0, 10, 0, 0));

        JPanel bas = cardPanel(new BorderLayout());
        bas.add(gauche, BorderLayout.WEST);
        bas.add(statut, BorderLayout.CENTER);

        fond.add(haut, BorderLayout.NORTH);
        fond.add(centre, BorderLayout.CENTER);
        fond.add(droite, BorderLayout.EAST);
        fond.add(bas, BorderLayout.SOUTH);
    }

    // ---------------------------------------------------------------- composants maison

    /** Panneau a degrade diagonal, en coins arrondis par defaut. */
    private static class GradientPanel extends JPanel {
        private final Color c1, c2;

        GradientPanel(Color c1, Color c2) {
            this.c1 = c1;
            this.c2 = c2;
            setOpaque(false);
        }

        protected Shape forme() {
            return new Rectangle(0, 0, getWidth(), getHeight());
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setPaint(new GradientPaint(0, 0, c1, getWidth(), getHeight(), c2));
            g2.fill(forme());
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private JPanel cardPanel(LayoutManager layout) {
        JPanel p = new JPanel(layout) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(SURFACE);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(12, 14, 12, 14));
        return p;
    }

    private javax.swing.border.Border titledBorder(String texte) {
        javax.swing.border.TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(BORDER, 1, true), texte);
        tb.setTitleFont(FONT_BOLD.deriveFont(12f));
        tb.setTitleColor(TEXT_MUTED);
        return tb;
    }

    private void styleProgressBar() {
        barre.setStringPainted(false);
        barre.setBackground(SURFACE_ALT);
        barre.setBorder(BorderFactory.createEmptyBorder());
        barre.setPreferredSize(new Dimension(10, 10));
        barre.setUI(new BasicProgressBarUI() {
            @Override
            protected void paintDeterminate(Graphics g, JComponent c) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = c.getWidth(), h = c.getHeight();
                g2.setColor(barre.getBackground());
                g2.fill(new RoundRectangle2D.Double(0, 0, w, h, h, h));
                double frac = (double) barre.getValue() / Math.max(1, barre.getMaximum());
                g2.setColor(couleurUrgence(frac));
                int fill = (int) (w * frac);
                g2.fill(new RoundRectangle2D.Double(0, 0, Math.max(h, fill), h, h, h));
                g2.dispose();
            }
        });
    }

    /** Vert quand il reste du temps, orange puis rouge quand ca presse. */
    private Color couleurUrgence(double frac) {
        if (frac > 0.5) return VERT;
        if (frac > 0.25) return JAUNE;
        return ROUGE;
    }

    private void styleTable(JTable table) {
        table.setFont(FONT_BASE.deriveFont(13f));
        table.setForeground(TEXT);
        table.setBackground(SURFACE_ALT);
        table.setRowHeight(28);
        table.setGridColor(BORDER);
        table.setShowGrid(false);
        table.setSelectionBackground(HEADER_B);
        table.setSelectionForeground(Color.WHITE);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BOLD.deriveFont(11.5f));
        header.setForeground(TEXT_MUTED);
        header.setBackground(SURFACE);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));

        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focus, int row, int col) {
                Object v = value;
                if (col == 0) {
                    int rang = (value instanceof Integer) ? (Integer) value : -1;
                    if (rang == 1) v = "\uD83E\uDD47 1";
                    else if (rang == 2) v = "\uD83E\uDD48 2";
                    else if (rang == 3) v = "\uD83E\uDD49 3";
                }
                Component c = super.getTableCellRendererComponent(t, v, selected, focus, row, col);
                setHorizontalAlignment(col == 1 ? SwingConstants.LEFT : SwingConstants.CENTER);
                setFont(row < 3 ? FONT_BOLD.deriveFont(13f) : FONT_BASE.deriveFont(13f));
                if (!selected) {
                    Color fond = row % 2 == 0 ? SURFACE_ALT : SURFACE;
                    Color texteC = TEXT;
                    if (row == 0) { fond = mezcla(GOLD, SURFACE_ALT, 0.78); texteC = GOLD; }
                    else if (row == 1) { fond = mezcla(SILVER, SURFACE_ALT, 0.8); texteC = SILVER; }
                    else if (row == 2) { fond = mezcla(BRONZE, SURFACE_ALT, 0.78); texteC = BRONZE; }
                    c.setBackground(fond);
                    c.setForeground(col == 1 ? TEXT : texteC);
                }
                setBorder(new EmptyBorder(2, 10, 2, 10));
                return c;
            }
        };
        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(renderer);
        }
    }

    private static Color mezcla(Color a, Color b, double t) {
        int r = (int) (a.getRed() * (1 - t) + b.getRed() * t);
        int g = (int) (a.getGreen() * (1 - t) + b.getGreen() * t);
        int bl = (int) (a.getBlue() * (1 - t) + b.getBlue() * t);
        return new Color(r, g, bl);
    }

    /** Bouton a coins arrondis generique (joker, demarrer...). */
    private static class RoundedButton extends JButton {
        final Color base;
        final Color fgBase;
        Color hover;

        RoundedButton(String texte, Color fond, Color texteCouleur) {
            super(texte);
            this.base = fond;
            this.fgBase = texteCouleur;
            this.hover = fond.brighter();
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setForeground(texteCouleur);
            setBackground(fond);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(12, 18, 12, 18));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) { if (isEnabled()) repaint(); }
                @Override
                public void mouseExited(MouseEvent e) { repaint(); }
            });
        }

        protected Color fondActuel() {
            Color fond = getBackground();
            if (!isEnabled()) return mezcla(fond, BG_TOP, 0.55);
            if (getModel().isPressed()) return fond.darker();
            if (getModel().isRollover() && fond.equals(base)) return hover;
            return fond;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fondActuel());
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 14, 14));
            g2.dispose();
            setForeground(isEnabled() ? fgBase : TEXT_MUTED);
            super.paintComponent(g);
        }

        @Override
        public void setBackground(Color bg) {
            super.setBackground(bg);
            this.hover = bg == null ? null : bg.brighter();
            repaint();
        }
    }

    /** Bouton de reponse facon "jeu TV" : couleur propre + petit pictogramme (triangle/losange/cercle/carre). */
    private static class AnswerButton extends RoundedButton {
        private final int forme; // 0 triangle, 1 losange, 2 cercle, 3 carre

        AnswerButton(String texte, Color couleur, int forme) {
            super(texte, couleur, Color.WHITE);
            this.forme = forme;
            setHorizontalAlignment(SwingConstants.LEFT);
            setBorder(new EmptyBorder(14, 54, 14, 18));
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isEnabled() ? new Color(255, 255, 255, 230) : new Color(255, 255, 255, 90));
            int cx = 32, cy = getHeight() / 2, r = 9;
            switch (forme) {
                case 0: { // triangle
                    Path2D tri = new Path2D.Double();
                    tri.moveTo(cx, cy - r);
                    tri.lineTo(cx - r, cy + r);
                    tri.lineTo(cx + r, cy + r);
                    tri.closePath();
                    g2.fill(tri);
                    break;
                }
                case 1: { // losange
                    Path2D diam = new Path2D.Double();
                    diam.moveTo(cx, cy - r);
                    diam.lineTo(cx + r, cy);
                    diam.lineTo(cx, cy + r);
                    diam.lineTo(cx - r, cy);
                    diam.closePath();
                    g2.fill(diam);
                    break;
                }
                case 2: // cercle
                    g2.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
                    break;
                default: // carre
                    g2.fillRoundRect(cx - r, cy - r, 2 * r, 2 * r, 3, 3);
            }
            g2.dispose();
        }
    }

    // ------------------------------------------------------------ actions du joueur

    private void demarrerPartie() {
        try {
            statut.setText(service.demarrerPartie());
        } catch (RemoteException e) {
            statut.setText("Serveur injoignable.");
        }
    }

    private void repondre(int choix) {
        try {
            tcp.envoyer("ANS|" + idQuestion + "|" + choix);
            choisi = choix;
            activerBoutons(false);
            btJoker.setEnabled(false);
            for (int i = 0; i < 4; i++) {
                if (i != choix) boutons[i].setBackground(mezcla(boutons[i].base, SURFACE, 0.6));
            }
            statut.setText("\u270F\uFE0F Reponse envoyee...");
        } catch (Exception e) {
            statut.setText("Envoi impossible.");
        }
    }

    private void demanderJoker() {
        try {
            btJoker.setEnabled(false);
            tcp.envoyer("JOKER|" + idQuestion);
        } catch (Exception e) {
            statut.setText("Envoi impossible.");
        }
    }

    /** Message public, ou prive avec "/w pseudo message". */
    private void envoyerChat() {
        String t = champChat.getText().trim();
        if (t.isEmpty() || tcp == null) {
            return;
        }
        try {
            if (t.startsWith("/w ")) {
                String[] parts = t.split("\\s+", 3);
                if (parts.length < 3) {
                    ajouterChat("* Usage : /w pseudo message");
                    return;
                }
                tcp.envoyer("MP|" + parts[1] + "|" + parts[2]);
            } else {
                tcp.envoyer("CHAT|" + t);
            }
            champChat.setText("");
        } catch (Exception e) {
            statut.setText("Envoi impossible.");
        }
    }

    private void actualiserClassement() {
        try {
            Score[] scores = service.getClassement();
            modele.setRowCount(0);
            int rang = 1;
            for (Score s : scores) {
                modele.addRow(new Object[]{rang++, s.pseudo, s.points});
            }
            enLigne.setText("\uD83D\uDFE2 En ligne (UDP) : " + String.join(", ", service.getJoueursEnLigne()));
        } catch (RemoteException e) {
            statut.setText("Serveur injoignable.");
        }
    }

    private void activerBoutons(boolean actif) {
        for (JButton b : boutons) {
            b.setEnabled(actif);
        }
    }

    // ------------------------------------------------------------ callbacks reseau

    /** TCP : objet Question recu du serveur. */
    public void afficherQuestion(Question q) {
        SwingUtilities.invokeLater(() -> {
            if (q.numero == 1) {
                jokerDispo = true;
                streak = 0;
                serie.setText("Serie : 0");
            }
            idQuestion = q.id;
            choisi = -1;
            titre.setText("Question " + q.numero + " / " + q.total + "   \u2022   " + q.categorie);
            texteQuestion.setText(q.texte);
            String[] lettres = {"A", "B", "C", "D"};
            for (int i = 0; i < 4; i++) {
                boutons[i].setText(lettres[i] + ".  " + q.choix[i]);
                boutons[i].setBackground(COULEURS_REPONSE[i]);
                boutons[i].setEnabled(true);
            }
            btJoker.setEnabled(jokerDispo);
            barre.setMaximum(q.dureeSec);
            barre.setValue(q.dureeSec);
            decompte.setForeground(Color.WHITE);
            statut.setText("\uD83C\uDFAF A vous de jouer !");
        });
    }

    /** TCP : messages texte du serveur (resultat, reveal, joker, chat, podium). */
    public void afficherMessage(String msg) {
        SwingUtilities.invokeLater(() -> {
            String[] p = msg.split("\\|");
            switch (p[0]) {
                case "RESULTAT":
                    traiterResultat(p);
                    break;
                case "REVEAL":
                    int bonne = Integer.parseInt(p[1]);
                    activerBoutons(false);
                    btJoker.setEnabled(false);
                    boutons[bonne].setBackground(VERT);
                    if (choisi >= 0 && choisi != bonne) {
                        boutons[choisi].setBackground(ROUGE);
                    }
                    if (choisi < 0) {
                        statut.setText("\u23F0 Temps ecoule ! Bonne reponse : " + p[2]);
                        streak = 0;
                        serie.setText("Serie : 0");
                    }
                    decompte.setText("-");
                    break;
                case "JOKER":
                    if (p[1].equals("NON")) {
                        statut.setText("Joker indisponible.");
                        btJoker.setEnabled(jokerDispo && choisi < 0);
                    } else {
                        jokerDispo = false;
                        for (int k = 1; k <= 2; k++) {
                            int i = Integer.parseInt(p[k]);
                            boutons[i].setEnabled(false);
                            boutons[i].setBackground(mezcla(boutons[i].base, SURFACE, 0.65));
                            boutons[i].setText("---");
                        }
                        statut.setText("\u2728 Joker utilise : 2 mauvaises reponses retirees (la question vaudra 100 pts).");
                    }
                    break;
                case "CHAT":
                    ajouterChat(p[1] + " : " + msg.substring(6 + p[1].length()));
                    break;
                case "MP":
                    String[] mp = msg.split("\\|", 4); // MP|de|a|texte
                    ajouterChat("(prive) " + mp[1] + " -> " + mp[2] + " : " + mp[3]);
                    if (!mp[1].equals(pseudo)) {
                        Toolkit.getDefaultToolkit().beep();
                    }
                    break;
                case "SYS":
                    ajouterChat("* " + msg.substring(4));
                    break;
                case "PODIUM":
                    afficherPodium(p.length > 1 ? p[1] : "");
                    break;
                default:
                    statut.setText(msg);
            }
            actualiserClassement();
        });
    }

    private void traiterResultat(String[] p) {
        switch (p[1]) {
            case "BON":
                streak = safeInt(p[3]);
                statut.setText("\u2705 Bonne reponse ! +" + p[2] + " points (serie de " + p[3] + ")");
                serie.setText((streak >= 3 ? "\uD83D\uDD25 " : "") + "Serie : " + p[3]);
                break;
            case "FAUX":
                streak = 0;
                statut.setText("\u274C Mauvaise reponse...");
                serie.setText("Serie : 0");
                break;
            case "HORS_TEMPS":
                statut.setText("\u23F0 Trop tard !");
                break;
            default:
                statut.setText("Resultat : " + p[1]);
        }
    }

    private int safeInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void afficherPodium(String donnees) {
        StringBuilder sb = new StringBuilder("\uD83C\uDF89 Partie terminee ! \uD83C\uDF89\n\n");
        String[] medailles = {"\uD83E\uDD47 1er", "\uD83E\uDD48 2e", "\uD83E\uDD49 3e"};
        String[] lignes = donnees.isEmpty() ? new String[0] : donnees.split(",");
        for (int i = 0; i < lignes.length; i++) {
            String[] c = lignes[i].split(":");
            sb.append(i < 3 ? medailles[i] : (i + 1) + "e").append("  ").append(c[0]).append("  -  ").append(c[1]).append(" pts\n");
        }
        JOptionPane.showMessageDialog(this, sb.toString(), "Podium", JOptionPane.INFORMATION_MESSAGE);
    }

    /** UDP : temps restant. */
    public void afficherTick(int secondes) {
        SwingUtilities.invokeLater(() -> {
            decompte.setText(secondes + " s");
            barre.setValue(Math.max(0, secondes));
            int max = Math.max(1, barre.getMaximum());
            double frac = (double) secondes / max;
            decompte.setForeground(frac > 0.25 ? Color.WHITE : JAUNE);
        });
    }

    /** JMS : evenement publie sur le Topic. */
    public void afficherEvenement(String evt) {
        String[] p = evt.split("\\|");
        String texte;
        switch (p[0]) {
            case "JOUEUR": texte = "\uD83D\uDC64 " + p[1] + " a rejoint la partie"; break;
            case "DEBUT": texte = "\uD83D\uDE80 La partie commence (" + p[1] + " questions)"; break;
            case "QUESTION": texte = "\u2753 Question " + p[1]; break;
            case "BONNE_REPONSE": texte = "\u2705 " + p[1] + " trouve la bonne reponse (+" + p[2] + ", serie " + p[3] + ")"; break;
            case "REPONSE": texte = "Bonne reponse : " + p[1]; break;
            case "FIN": texte = "\uD83C\uDFC1 FIN - gagnant : " + p[1] + " (" + p[2] + " pts)"; break;
            default: texte = evt;
        }
        SwingUtilities.invokeLater(() -> {
            ajouterLigne(texte);
            actualiserClassement();
        });
    }

    private void ajouterChat(String texte) {
        chat.append(LocalTime.now().withNano(0) + "  " + texte + "\n");
        chat.setCaretPosition(chat.getDocument().getLength());
        if (onglets.getSelectedIndex() != 1) {
            nonLus++;
            onglets.setTitleAt(1, "\uD83D\uDCAC Chat (" + nonLus + " nouveau" + (nonLus > 1 ? "x" : "") + ")");
        }
    }

    private void ajouterLigne(String texte) {
        journal.append(LocalTime.now().withNano(0) + "  " + texte + "\n");
        journal.setCaretPosition(journal.getDocument().getLength());
    }
}
