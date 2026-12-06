package com.netnafess.civil;

import com.netnafess.commun.ui.Ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Commande « faire sonner » reçue par TCP : le téléphone sonne en boucle et l'écran clignote.
 * Sous les décombres, le bruit aide les secouristes à localiser la victime.
 */
public final class AlarmeSonore {

    private static final int DUREE_MAX_MS = 60_000;
    private static JDialog fenetreOuverte;   // utilisée uniquement dans le thread Swing

    private AlarmeSonore() {
    }

    /** À appeler dans le thread Swing. */
    public static void declencher(JFrame parent, String secouriste) {
        if (fenetreOuverte != null) {
            return;   // déjà en train de sonner
        }
        JDialog fenetre = new JDialog(parent, "ALARME - Netnafess", false);
        JPanel fond = new JPanel(new BorderLayout(10, 10));
        fond.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JLabel texte = new JLabel("<html><center><b>ALARME</b><br>Le secouriste " + secouriste
                + " vous cherche.<br>Votre téléphone sonne pour l'aider à vous localiser.</center></html>",
                SwingConstants.CENTER);
        texte.setForeground(Color.WHITE);
        texte.setFont(texte.getFont().deriveFont(Font.BOLD, 18f));
        fond.add(texte, BorderLayout.CENTER);

        long debut = System.currentTimeMillis();
        Timer sonnerie = new Timer(400, null);
        sonnerie.addActionListener(e -> {
            Toolkit.getDefaultToolkit().beep();
            boolean rouge = (System.currentTimeMillis() / 400) % 2 == 0;
            fond.setBackground(rouge ? Ui.ROUGE : new Color(40, 10, 10));
            if (System.currentTimeMillis() - debut > DUREE_MAX_MS) {
                arreter(fenetre, sonnerie);
            }
        });
        JButton stop = Ui.bouton("Arrêter l'alarme", Ui.GRIS, e -> arreter(fenetre, sonnerie));
        fond.add(stop, BorderLayout.SOUTH);
        fenetre.setContentPane(fond);
        fenetre.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                arreter(fenetre, sonnerie);
            }
        });
        fenetre.setSize(460, 230);
        fenetre.setLocationRelativeTo(parent);
        fenetre.setAlwaysOnTop(true);
        fenetreOuverte = fenetre;
        sonnerie.start();
        fenetre.setVisible(true);
    }

    private static void arreter(JDialog fenetre, Timer sonnerie) {
        sonnerie.stop();
        fenetre.dispose();
        fenetreOuverte = null;
    }
}
