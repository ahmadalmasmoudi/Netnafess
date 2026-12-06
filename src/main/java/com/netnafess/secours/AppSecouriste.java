package com.netnafess.secours;

import com.netnafess.commun.rmi.AnnuaireRmi;
import com.netnafess.commun.rmi.RegistreSurvivants;
import com.netnafess.commun.ui.Ui;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** Point d'entrée de l'application du secouriste. */
public class AppSecouriste {

    public static void main(String[] args) throws Exception {
        Ui.appliquerTheme();
        final String[] saisie = new String[1];
        SwingUtilities.invokeAndWait(() -> saisie[0] = JOptionPane.showInputDialog(null,
                "Votre nom de secouriste :", "Netnafess - Secours", JOptionPane.QUESTION_MESSAGE));
        String nom = saisie[0] == null ? "" : saisie[0].trim();
        if (nom.isEmpty()) {
            System.exit(0);
        }
        // identifiant utilisé dans le chat, ex. « SEC-KARIM »
        String id = "SEC-" + nom.toUpperCase().replaceAll("[^A-Z0-9]", "");
        try {
            RegistreSurvivants registre = AnnuaireRmi.chercherRegistre();   // lookup JNDI -> RMI
            SwingUtilities.invokeLater(() -> new FenetreSecouriste(registre, id, nom).setVisible(true));
        } catch (Exception e) {
            SwingUtilities.invokeAndWait(() -> Ui.erreur(null, e));
            System.exit(1);
        }
    }
}
