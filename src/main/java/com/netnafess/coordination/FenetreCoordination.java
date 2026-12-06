package com.netnafess.coordination;

import com.netnafess.commun.config.Config;
import com.netnafess.commun.jms.ConnexionJms;
import com.netnafess.commun.jms.NomsJms;
import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.Statut;
import com.netnafess.commun.modele.TypeAlerte;
import com.netnafess.commun.modele.Zone;
import com.netnafess.commun.rmi.RegistreSurvivants;
import com.netnafess.commun.ui.CarteSignaux;
import com.netnafess.commun.ui.Ui;
import com.netnafess.corba.hopital.EtatHopital;

import javax.jms.DeliveryMode;
import javax.jms.JMSException;
import javax.jms.MessageProducer;
import javax.jms.TextMessage;
import javax.naming.NamingException;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Application du centre de coordination.
 * JMS (Topic) : publie les alertes par zone | RMI : carte des signaux
 * CORBA : lits et poches de sang des hôpitaux (serveur Python)
 */
public class FenetreCoordination extends JFrame {

    private final RegistreSurvivants registre;
    private ConnexionJms jms;
    private ClientHopital hopitaux;
    private final Map<Zone, MessageProducer> producteurs = new EnumMap<>(Zone.class);

    private final JTabbedPane onglets = new JTabbedPane();
    private final JTextArea journal = Ui.zoneJournal(5);
    private final JTextArea historique = Ui.zoneJournal(8);
    private final CarteSignaux carte = new CarteSignaux();
    private final Map<Statut, JLabel> compteurs = new EnumMap<>(Statut.class);
    private final JLabel compteurSos = new JLabel();

    private final JComboBox<Zone> zone = new JComboBox<>(Zone.zonesDeGaza().toArray(new Zone[0]));
    private final JComboBox<TypeAlerte> typeAlerte = new JComboBox<>(TypeAlerte.values());
    private final JTextArea texteAlerte = new JTextArea(4, 40);

    private final DefaultTableModel modeleHopitaux = new DefaultTableModel(
            new Object[]{"Hôpital (serveur Python)", "Nom", "Lits libres", "Poches de sang"}, 0) {
        @Override
        public boolean isCellEditable(int ligne, int colonne) {
            return false;
        }
    };
    private final JTable tableHopitaux = new JTable(modeleHopitaux);
    private final JComboBox<Civil> blesses = new JComboBox<>();

    public FenetreCoordination(RegistreSurvivants registre) {
        super("Netnafess - Centre de coordination");
        this.registre = registre;

        onglets.addTab("Publier une alerte", ongletAlertes());
        onglets.addTab("Carte des signaux", ongletCarte());
        onglets.addTab("Hôpitaux (CORBA)", ongletHopitaux());

        JPanel contenu = new JPanel(new BorderLayout(4, 4));
        contenu.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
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
        setSize(1050, 760);
        setLocationByPlatform(true);

        connecterServices();
        new Timer(Config.entier("ui.rafraichissement.secondes") * 1000, e -> rafraichirCarte()).start();
    }

    // ------------------------------------------------------------------ onglets

    private JComponent ongletAlertes() {
        JPanel formulaire = new JPanel(new GridLayout(0, 1, 4, 4));
        formulaire.add(new JLabel("Zone concernée (un Topic JMS par zone) :"));
        formulaire.add(zone);
        formulaire.add(new JLabel("Type d'alerte :"));
        formulaire.add(typeAlerte);
        formulaire.add(new JLabel("Message :"));
        texteAlerte.setLineWrap(true);
        texteAlerte.setWrapStyleWord(true);
        zone.addActionListener(e -> proposerTexte());
        typeAlerte.addActionListener(e -> proposerTexte());
        proposerTexte();

        JPanel haut = new JPanel(new BorderLayout(4, 4));
        haut.add(formulaire, BorderLayout.NORTH);
        haut.add(new JScrollPane(texteAlerte), BorderLayout.CENTER);
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        boutons.add(Ui.bouton("Publier l'alerte", Ui.ROUGE, e -> publierAlerte()));
        haut.add(boutons, BorderLayout.SOUTH);

        JScrollPane defil = new JScrollPane(historique);
        defil.setBorder(BorderFactory.createTitledBorder("Alertes publiées"));
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        p.add(haut, BorderLayout.NORTH);
        p.add(defil, BorderLayout.CENTER);
        return p;
    }

