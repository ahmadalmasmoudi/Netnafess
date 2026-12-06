package com.netnafess.civil;

import com.netnafess.commun.config.Config;
import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.MessageChat;
import com.netnafess.commun.modele.Statut;
import com.netnafess.commun.modele.TypeAide;
import com.netnafess.commun.modele.TypeAlerte;
import com.netnafess.commun.rmi.RegistreSurvivants;
import com.netnafess.commun.tcp.ClientChat;
import com.netnafess.commun.tcp.FabriqueSockets;
import com.netnafess.commun.ui.PanneauChat;
import com.netnafess.commun.ui.RenduStatut;
import com.netnafess.commun.ui.Ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Application du civil (et de la famille hors de Gaza).
 * UDP : signal « je suis vivant » | JMS : alertes, SOS, suivi d'un proche
 * RMI : enregistrement, « Je vais bien », aide, recherche | TCP+SSL : chat et alarme sonore
 */
public class FenetreCivil extends JFrame {

    private static final int ONGLET_SECURITE = 0, ONGLET_PROCHES = 1, ONGLET_MESSAGES = 2;

    private final RegistreSurvivants registre;
    private final Civil moi;
    private EmetteurSignal emetteur;
    private ServicesJmsCivil jms;
    private ClientChat chat;
    private DialogueVerification verification;

    private final JTabbedPane onglets = new JTabbedPane();
    private final JLabel badgeStatut = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel infoSignal = new JLabel("Dernier signal envoyé : -");
    private final JLabel infoBatterie = new JLabel(" ");
    private final JTextArea alertes = Ui.zoneJournal(10);
    private final JTextArea nouvelles = Ui.zoneJournal(6);
    private final JTextArea journal = Ui.zoneJournal(3);
    private final PanneauChat panneauChat = new PanneauChat();
    private final JTextField champRecherche = new JTextField(18);
    private final DefaultTableModel modeleResultats = new DefaultTableModel(
            new Object[]{"Nom", "Âge", "Zone", "Statut", "Secouriste", "Hôpital"}, 0) {
        @Override
        public boolean isCellEditable(int ligne, int colonne) {
            return false;
        }
    };
    private final JTable tableResultats = new JTable(modeleResultats);
    private final List<Civil> resultats = new ArrayList<>();
    private final Set<String> suivis = new HashSet<>();
    private final Set<String> retrouvesAnnonces = new HashSet<>();

