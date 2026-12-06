package com.netnafess.secours;

import com.netnafess.commun.config.Config;
import com.netnafess.commun.jms.ConnexionJms;
import com.netnafess.commun.jms.NomsJms;
import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.MessageChat;
import com.netnafess.commun.rmi.RegistreSurvivants;
import com.netnafess.commun.tcp.ClientChat;
import com.netnafess.commun.tcp.FabriqueSockets;
import com.netnafess.commun.ui.CarteSignaux;
import com.netnafess.commun.ui.PanneauChat;
import com.netnafess.commun.ui.Ui;

import javax.jms.MessageConsumer;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Application du secouriste.
 * JMS (Queue) : reçoit les urgences | RMI : prise en charge, fiche, « retrouvé »
 * TCP+SSL : chat avec les familles et commande « faire sonner » | RMI : carte des signaux
 */
public class FenetreSecouriste extends JFrame {

    private final RegistreSurvivants registre;
    private final String monId;
    private final String monNom;
    private ConnexionJms jms;
    private ClientChat chat;

    private final ModeleUrgences urgences = new ModeleUrgences();
    private final JTable tableUrgences = new JTable(urgences);
    private final PanneauChat panneauChat = new PanneauChat();
    private final CarteSignaux carte = new CarteSignaux();
    private final JTextArea journal = Ui.zoneJournal(5);
    private final JTabbedPane onglets = new JTabbedPane();

    public FenetreSecouriste(RegistreSurvivants registre, String monId, String monNom) {
        super("Netnafess - Secouriste " + monNom);
        this.registre = registre;
        this.monId = monId;
        this.monNom = monNom;

        // --- gauche : les urgences ---
        tableUrgences.setRowHeight(26);
        tableUrgences.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tableUrgences.getColumnModel().getColumn(0).setCellRenderer(new RenduPriorite());
        int[] largeurs = {60, 230, 130, 105, 135, 70, 120};
        for (int i = 0; i < largeurs.length; i++) {
            tableUrgences.getColumnModel().getColumn(i).setPreferredWidth(largeurs[i]);
        }
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        boutons.add(Ui.bouton("Prendre en charge", Ui.BLEU, e -> prendreEnCharge()));
        boutons.add(Ui.bouton("Voir la fiche", null, e -> voirFiche()));
        boutons.add(Ui.bouton("Faire sonner le téléphone", Ui.ORANGE, e -> faireSonner()));
        boutons.add(Ui.bouton("Marquer retrouvé(e)", Ui.VERT, e -> marquerRetrouve()));
        JPanel gauche = new JPanel(new BorderLayout(4, 4));
        gauche.add(Ui.titre("Urgences (Queue JMS, triées par priorité)"), BorderLayout.NORTH);
        gauche.add(new JScrollPane(tableUrgences), BorderLayout.CENTER);
        gauche.add(boutons, BorderLayout.SOUTH);

        // --- droite : chat et carte ---
        onglets.addTab("Messages des familles", panneauChat);
        onglets.addTab("Carte des signaux", carte);

        JSplitPane separation = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, gauche, onglets);
        separation.setResizeWeight(0.62);
        JPanel contenu = new JPanel(new BorderLayout(4, 4));
        contenu.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        contenu.add(separation, BorderLayout.CENTER);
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
        setSize(1350, 720);
        setLocationByPlatform(true);

