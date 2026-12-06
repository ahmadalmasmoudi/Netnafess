package com.netnafess.commun.ui;

import com.netnafess.commun.modele.Statut;

import javax.naming.NamingException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.rmi.RemoteException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/** Petites fonctions communes aux trois interfaces Swing. */
public final class Ui {

    public static final Color VERT = new Color(46, 160, 67);
    public static final Color ROUGE = new Color(218, 54, 51);
    public static final Color NOIR = new Color(15, 15, 15);
    public static final Color BLEU = new Color(56, 139, 253);
    public static final Color ORANGE = new Color(219, 130, 22);
    public static final Color GRIS = new Color(70, 76, 84);

    private Ui() {
    }

    /** Thème FlatLaf sombre ; si la librairie est absente, thème Nimbus de Java. */
    public static void appliquerTheme() {
        try {
            UIManager.setLookAndFeel("com.formdev.flatlaf.FlatDarkLaf");
        } catch (Exception e) {
            try {
                UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
            } catch (Exception ignored) {
                // on garde le thème par défaut
            }
        }
    }

    public static Color couleur(Statut statut) {
        switch (statut) {
            case VIVANT: return VERT;
            case ACTIF_SANS_REPONSE: return ROUGE;
            case SANS_SIGNAL: return NOIR;
            case RETROUVE: return BLEU;
            default: return GRIS;
        }
    }

    public static JButton bouton(String texte, Color fond, ActionListener action) {
        JButton b = new JButton(texte);
        if (fond != null) {
            b.setBackground(fond);
            b.setForeground(Color.WHITE);
        }
        b.setFocusPainted(false);
        b.addActionListener(action);
        return b;
    }

    public static JLabel titre(String texte) {
        JLabel l = new JLabel(texte);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 16f));
        l.setBorder(BorderFactory.createEmptyBorder(4, 2, 6, 2));
        return l;
    }

    /**
     * Exécute un travail réseau (RMI, CORBA, TCP) HORS du thread Swing pour ne pas figer
     * l'interface, puis exécute la suite DANS le thread Swing.
     */
    public static <T> void enArrierePlan(Component parent, Callable<T> travail, Consumer<T> suite) {
        enArrierePlan(parent, travail, suite, erreur -> erreur(parent, erreur));
    }

    /** Variante avec un traitement d'erreur personnalisé (ex. : afficher dans un journal plutôt qu'une boîte). */
    public static <T> void enArrierePlan(Component parent, Callable<T> travail, Consumer<T> suite,
                                         Consumer<Throwable> siErreur) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return travail.call();
            }

            @Override
            protected void done() {
                try {
                    T resultat = get();
                    if (suite != null) {
                        suite.accept(resultat);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    siErreur.accept(e.getCause());
                }
            }
        }.execute();
    }

    public static void erreur(Component parent, Throwable t) {
        JOptionPane.showMessageDialog(parent, messageLisible(t), "Netnafess - erreur", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Netnafess", JOptionPane.INFORMATION_MESSAGE);
    }

    public static String messageLisible(Throwable t) {
        if (t instanceof RemoteException) {
            return "Serveur central injoignable (est-il démarré ?)\n" + t.getMessage();
        }
        if (t instanceof NamingException) {
            return "Service introuvable dans l'annuaire JNDI : " + t.getMessage();
        }
        return t.getClass().getSimpleName() + " : " + t.getMessage();
    }

    public static String heure(long millis) {
        return new SimpleDateFormat("HH:mm:ss").format(new Date(millis));
    }

    /** Ajoute une ligne horodatée à un journal et fait défiler vers le bas. */
    public static void journal(JTextArea zone, String texte) {
        zone.append("[" + heure(System.currentTimeMillis()) + "] " + texte + "\n");
        zone.setCaretPosition(zone.getDocument().getLength());
    }

    public static JTextArea zoneJournal(int lignes) {
        JTextArea zone = new JTextArea(lignes, 40);
        zone.setEditable(false);
        zone.setLineWrap(true);
        zone.setWrapStyleWord(true);
        zone.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        return zone;
    }
}
