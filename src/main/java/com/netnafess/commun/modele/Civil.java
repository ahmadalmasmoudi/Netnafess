package com.netnafess.commun.modele;

import java.io.Serializable;

/**
 * Une personne enregistrée dans Netnafess.
 * Serializable : l'objet traverse le réseau par RMI (le client reçoit une COPIE).
 * Côté serveur, plusieurs threads (UDP, RMI, surveillance) modifient le même objet :
 * ils le font toujours à l'intérieur d'un bloc synchronized(civil).
 */
public class Civil implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final String nom;
    private final int age;
    private final Zone zone;
    private final String signes;          // signes distinctifs, utiles aux secouristes
    private final long enregistreLe;

    private Statut statut = Statut.VIVANT;
    private double latitude;
    private double longitude;
    private int batterie = 100;
    private int intervalleSecondes = 10;  // fréquence annoncée des signaux UDP
    private long dernierSignal;           // heure du dernier signal UDP reçu (ms)
    private long verificationDemandeeA;   // 0 = aucune vérification de conscience en cours
    private long derniereConfirmation;    // dernier « Je vais bien »
    private boolean sos;
    private String secouriste;            // nom du secouriste qui a pris la personne en charge
    private String idSecouriste;          // son identifiant (pour lui écrire dans le chat)
    private String hopital;               // hôpital où un lit a été réservé

    public Civil(String id, String nom, int age, Zone zone, String signes) {
        this.id = id;
        this.nom = nom;
        this.age = age;
        this.zone = zone;
        this.signes = signes == null ? "" : signes;
        this.enregistreLe = System.currentTimeMillis();
        this.dernierSignal = enregistreLe;
    }

    /** Copie complète, faite sous verrou pour obtenir un état cohérent. */
    public synchronized Civil copie() {
        Civil c = new Civil(id, nom, age, zone, signes);
        c.statut = statut;
        c.latitude = latitude;
        c.longitude = longitude;
        c.batterie = batterie;
        c.intervalleSecondes = intervalleSecondes;
        c.dernierSignal = dernierSignal;
        c.verificationDemandeeA = verificationDemandeeA;
        c.derniereConfirmation = derniereConfirmation;
        c.sos = sos;
        c.secouriste = secouriste;
        c.idSecouriste = idSecouriste;
        c.hopital = hopital;
        return c;
    }

    public String getId() { return id; }
    public String getNom() { return nom; }
    public int getAge() { return age; }
    public Zone getZone() { return zone; }
    public String getSignes() { return signes; }
    public long getEnregistreLe() { return enregistreLe; }

    public Statut getStatut() { return statut; }
    public void setStatut(Statut statut) { this.statut = statut; }

    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public void setPosition(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public int getBatterie() { return batterie; }
    public void setBatterie(int batterie) { this.batterie = batterie; }

    public int getIntervalleSecondes() { return intervalleSecondes; }
    public void setIntervalleSecondes(int intervalleSecondes) { this.intervalleSecondes = intervalleSecondes; }

    public long getDernierSignal() { return dernierSignal; }
    public void setDernierSignal(long dernierSignal) { this.dernierSignal = dernierSignal; }

    public long getVerificationDemandeeA() { return verificationDemandeeA; }
    public void setVerificationDemandeeA(long verificationDemandeeA) { this.verificationDemandeeA = verificationDemandeeA; }

    public long getDerniereConfirmation() { return derniereConfirmation; }
    public void setDerniereConfirmation(long derniereConfirmation) { this.derniereConfirmation = derniereConfirmation; }

    public boolean isSos() { return sos; }
    public void setSos(boolean sos) { this.sos = sos; }

    public String getSecouriste() { return secouriste; }
    public void setSecouriste(String secouriste) { this.secouriste = secouriste; }

    public String getIdSecouriste() { return idSecouriste; }
    public void setIdSecouriste(String idSecouriste) { this.idSecouriste = idSecouriste; }

    public String getHopital() { return hopital; }
    public void setHopital(String hopital) { this.hopital = hopital; }

    @Override
    public String toString() {
        return nom + " (" + id + ", " + zone.getLibelle() + ")";
    }
}
