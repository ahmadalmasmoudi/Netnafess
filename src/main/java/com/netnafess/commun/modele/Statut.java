package com.netnafess.commun.modele;

/**
 * Les 3 statuts de surveillance, plus « Retrouvé » qui clôt un sauvetage.
 *
 *  Statut                          Signal UDP  Réponse humaine  Priorité
 *  VIVANT (confirmé)               oui         oui              aucune
 *  ACTIF_SANS_REPONSE              oui         non              9 (maximale)
 *  SANS_SIGNAL                     non         non              7 (haute)
 */
public enum Statut {
    VIVANT("Vivant (confirmé)", 0),
    ACTIF_SANS_REPONSE("Téléphone actif, ne répond pas", 9),
    SANS_SIGNAL("Sans signal", 7),
    RETROUVE("Retrouvé", 0);

    private final String libelle;
    private final int priorite;

    Statut(String libelle, int priorite) {
        this.libelle = libelle;
        this.priorite = priorite;
    }

    public String getLibelle() {
        return libelle;
    }

    public int getPriorite() {
        return priorite;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
