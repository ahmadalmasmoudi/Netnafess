package com.netnafess.commun.modele;

import java.io.Serializable;

/**
 * Objet échangé sur la connexion TCP (sérialisé avec ObjectOutputStream).
 * Un même canal transporte le texte, les photos et la commande « faire sonner ».
 */
public class MessageChat implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Type {
        CONNEXION,   // premier message : « je suis X »
        TEXTE,
        PHOTO,
        SONNERIE,    // le secouriste fait sonner le téléphone de la victime
        INFO         // message du serveur (ex. « destinataire hors ligne »)
    }

    private final Type type;
    private final String de;             // identifiant de l'expéditeur
    private final String nomExpediteur;
    private final String a;              // identifiant du destinataire
    private final String texte;
    private final byte[] photo;
    private final long horodatage;

    private MessageChat(Type type, String de, String nomExpediteur, String a, String texte, byte[] photo) {
        this.type = type;
        this.de = de;
        this.nomExpediteur = nomExpediteur;
        this.a = a;
        this.texte = texte;
        this.photo = photo;
        this.horodatage = System.currentTimeMillis();
    }

    public static MessageChat connexion(String id, String nom) {
        return new MessageChat(Type.CONNEXION, id, nom, null, null, null);
    }

    public static MessageChat texte(String de, String nom, String a, String texte) {
        return new MessageChat(Type.TEXTE, de, nom, a, texte, null);
    }

    public static MessageChat photo(String de, String nom, String a, String legende, byte[] image) {
        return new MessageChat(Type.PHOTO, de, nom, a, legende, image);
    }

    public static MessageChat sonnerie(String de, String nom, String a) {
        return new MessageChat(Type.SONNERIE, de, nom, a, "Un secouriste fait sonner votre téléphone", null);
    }

    public static MessageChat info(String a, String texte) {
        return new MessageChat(Type.INFO, "SERVEUR", "Serveur Netnafess", a, texte, null);
    }

    public Type getType() { return type; }
    public String getDe() { return de; }
    public String getNomExpediteur() { return nomExpediteur; }
    public String getA() { return a; }
    public String getTexte() { return texte; }
    public byte[] getPhoto() { return photo; }
    public long getHorodatage() { return horodatage; }
}
