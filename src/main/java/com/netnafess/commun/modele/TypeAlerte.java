package com.netnafess.commun.modele;

/** Alertes publiées par le centre de coordination sur le Topic d'une zone. */
public enum TypeAlerte {
    FRAPPE("Frappe signalée"),
    EVACUATION("Ordre d'évacuation"),
    ABRI_PLEIN("Abri plein"),
    INFO("Information");

    private final String libelle;

    TypeAlerte(String libelle) {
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
