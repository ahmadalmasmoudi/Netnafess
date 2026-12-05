package com.netnafess.commun.modele;

/** Messages prédéfinis : une seule touche, très peu de données à transmettre. */
public enum TypeAide {
    EAU("Besoin d'eau potable"),
    NOURRITURE("Besoin de nourriture"),
    MEDICAMENTS("Besoin de médicaments"),
    ABRI("Besoin d'un abri");

    private final String libelle;

    TypeAide(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