    private JComponent ongletCarte() {
        JPanel droite = new JPanel();
        droite.setLayout(new BoxLayout(droite, BoxLayout.Y_AXIS));
        droite.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        droite.add(Ui.titre("Situation"));
        for (Statut s : Statut.values()) {
            JLabel l = new JLabel();
            l.setOpaque(true);
            l.setBackground(Ui.couleur(s));
            l.setForeground(java.awt.Color.WHITE);
            l.setFont(l.getFont().deriveFont(Font.BOLD, 14f));
            l.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            l.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            compteurs.put(s, l);
            droite.add(l);
            droite.add(Box.createVerticalStrut(6));
        }
        compteurSos.setFont(compteurSos.getFont().deriveFont(Font.BOLD, 14f));
        droite.add(compteurSos);
        droite.add(Box.createVerticalStrut(12));
        droite.add(new JLabel("<html>Survolez un point pour<br>voir la fiche de la personne.</html>"));
        mettreAJourCompteurs(new ArrayList<>());

        JPanel p = new JPanel(new BorderLayout());
        p.add(carte, BorderLayout.CENTER);
        p.add(droite, BorderLayout.EAST);
        return p;
    }

    private JComponent ongletHopitaux() {
        tableHopitaux.setRowHeight(26);
        tableHopitaux.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel haut = new JPanel(new FlowLayout(FlowLayout.LEFT));
        haut.add(Ui.bouton("Actualiser l'état des hôpitaux (CORBA)", Ui.BLEU, e -> actualiserHopitaux()));

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bas.add(new JLabel("Blessé :"));
        blesses.setPreferredSize(new Dimension(330, 28));
        bas.add(blesses);
        bas.add(Ui.bouton("Actualiser la liste", null, e -> actualiserBlesses()));
        bas.add(Ui.bouton("Réserver un lit dans l'hôpital sélectionné", Ui.VERT, e -> reserverLit()));

        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        p.add(haut, BorderLayout.NORTH);
        p.add(new JScrollPane(tableHopitaux), BorderLayout.CENTER);
        p.add(bas, BorderLayout.SOUTH);
        return p;
    }

    // ------------------------------------------------------------------ connexions

    private void connecterServices() {
        Ui.enArrierePlan(this, () -> new ConnexionJms(null), connexion -> {
            jms = connexion;
            Ui.journal(journal, "Connecté au broker JMS : prêt à publier des alertes.");
        }, erreur -> Ui.journal(journal, "JMS indisponible (ActiveMQ est-il démarré ?) : " + erreur.getMessage()));

        Ui.enArrierePlan(this, ClientHopital::new, client -> {
            hopitaux = client;
            Ui.journal(journal, "ORB CORBA initialisé (service de nommage : " + Config.texte("corba.naming.hote")
                    + ":" + Config.texte("corba.naming.port") + ").");
            actualiserHopitaux();
        }, erreur -> Ui.journal(journal, "CORBA indisponible : " + erreur.getMessage()));
        actualiserBlesses();
    }

    // ------------------------------------------------------------------ JMS : alertes

    private void proposerTexte() {
        Zone z = (Zone) zone.getSelectedItem();
        TypeAlerte t = (TypeAlerte) typeAlerte.getSelectedItem();
        String lieu = z == null ? "" : z.getLibelle();
        switch (t == null ? TypeAlerte.INFO : t) {
            case FRAPPE:
                texteAlerte.setText("Frappe signalée à " + lieu + ". Mettez-vous à l'abri et répondez « Je vais bien ».");
                break;
            case EVACUATION:
                texteAlerte.setText("Évacuation immédiate de " + lieu + " vers l'abri le plus proche.");
                break;
            case ABRI_PLEIN:
                texteAlerte.setText("L'abri principal de " + lieu + " est plein. Rejoignez l'école la plus proche.");
                break;
            default:
                texteAlerte.setText("Distribution d'eau à " + lieu + " à 14 h.");
        }
    }

    private void publierAlerte() {
        Zone z = (Zone) zone.getSelectedItem();
        TypeAlerte t = (TypeAlerte) typeAlerte.getSelectedItem();
        String texte = texteAlerte.getText().trim();
        if (jms == null) {
            Ui.info(this, "Le broker JMS est indisponible : démarrez ActiveMQ.");
            return;
        }
        if (texte.isEmpty() || z == null || t == null) {
            return;
        }
        Ui.enArrierePlan(this, () -> {
            publier(z, t, texte);
            return null;
        }, r -> {
            Ui.journal(historique, "[" + z.getLibelle() + "] " + t.getLibelle() + " : " + texte);
            Ui.journal(journal, "Alerte publiée sur le Topic « " + NomsJms.topicAlertes(z) + " ».");
        });
    }