    public FenetreCivil(RegistreSurvivants registre, Civil moi) {
        super("Netnafess - " + moi.getNom());
        this.registre = registre;
        this.moi = moi;

        JPanel contenu = new JPanel(new BorderLayout(0, 6));
        contenu.add(entete(), BorderLayout.NORTH);
        onglets.addTab("Ma sécurité", ongletSecurite());
        onglets.addTab("Mes proches", ongletProches());
        onglets.addTab("Messages", panneauChat);
        onglets.addChangeListener(e -> {
            if (onglets.getSelectedIndex() == ONGLET_MESSAGES) {
                onglets.setTitleAt(ONGLET_MESSAGES, "Messages");
            }
        });
        contenu.add(onglets, BorderLayout.CENTER);
        JScrollPane defilJournal = new JScrollPane(journal);
        defilJournal.setBorder(BorderFactory.createTitledBorder("Journal"));
        contenu.add(defilJournal, BorderLayout.SOUTH);
        setContentPane(contenu);

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                fermer();
            }
        });
        setSize(1000, 700);
        setLocationByPlatform(true);

        connecterServices();
        new Timer(Config.entier("ui.rafraichissement.secondes") * 1000, e -> rafraichir()).start();
        rafraichir();
    }

    // ------------------------------------------------------------------ construction de l'interface

    private JComponent entete() {
        JPanel p = new JPanel(new BorderLayout(10, 0));
        p.setBorder(BorderFactory.createEmptyBorder(10, 12, 0, 12));
        JPanel gauche = new JPanel(new GridLayout(2, 1));
        gauche.add(Ui.titre("Netnafess - " + moi.getNom() + ", " + moi.getAge() + " ans - " + moi.getZone().getLibelle()));
        gauche.add(new JLabel("Mon identifiant : " + moi.getId()));
        badgeStatut.setOpaque(true);
        badgeStatut.setPreferredSize(new Dimension(280, 40));
        badgeStatut.setFont(badgeStatut.getFont().deriveFont(Font.BOLD, 14f));
        p.add(gauche, BorderLayout.CENTER);
        p.add(badgeStatut, BorderLayout.EAST);
        return p;
    }

    private JComponent ongletSecurite() {
        if (!moi.getZone().estDansGaza()) {
            JLabel info = new JLabel("<html><div style='padding:20px'>Vous êtes hors de Gaza : votre téléphone "
                    + "n'envoie pas de signal.<br><br>Utilisez l'onglet <b>Mes proches</b> pour rechercher un proche, "
                    + "le suivre et écrire à son secouriste.</div></html>");
            info.setFont(info.getFont().deriveFont(15f));
            return info;
        }
        JPanel gauche = new JPanel();
        gauche.setLayout(new BoxLayout(gauche, BoxLayout.Y_AXIS));
        gauche.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JButton ok = Ui.bouton("JE VAIS BIEN", Ui.VERT, e -> confirmer());
        JButton sos = Ui.bouton("SOS - JE SUIS COINCÉ(E)", Ui.ROUGE, e -> sos());
        for (JButton b : new JButton[]{ok, sos}) {
            b.setFont(b.getFont().deriveFont(Font.BOLD, 18f));
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        JPanel aides = new JPanel(new GridLayout(2, 2, 6, 6));
        aides.setBorder(BorderFactory.createTitledBorder("Besoin d'aide (un seul clic)"));
        for (TypeAide type : TypeAide.values()) {
            aides.add(Ui.bouton(type.getLibelle(), Ui.GRIS, e -> demanderAide(type)));
        }
        aides.setAlignmentX(Component.LEFT_ALIGNMENT);
        aides.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));

        JSlider batterie = new JSlider(0, 100, 80);
        batterie.setMajorTickSpacing(20);
        batterie.setPaintTicks(true);
        batterie.setPaintLabels(true);
        batterie.setAlignmentX(Component.LEFT_ALIGNMENT);
        batterie.addChangeListener(e -> {
            if (emetteur != null) {
                emetteur.setBatterie(batterie.getValue());
            }
            majInfoBatterie(batterie.getValue());
        });
        majInfoBatterie(batterie.getValue());

        JCheckBox couper = new JCheckBox("Simulation : téléphone détruit (plus aucun signal)");
        couper.setAlignmentX(Component.LEFT_ALIGNMENT);
        couper.addActionListener(e -> {
            if (emetteur != null) {
                emetteur.setSignalCoupe(couper.isSelected());
            }
        });

        gauche.add(ok);
        gauche.add(Box.createVerticalStrut(10));
        gauche.add(sos);
        gauche.add(Box.createVerticalStrut(12));
        gauche.add(aides);
        gauche.add(Box.createVerticalStrut(12));
        JLabel titreBatterie = new JLabel("Batterie du téléphone (simulation) :");
        titreBatterie.setAlignmentX(Component.LEFT_ALIGNMENT);
        gauche.add(titreBatterie);
        gauche.add(batterie);
        infoBatterie.setAlignmentX(Component.LEFT_ALIGNMENT);
        infoSignal.setAlignmentX(Component.LEFT_ALIGNMENT);
        gauche.add(infoBatterie);
        gauche.add(infoSignal);
        gauche.add(Box.createVerticalStrut(8));
        gauche.add(couper);
        gauche.setPreferredSize(new Dimension(420, 400));

        JScrollPane defilAlertes = new JScrollPane(alertes);
        defilAlertes.setBorder(BorderFactory.createTitledBorder("Alertes de ma zone (JMS)"));
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.add(gauche, BorderLayout.WEST);
        p.add(defilAlertes, BorderLayout.CENTER);
        return p;
    }

    private JComponent ongletProches() {
        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT));
        haut.add(new JLabel("Nom du proche :"));
        haut.add(champRecherche);
        haut.add(Ui.bouton("Rechercher", Ui.BLEU, e -> rechercher(false)));
        champRecherche.addActionListener(e -> rechercher(false));
        p.add(haut, BorderLayout.NORTH);

        tableResultats.setRowHeight(26);
        tableResultats.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableResultats.getColumnModel().getColumn(3).setCellRenderer(new RenduStatut());
        JPanel centre = new JPanel(new BorderLayout(4, 4));
        centre.add(new JScrollPane(tableResultats), BorderLayout.CENTER);
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        boutons.add(Ui.bouton("Suivre cette personne", Ui.BLEU, e -> suivre()));
        boutons.add(Ui.bouton("Écrire à son secouriste", null, e -> contacterSecouriste()));
        centre.add(boutons, BorderLayout.SOUTH);
        p.add(centre, BorderLayout.CENTER);

        JScrollPane defil = new JScrollPane(nouvelles);
        defil.setBorder(BorderFactory.createTitledBorder("Nouvelles de mes proches (JMS)"));
        defil.setPreferredSize(new Dimension(100, 170));
        p.add(defil, BorderLayout.SOUTH);
        return p;
    }

    // ------------------------------------------------------------------ connexions réseau

    private void connecterServices() {
        // UDP : seulement pour les personnes présentes à Gaza
        if (moi.getZone().estDansGaza()) {
            try {
                emetteur = new EmetteurSignal(moi);
                emetteur.demarrer();
                Ui.journal(journal, "Signal « je suis vivant » activé (UDP, toutes les "
                        + emetteur.intervalleSecondes() + " s).");
            } catch (java.io.IOException e) {
                Ui.journal(journal, "Impossible d'envoyer les signaux UDP : " + e.getMessage());
            }
        }
        // JMS (en arrière-plan pour ne pas figer la fenêtre)
        Ui.enArrierePlan(this,
                () -> new ServicesJmsCivil(moi, (type, texte, heure) ->
                        SwingUtilities.invokeLater(() -> alerteRecue(type, texte))),
                service -> {
                    jms = service;
                    Ui.journal(journal, moi.getZone().estDansGaza()
                            ? "Abonné aux alertes de " + moi.getZone().getLibelle() + " (JMS, abonnement durable)."
                            : "Connecté au broker JMS (suivi des proches disponible).");
                },
                erreur -> Ui.journal(journal, "JMS indisponible (ActiveMQ est-il démarré ?) : " + erreur.getMessage()));
        // TCP + SSL
        Ui.enArrierePlan(this,
                () -> new ClientChat(moi.getId(), moi.getNom(),
                        message -> SwingUtilities.invokeLater(() -> messageRecu(message)),
                        () -> SwingUtilities.invokeLater(() -> Ui.journal(journal, "Chat déconnecté du serveur."))),
                client -> {
                    chat = client;
                    panneauChat.brancher(client, moi.getId(), moi.getNom());
                    Ui.journal(journal, "Chat connecté (TCP" + (FabriqueSockets.sslActif() ? " chiffré SSL" : "") + ").");
                },
                erreur -> Ui.journal(journal, "Chat indisponible : " + erreur.getMessage()));
    }

    // ------------------------------------------------------------------ actions de l'utilisateur

    private void confirmer() {
        Ui.enArrierePlan(this, () -> {
            registre.confirmerConscience(moi.getId());
            return null;
        }, r -> {
            Ui.journal(alertes, "Vous avez confirmé : « Je vais bien ».");
            if (verification != null) {
                verification.fermer();
            }
            rafraichir();
        });
    }

    private void sos() {
        int choix = JOptionPane.showConfirmDialog(this, "Envoyer un SOS aux secouristes ?", "SOS",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choix != JOptionPane.YES_OPTION) {
            return;
        }
        double lat = emetteur != null ? emetteur.getLatitude() : moi.getLatitude();
        double lon = emetteur != null ? emetteur.getLongitude() : moi.getLongitude();
        Ui.enArrierePlan(this, () -> {
            if (jms == null) {
                throw new IllegalStateException("Broker JMS indisponible : le SOS ne peut pas partir.");
            }
            jms.envoyerSOS(lat, lon);              // 1) message JMS immédiat, priorité 9
            try {
                registre.signalerSOS(moi.getId()); // 2) on prévient aussi le registre (carte + famille)
            } catch (RemoteException e) {
                // le SOS est déjà parti par JMS : il arrivera aux secouristes même sans le serveur
            }
            return null;
        }, r -> Ui.journal(alertes, "SOS envoyé aux secouristes (priorité maximale)."));
    }

    private void demanderAide(TypeAide type) {
        Ui.enArrierePlan(this, () -> {
            registre.demanderAide(moi.getId(), type);
            return null;
        }, r -> Ui.journal(alertes, "Demande envoyée : " + type.getLibelle() + "."));
    }

    private void rechercher(boolean silencieux) {
        String texte = champRecherche.getText().trim();
        if (texte.isEmpty()) {
            return;
        }
        Ui.enArrierePlan(this, () -> registre.rechercher(texte), liste -> {
            resultats.clear();
            resultats.addAll(liste);
            modeleResultats.setRowCount(0);
            for (Civil c : liste) {
                modeleResultats.addRow(new Object[]{c.getNom(), c.getAge(), c.getZone().getLibelle(), c.getStatut(),
                        c.getSecouriste() == null ? "-" : c.getSecouriste(),
                        c.getHopital() == null ? "-" : c.getHopital()});
            }
            if (liste.isEmpty() && !silencieux) {
                Ui.info(this, "Personne ne correspond à « " + texte + " ».");
            }
        });
    }

    private Civil selection() {
        int ligne = tableResultats.getSelectedRow();
        if (ligne < 0) {
            Ui.info(this, "Sélectionnez d'abord une personne dans le tableau.");
            return null;
        }
        return resultats.get(tableResultats.convertRowIndexToModel(ligne));
    }

    private void suivre() {
        Civil proche = selection();
        if (proche == null) {
            return;
        }
        if (jms == null) {
            Ui.info(this, "Le broker JMS est indisponible : suivi impossible pour le moment.");
            return;
        }
        if (!suivis.add(proche.getId())) {
            Ui.info(this, "Vous suivez déjà " + proche.getNom() + ".");
            return;
        }
        Ui.enArrierePlan(this, () -> {
            jms.suivre(proche.getId(), (id, statut, texte) ->
                    SwingUtilities.invokeLater(() -> nouvelleRecue(id, statut, texte)));
            return null;
        }, r -> Ui.journal(nouvelles, "Vous suivez " + proche.getNom() + " (statut actuel : "
                + proche.getStatut().getLibelle() + "). Vous serez prévenu(e) de chaque changement."));
    }

    private void contacterSecouriste() {
        Civil proche = selection();
        if (proche == null) {
            return;
        }
        if (proche.getIdSecouriste() == null) {
            Ui.info(this, "Aucun secouriste n'a encore pris " + proche.getNom() + " en charge.\n"
                    + "Suivez cette personne : vous serez prévenu(e) dès que ce sera le cas.");
            return;
        }
        panneauChat.ajouterCorrespondant(proche.getIdSecouriste(), "Secouriste " + proche.getSecouriste(), true);
        onglets.setSelectedIndex(ONGLET_MESSAGES);
    }

    // ------------------------------------------------------------------ réceptions (thread Swing)

    private void alerteRecue(TypeAlerte type, String texte) {
        Ui.journal(alertes, "[" + type.getLibelle().toUpperCase() + "] " + texte);
        Toolkit.getDefaultToolkit().beep();
        onglets.setSelectedIndex(ONGLET_SECURITE);
        toFront();
        if (type == TypeAlerte.FRAPPE) {
            if (verification != null) {
                verification.fermer();
            }
            verification = new DialogueVerification(this, Config.entier("verification.delai.secondes"), this::confirmer);
            verification.demarrer();
        }
    }

    private void nouvelleRecue(String idCivil, Statut statut, String texte) {
        Ui.journal(nouvelles, texte);
        onglets.setSelectedIndex(ONGLET_PROCHES);
        if (statut == Statut.RETROUVE && retrouvesAnnonces.add(idCivil)) {
            Ui.info(this, "Bonne nouvelle !\n" + texte);
        }
        rechercher(true);   // met à jour le tableau
    }

    private void messageRecu(MessageChat m) {
        if (m.getType() == MessageChat.Type.SONNERIE) {
            Ui.journal(alertes, "Le secouriste " + m.getNomExpediteur() + " fait sonner votre téléphone.");
            AlarmeSonore.declencher(this, m.getNomExpediteur());
            return;
        }
        panneauChat.afficher(m);
        if (onglets.getSelectedIndex() != ONGLET_MESSAGES) {
            onglets.setTitleAt(ONGLET_MESSAGES, "Messages (nouveau)");
        }
    }

    // ------------------------------------------------------------------ rafraîchissement périodique

    private void rafraichir() {
        if (emetteur != null && emetteur.getDernierEnvoi() > 0) {
            infoSignal.setText("Dernier signal UDP envoyé : " + Ui.heure(emetteur.getDernierEnvoi()));
        }
        Ui.enArrierePlan(this, () -> registre.getCivil(moi.getId()), fiche -> {
            if (!moi.getZone().estDansGaza()) {
                badgeStatut.setText(fiche == null ? "Inconnu du serveur (redémarré ?)" : "Famille : suivi des proches");
                badgeStatut.setBackground(Ui.GRIS);
                badgeStatut.setForeground(Color.WHITE);
                return;
            }
            if (fiche == null) {
                badgeStatut.setText("Inconnu du serveur (redémarré ?)");
                badgeStatut.setBackground(Ui.GRIS);
                return;
            }
            badgeStatut.setText(fiche.getStatut().getLibelle() + (fiche.isSos() ? " - SOS" : ""));
            badgeStatut.setBackground(Ui.couleur(fiche.getStatut()));
            badgeStatut.setForeground(Color.WHITE);
        }, erreur -> {
            badgeStatut.setText("Serveur central injoignable");
            badgeStatut.setBackground(Ui.GRIS);
        });
    }

    private void majInfoBatterie(int niveau) {
        int seuil = Config.entier("signal.seuil.batterie.economie");
        if (niveau < seuil) {
            infoBatterie.setText("<html>" + niveau + " % : <b>mode économie</b>, signal toutes les "
                    + Config.entier("signal.intervalle.economie.secondes") + " s</html>");
        } else {
            infoBatterie.setText(niveau + " % : signal toutes les "
                    + Config.entier("signal.intervalle.normal.secondes") + " s");
        }
    }

    private void fermer() {
        if (emetteur != null) {
            emetteur.arreter();
        }
        if (jms != null) {
            jms.close();
        }
        if (chat != null) {
            chat.close();
        }
        dispose();
        System.exit(0);
    }
}
