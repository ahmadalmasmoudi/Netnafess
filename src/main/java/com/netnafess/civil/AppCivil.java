package com.netnafess.civil;

import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.Zone;
import com.netnafess.commun.rmi.AnnuaireRmi;
import com.netnafess.commun.rmi.RegistreSurvivants;
import com.netnafess.commun.ui.Ui;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import java.awt.GridLayout;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Point d'entrée du téléphone « Netnafess ».
 * L'identifiant est gardé dans donnees/<nom>.id : en relançant l'application avec le même nom,
 * on retrouve sa fiche ET son abonnement JMS durable (les alertes manquées arrivent).
 */
public class AppCivil {

    /** Ce que la personne saisit au démarrage. */
    private static class Identite {
        String nom;
        int age;
        Zone zone;
        String signes;
    }

    public static void main(String[] args) throws Exception {
        Ui.appliquerTheme();

        // 1) formulaire, dans le thread Swing
        final Identite[] saisie = new Identite[1];
        SwingUtilities.invokeAndWait(() -> saisie[0] = demanderIdentite());
        Identite identite = saisie[0];
        if (identite == null) {
            System.exit(0);
        }

        // 2) appels réseau, dans le thread principal (jamais dans le thread Swing)
        try {
            RegistreSurvivants registre = AnnuaireRmi.chercherRegistre();   // lookup JNDI -> RMI
            Civil moi = retrouverOuEnregistrer(registre, identite);
            SwingUtilities.invokeLater(() -> new FenetreCivil(registre, moi).setVisible(true));
        } catch (Exception e) {
            SwingUtilities.invokeAndWait(() -> Ui.erreur(null, e));
            System.exit(1);
        }
    }

    private static Identite demanderIdentite() {
        JTextField nom = new JTextField();
        JSpinner age = new JSpinner(new SpinnerNumberModel(30, 0, 120, 1));
        JComboBox<Zone> zone = new JComboBox<>(Zone.values());
        zone.setSelectedItem(Zone.RAFAH);
        JTextField signes = new JTextField();

        JPanel formulaire = new JPanel(new GridLayout(0, 1, 4, 4));
        formulaire.add(new JLabel("Nom et prénom :"));
        formulaire.add(nom);
        formulaire.add(new JLabel("Âge :"));
        formulaire.add(age);
        formulaire.add(new JLabel("Où êtes-vous ?"));
        formulaire.add(zone);
        formulaire.add(new JLabel("Signes distinctifs (vêtements, cicatrice...) :"));
        formulaire.add(signes);

        while (true) {
            int choix = JOptionPane.showConfirmDialog(null, formulaire, "Netnafess - Je suis vivant",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choix != JOptionPane.OK_OPTION) {
                return null;
            }
            if (!nom.getText().trim().isEmpty()) {
                Identite id = new Identite();
                id.nom = nom.getText().trim();
                id.age = (Integer) age.getValue();
                id.zone = (Zone) zone.getSelectedItem();
                id.signes = signes.getText().trim();
                return id;
            }
            Ui.info(null, "Le nom est obligatoire.");
        }
    }

    /** Réutilise l'identifiant enregistré localement s'il est encore connu du serveur, sinon s'enregistre. */
    private static Civil retrouverOuEnregistrer(RegistreSurvivants registre, Identite identite) throws IOException {
        File fichier = new File("donnees", identite.nom.toLowerCase().replaceAll("[^a-z0-9]", "_") + ".id");
        if (fichier.isFile()) {
            String ancienId = new String(Files.readAllBytes(fichier.toPath()), StandardCharsets.UTF_8).trim();
            Civil fiche = registre.getCivil(ancienId);
            if (fiche != null && fiche.getZone() == identite.zone) {
                return fiche;
            }
        }
        Civil moi = registre.enregistrer(identite.nom, identite.age, identite.zone, identite.signes);
        File dossier = fichier.getParentFile();
        if (!dossier.isDirectory() && !dossier.mkdirs()) {
            throw new IOException("Impossible de créer le dossier " + dossier.getAbsolutePath());
        }
        Files.write(fichier.toPath(), moi.getId().getBytes(StandardCharsets.UTF_8));
        return moi;
    }
}
