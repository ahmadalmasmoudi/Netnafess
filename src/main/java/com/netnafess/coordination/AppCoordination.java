package com.netnafess.coordination;

import com.netnafess.commun.rmi.AnnuaireRmi;
import com.netnafess.commun.rmi.RegistreSurvivants;
import com.netnafess.commun.ui.Ui;

import javax.swing.SwingUtilities;

/** Point d'entrée du centre de coordination. */
public class AppCoordination {

    public static void main(String[] args) throws Exception {
        Ui.appliquerTheme();
        try {
            RegistreSurvivants registre = AnnuaireRmi.chercherRegistre();   // lookup JNDI -> RMI
            SwingUtilities.invokeLater(() -> new FenetreCoordination(registre).setVisible(true));
        } catch (Exception e) {
            SwingUtilities.invokeAndWait(() -> Ui.erreur(null, e));
            System.exit(1);
        }
    }
}
