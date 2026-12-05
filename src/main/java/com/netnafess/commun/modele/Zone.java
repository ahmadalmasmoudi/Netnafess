package com.netnafess.commun.modele;

import java.util.ArrayList;
import java.util.List;

/** Zones de la bande de Gaza (position = centre approximatif de la zone). */
public enum Zone {
    GAZA_NORD("Gaza-Nord", 31.540, 34.495),
    GAZA_VILLE("Gaza-Ville", 31.500, 34.450),
    DEIR_AL_BALAH("Deir al-Balah", 31.417, 34.355),
    KHAN_YOUNES("Khan Younès", 31.346, 34.306),
    RAFAH("Rafah", 31.290, 34.255),
    HORS_GAZA("Hors de Gaza (famille)", 0, 0);

    private final String libelle;
    private final double latitude;
    private final double longitude;

    Zone(String libelle, double latitude, double longitude) {
        this.libelle = libelle;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getLibelle() {
        return libelle;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    /** Une personne « hors de Gaza » (la famille) n'envoie pas de signal et ne reçoit pas d'alerte. */
    public boolean estDansGaza() {
        return this != HORS_GAZA;
    }

    public static List<Zone> zonesDeGaza() {
        List<Zone> zones = new ArrayList<>();
        for (Zone z : values()) {
            if (z.estDansGaza()) {
                zones.add(z);
            }
        }
        return zones;
    }

    /** Utilisé par les JComboBox pour afficher un texte lisible. */
    @Override
    public String toString() {
        return libelle;
    }
}
