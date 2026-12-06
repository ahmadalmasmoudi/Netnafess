package com.netnafess.commun.ui;

import com.netnafess.commun.config.Config;
import com.netnafess.commun.modele.MessageChat;
import com.netnafess.commun.tcp.ClientChat;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Image;
import java.io.File;
import java.nio.file.Files;

/**
 * Panneau de discussion réutilisé par le civil/la famille et par le secouriste.
 * Texte et photos passent par le ClientChat (TCP, chiffré par SSL).
 */
public class PanneauChat extends JPanel {

    /** Une personne avec qui on discute. */
    public static class Correspondant {
        final String id;
        final String nom;

        Correspondant(String id, String nom) {
            this.id = id;
            this.nom = nom;
        }

        @Override
        public String toString() {
            return nom + " (" + id + ")";
        }
    }

    private final JComboBox<Correspondant> correspondants = new JComboBox<>();
    private final JPanel fil = new JPanel();
    private final JScrollPane defilement;
    private final JTextField saisie = new JTextField();
    private ClientChat client;
    private String monId;
    private String monNom;

    public PanneauChat() {
        super(new BorderLayout(6, 6));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JPanel haut = new JPanel(new BorderLayout(6, 0));
        haut.add(new JLabel("Discuter avec : "), BorderLayout.WEST);
        haut.add(correspondants, BorderLayout.CENTER);
        add(haut, BorderLayout.NORTH);

        fil.setLayout(new BoxLayout(fil, BoxLayout.Y_AXIS));
        defilement = new JScrollPane(fil);
        defilement.getVerticalScrollBar().setUnitIncrement(16);
        add(defilement, BorderLayout.CENTER);

        JPanel bas = new JPanel(new BorderLayout(6, 0));
        bas.add(saisie, BorderLayout.CENTER);
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        JButton photo = Ui.bouton("Joindre une photo", null, e -> envoyerPhoto());
        JButton envoyer = Ui.bouton("Envoyer", Ui.BLEU, e -> envoyerTexte());
        boutons.add(photo);
        boutons.add(envoyer);
        bas.add(boutons, BorderLayout.EAST);
        add(bas, BorderLayout.SOUTH);
        saisie.addActionListener(e -> envoyerTexte());
    }

    public void brancher(ClientChat client, String monId, String monNom) {
        this.client = client;
        this.monId = monId;
        this.monNom = monNom;
    }

    /** Ajoute (si besoin) un correspondant et le sélectionne éventuellement. À appeler dans le thread Swing. */
    public void ajouterCorrespondant(String id, String nom, boolean selectionner) {
        Correspondant trouve = null;
        for (int i = 0; i < correspondants.getItemCount(); i++) {
            if (correspondants.getItemAt(i).id.equals(id)) {
                trouve = correspondants.getItemAt(i);
            }
        }
        if (trouve == null) {
            trouve = new Correspondant(id, nom);
            correspondants.addItem(trouve);
        }
        if (selectionner) {
            correspondants.setSelectedItem(trouve);
        }
    }

    /** Affiche un message reçu. À appeler dans le thread Swing. */
    public void afficher(MessageChat m) {
        if (m.getType() == MessageChat.Type.TEXTE || m.getType() == MessageChat.Type.PHOTO) {
            ajouterCorrespondant(m.getDe(), m.getNomExpediteur(), correspondants.getSelectedItem() == null);
        }
        ajouterBulle(m.getNomExpediteur(), m.getHorodatage(), m.getTexte(), m.getPhoto(), false);
    }

    private Correspondant destinataire() {
        Correspondant c = (Correspondant) correspondants.getSelectedItem();
        if (c == null) {
            Ui.info(this, "Choisissez d'abord une personne à qui écrire.");
        }
        return c;
    }

    private void envoyerTexte() {
        String texte = saisie.getText().trim();
        Correspondant dest = destinataire();
        if (texte.isEmpty() || dest == null || client == null) {
            return;
        }
        MessageChat m = MessageChat.texte(monId, monNom, dest.id, texte);
        Ui.enArrierePlan(this, () -> {
            client.envoyer(m);
            return null;
        }, r -> {
            ajouterBulle("Moi -> " + dest.nom, m.getHorodatage(), texte, null, true);
            saisie.setText("");
        });
    }

    private void envoyerPhoto() {
        Correspondant dest = destinataire();
        if (dest == null || client == null) {
            return;
        }
        JFileChooser choix = new JFileChooser();
        choix.setFileFilter(new FileNameExtensionFilter("Images", "jpg", "jpeg", "png", "gif"));
        if (choix.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File fichier = choix.getSelectedFile();
        long maxOctets = Config.entier("photo.taille.max.ko") * 1024L;
        if (fichier.length() > maxOctets) {
            Ui.info(this, "Photo trop lourde (maximum " + Config.entier("photo.taille.max.ko") + " Ko).");
            return;
        }
        Ui.enArrierePlan(this, () -> {
            byte[] image = Files.readAllBytes(fichier.toPath());
            client.envoyer(MessageChat.photo(monId, monNom, dest.id, "Photo : " + fichier.getName(), image));
            return image;
        }, image -> ajouterBulle("Moi -> " + dest.nom, System.currentTimeMillis(), "Photo envoyée", image, true));
    }

    private void ajouterBulle(String auteur, long heure, String texte, byte[] photo, boolean moi) {
        JPanel bulle = new JPanel(new BorderLayout(2, 2));
        bulle.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(3, moi ? 60 : 4, 3, moi ? 4 : 60),
                BorderFactory.createLineBorder(moi ? Ui.BLEU : Ui.GRIS, 1, true)));
        JLabel entete = new JLabel(" " + auteur + "  -  " + Ui.heure(heure));
        entete.setForeground(moi ? new Color(140, 180, 255) : new Color(180, 180, 180));
        bulle.add(entete, BorderLayout.NORTH);
        if (texte != null) {
            JLabel corps = new JLabel("<html><div style='width:260px'>" + echapper(texte) + "</div></html>");
            corps.setBorder(BorderFactory.createEmptyBorder(2, 6, 4, 6));
            bulle.add(corps, BorderLayout.CENTER);
        }
        if (photo != null) {
            ImageIcon icone = new ImageIcon(photo);
            int largeur = Math.min(220, Math.max(1, icone.getIconWidth()));
            Image reduite = icone.getImage().getScaledInstance(largeur, -1, Image.SCALE_SMOOTH);
            JLabel image = new JLabel(new ImageIcon(reduite));
            image.setBorder(BorderFactory.createEmptyBorder(2, 6, 6, 6));
            bulle.add(image, BorderLayout.SOUTH);
        }
        bulle.setAlignmentX(Component.LEFT_ALIGNMENT);
        bulle.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, bulle.getPreferredSize().height));
        fil.add(bulle);
        fil.add(Box.createVerticalStrut(4));
        fil.revalidate();
        SwingUtilities.invokeLater(() ->
                defilement.getVerticalScrollBar().setValue(defilement.getVerticalScrollBar().getMaximum()));
    }

    private static String echapper(String texte) {
        return texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