    /** synchronized : la session d'envoi n'est utilisée que par un thread à la fois. */
    private synchronized void publier(Zone z, TypeAlerte type, String texte) throws JMSException, NamingException {
        MessageProducer producteur = producteurs.get(z);
        if (producteur == null) {
            producteur = jms.envoi().createProducer(jms.topic(NomsJms.topicAlertes(z)));   // lookup JNDI
            producteur.setDeliveryMode(DeliveryMode.PERSISTENT);   // indispensable pour les abonnés durables
            producteur.setTimeToLive(Config.entier("alerte.duree.vie.minutes") * 60_000L);   // l'alerte expire
            producteurs.put(z, producteur);
        }
        TextMessage message = jms.envoi().createTextMessage(texte);
        message.setStringProperty(NomsJms.P_TYPE, type.name());
        message.setStringProperty(NomsJms.P_ZONE, z.name());
        producteur.send(message);
    }

    // ------------------------------------------------------------------ RMI : carte

    private void rafraichirCarte() {
        if (onglets.getSelectedIndex() != 1) {
            return;
        }
        Ui.enArrierePlan(this, registre::listerCivils, liste -> {
            carte.setCivils(liste);
            mettreAJourCompteurs(liste);
        }, erreur -> { });
    }

    private void mettreAJourCompteurs(List<Civil> liste) {
        Map<Statut, Integer> nombres = new EnumMap<>(Statut.class);
        int sos = 0;
        for (Civil c : liste) {
            nombres.merge(c.getStatut(), 1, Integer::sum);
            if (c.isSos() && c.getStatut() != Statut.RETROUVE) {
                sos++;
            }
        }
        for (Statut s : Statut.values()) {
            compteurs.get(s).setText(nombres.getOrDefault(s, 0) + "  " + s.getLibelle());
        }
        compteurSos.setText(sos + " SOS en cours");
    }

    // ------------------------------------------------------------------ CORBA : hôpitaux

    private void actualiserHopitaux() {
        if (hopitaux == null) {
            Ui.info(this, "CORBA n'est pas initialisé.");
            return;
        }
        Ui.enArrierePlan(this, () -> {
            List<Object[]> lignes = new ArrayList<>();
            for (String nom : hopitaux.nomsHopitaux()) {
                try {
                    EtatHopital etat = hopitaux.etat(nom);
                    lignes.add(new Object[]{nom, etat.nom, etat.litsLibres, etat.pochesSang});
                } catch (RuntimeException e) {
                    lignes.add(new Object[]{nom, "injoignable", "-", "-"});
                }
            }
            return lignes;
        }, lignes -> {
            modeleHopitaux.setRowCount(0);
            for (Object[] ligne : lignes) {
                modeleHopitaux.addRow(ligne);
            }
            Ui.journal(journal, "État des hôpitaux reçu par CORBA (Java -> Python).");
        });
    }

    private void actualiserBlesses() {
        Ui.enArrierePlan(this, registre::listerCivils, liste -> {
            blesses.removeAllItems();
            liste.sort((a, b) -> Boolean.compare(b.getStatut() == Statut.RETROUVE, a.getStatut() == Statut.RETROUVE));
            for (Civil c : liste) {
                blesses.addItem(c);
            }
        }, erreur -> Ui.journal(journal, "Liste des blessés indisponible : " + Ui.messageLisible(erreur)));
    }

    private void reserverLit() {
        int ligne = tableHopitaux.getSelectedRow();
        Civil blesse = (Civil) blesses.getSelectedItem();
        if (ligne < 0 || blesse == null || hopitaux == null) {
            Ui.info(this, "Sélectionnez un hôpital dans le tableau et un blessé dans la liste.");
            return;
        }
        String cle = (String) modeleHopitaux.getValueAt(ligne, 0);
        String nomLisible = String.valueOf(modeleHopitaux.getValueAt(ligne, 1));
        Ui.enArrierePlan(this, () -> {
            boolean reserve = hopitaux.reserverLit(cle, blesse.getId());           // CORBA -> Python
            if (reserve) {
                registre.orienterVersHopital(blesse.getId(), nomLisible);         // RMI -> famille prévenue
            }
            return reserve;
        }, reserve -> {
            if (reserve) {
                Ui.journal(journal, "Lit réservé pour " + blesse.getNom() + " à " + nomLisible + ".");
            } else {
                Ui.info(this, "Plus aucun lit libre à " + nomLisible + ". Choisissez un autre hôpital.");
            }
            actualiserHopitaux();
        });
    }

    private void fermer() {
        if (jms != null) {
            jms.close();
        }
        if (hopitaux != null) {
            hopitaux.fermer();
        }
        dispose();
        System.exit(0);
    }
}