        connecterServices();
        new Timer(Config.entier("ui.rafraichissement.secondes") * 1000, e -> rafraichirCarte()).start();
    }

    private void connecterServices() {
        // JMS : consommateur de la Queue des secours
        Ui.enArrierePlan(this, () -> {
            ConnexionJms connexion = new ConnexionJms(null);
            MessageConsumer consommateur = connexion.reception().createConsumer(connexion.queue(NomsJms.QUEUE_SECOURS));
            consommateur.setMessageListener(message -> {
                try {
                    DemandeRecue d = DemandeRecue.depuis(message);
                    SwingUtilities.invokeLater(() -> urgenceRecue(d));
                } catch (Exception e) {
                    System.err.println("Demande illisible : " + e.getMessage());
                }
            });
            return connexion;
        }, connexion -> {
            jms = connexion;
            Ui.journal(journal, "En attente des urgences (Queue JMS « " + NomsJms.QUEUE_SECOURS + " »).");
        }, erreur -> Ui.journal(journal, "JMS indisponible (ActiveMQ est-il démarré ?) : " + erreur.getMessage()));

        // TCP + SSL : chat
        Ui.enArrierePlan(this,
                () -> new ClientChat(monId, monNom,
                        message -> SwingUtilities.invokeLater(() -> messageRecu(message)),
                        () -> SwingUtilities.invokeLater(() -> Ui.journal(journal, "Chat déconnecté du serveur."))),
                client -> {
                    chat = client;
                    panneauChat.brancher(client, monId, monNom);
                    Ui.journal(journal, "Chat connecté (TCP" + (FabriqueSockets.sslActif() ? " chiffré SSL" : "") + ").");
                },
                erreur -> Ui.journal(journal, "Chat indisponible : " + erreur.getMessage()));
    }

    // ------------------------------------------------------------------ réceptions

    private void urgenceRecue(DemandeRecue d) {
        urgences.ajouter(d);
        Ui.journal(journal, "URGENCE priorité " + d.priorite + " : " + d.type.getLibelle() + " - " + d.nom);
        Toolkit.getDefaultToolkit().beep();
    }

    private void messageRecu(MessageChat m) {
        panneauChat.afficher(m);
        onglets.setSelectedIndex(0);
        Ui.journal(journal, "Message de " + m.getNomExpediteur());
    }

    // ------------------------------------------------------------------ actions

    private DemandeRecue selection() {
        int ligne = tableUrgences.getSelectedRow();
        if (ligne < 0) {
            Ui.info(this, "Sélectionnez d'abord une urgence.");
            return null;
        }
        return urgences.get(tableUrgences.convertRowIndexToModel(ligne));
    }

    private void prendreEnCharge() {
        DemandeRecue d = selection();
        if (d == null) {
            return;
        }
        Ui.enArrierePlan(this, () -> {
            registre.prendreEnCharge(d.idCivil, monId, monNom);
            return null;
        }, r -> {
            d.priseEnChargePar = monNom;
            urgences.miseAJour();
            Ui.journal(journal, "Vous prenez en charge " + d.nom + ". Sa famille est prévenue.");
        });
    }

    private void voirFiche() {
        DemandeRecue d = selection();
        if (d == null) {
            return;
        }
        Ui.enArrierePlan(this, () -> registre.getCivil(d.idCivil), c -> {
            if (c == null) {
                Ui.info(this, "Personne inconnue du serveur.");
                return;
            }
            JOptionPane.showMessageDialog(this, fiche(c), "Fiche de " + c.getNom(), JOptionPane.INFORMATION_MESSAGE);
        });
    }

    private String fiche(Civil c) {
        return "Nom : " + c.getNom() + " (" + c.getAge() + " ans)\n"
                + "Zone : " + c.getZone().getLibelle() + "\n"
                + "Statut : " + c.getStatut().getLibelle() + (c.isSos() ? " - SOS" : "") + "\n"
                + "Signes distinctifs : " + (c.getSignes().isEmpty() ? "-" : c.getSignes()) + "\n"
                + "Position : " + String.format(java.util.Locale.ROOT, "%.5f, %.5f", c.getLatitude(), c.getLongitude()) + "\n"
                + "Batterie : " + c.getBatterie() + " %   (signal toutes les " + c.getIntervalleSecondes() + " s)\n"
                + "Dernier signal : " + Ui.heure(c.getDernierSignal());
    }

    /** La commande part par TCP : le téléphone de la victime sonne (s'il est encore connecté). */
    private void faireSonner() {
        DemandeRecue d = selection();
        if (d == null) {
            return;
        }
        if (chat == null) {
            Ui.info(this, "Chat non connecté.");
            return;
        }
        Ui.enArrierePlan(this, () -> {
            chat.envoyer(MessageChat.sonnerie(monId, monNom, d.idCivil));
            return null;
        }, r -> Ui.journal(journal, "Commande « faire sonner » envoyée au téléphone de " + d.nom + "."));
    }

    private void marquerRetrouve() {
        DemandeRecue d = selection();
        if (d == null) {
            return;
        }
        int choix = JOptionPane.showConfirmDialog(this, d.nom + " a-t-il/elle été retrouvé(e) ?", "Sauvetage",
                JOptionPane.YES_NO_OPTION);
        if (choix != JOptionPane.YES_OPTION) {
            return;
        }
        Ui.enArrierePlan(this, () -> {
            registre.marquerRetrouve(d.idCivil, monNom);
            return null;
        }, r -> {
            urgences.retirer(d.idCivil);
            Ui.journal(journal, d.nom + " est retrouvé(e). Sa famille est prévenue automatiquement (JMS).");
        });
    }

    private void rafraichirCarte() {
        if (onglets.getSelectedComponent() != carte) {
            return;   // inutile d'interroger le serveur si la carte n'est pas visible
        }
        Ui.enArrierePlan(this, registre::listerCivils, carte::setCivils, erreur -> { });
    }

    private void fermer() {
        if (jms != null) {
            jms.close();
        }
        if (chat != null) {
            chat.close();
        }
        dispose();
        System.exit(0);
    }

    /** Colonne « Priorité » : 9 en rouge, 7 en noir, le reste en gris. */
    private static class RenduPriorite extends DefaultTableCellRenderer {
        RenduPriorite() {
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object valeur, boolean selection,
                                                       boolean focus, int ligne, int colonne) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(table, valeur, selection, focus, ligne, colonne);
            int p = (Integer) valeur;
            l.setFont(l.getFont().deriveFont(Font.BOLD));
            if (!selection) {
                l.setBackground(p >= 9 ? Ui.ROUGE : p >= 7 ? Ui.NOIR : Ui.GRIS);
                l.setForeground(Color.WHITE);
            }
            return l;
        }
    }
}
