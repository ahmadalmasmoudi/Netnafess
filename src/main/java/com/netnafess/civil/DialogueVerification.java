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
import java.awt.Font;

/**
 * Fenêtre « Êtes-vous en sécurité ? » affichée après une frappe dans la zone.
 * Compte à rebours ; le bouton « Je vais bien » appelle le serveur par RMI.
 */
public class DialogueVerification extends JDialog {

    private final JLabel compteur = new JLabel("", SwingConstants.CENTER);
    private final JLabel explication = new JLabel("", SwingConstants.CENTER);
    private final Timer minuterie;
    private int secondesRestantes;

    public DialogueVerification(JFrame parent, int delaiSecondes, Runnable jeVaisBien) {
        super(parent, "Netnafess - Êtes-vous en sécurité ?", false);
        this.secondesRestantes = delaiSecondes;

        JPanel contenu = new JPanel(new BorderLayout(10, 10));
        contenu.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        JLabel question = new JLabel("<html><center>Une frappe a été signalée dans votre zone.<br>"
                + "<b>Êtes-vous en sécurité ?</b></center></html>", SwingConstants.CENTER);
        question.setFont(question.getFont().deriveFont(16f));
        compteur.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 48));
        explication.setText("Sans réponse, les secours seront prévenus.");

        JButton ok = Ui.bouton("JE VAIS BIEN", Ui.VERT, e -> {
            jeVaisBien.run();
            fermer();
        });
        ok.setFont(ok.getFont().deriveFont(Font.BOLD, 20f));

        JPanel centre = new JPanel(new BorderLayout());
        centre.add(compteur, BorderLayout.CENTER);
        centre.add(explication, BorderLayout.SOUTH);
        contenu.add(question, BorderLayout.NORTH);
        contenu.add(centre, BorderLayout.CENTER);
        contenu.add(ok, BorderLayout.SOUTH);
        setContentPane(contenu);

        // javax.swing.Timer : le code s'exécute dans le thread Swing, on peut modifier l'interface
        minuterie = new Timer(1000, e -> tic());
        afficherTemps();
        setSize(440, 300);
        setLocationRelativeTo(parent);
        setAlwaysOnTop(true);
    }

    public void demarrer() {
        minuterie.start();
        setVisible(true);
    }

    private void tic() {
        secondesRestantes--;
        afficherTemps();
        if (secondesRestantes <= 0) {
            minuterie.stop();
            compteur.setText("--:--");
            compteur.setForeground(Ui.ROUGE);
            explication.setText("<html><center>Aucune réponse : les secours vont être prévenus.<br>"
                    + "Vous pouvez encore appuyer sur « Je vais bien ».</center></html>");
        }
    }

    private void afficherTemps() {
        compteur.setText(String.format("%d:%02d", secondesRestantes / 60, secondesRestantes % 60));
    }

    public void fermer() {
        minuterie.stop();
        dispose();
    }
}
