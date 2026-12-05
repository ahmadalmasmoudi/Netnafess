package com.netnafess.commun.modele;

/** Types de demandes envoyées dans la Queue JMS des secours, avec leur priorité JMS (0 à 9). */
public enum TypeDemande {
    SANS_REPONSE("Téléphone actif, ne répond pas", 9),
    SOS("SOS : personne coincée", 9),
    SANS_SIGNAL("Sans signal", 7),
    AIDE("Demande d'aide", 4);   // 4 = priorité normale par défaut en JMS

    private final String libelle;
    private final int priorite;

    TypeDemande(String libelle, int priorite) {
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
