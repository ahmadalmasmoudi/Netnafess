package com.netnafess.civil;

import com.netnafess.commun.config.Config;
import com.netnafess.commun.modele.Civil;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Le « téléphone » : envoie en UDP un signal « je suis vivant » toutes les 10 s,
 * ou toutes les 60 s quand la batterie passe sous 20 % (mode économie).
 * Perdre un signal n'est pas grave : le suivant arrive peu après. UDP est donc idéal ici.
 */
public class EmetteurSignal {

    private final String id;
    private final DatagramSocket socket;
    private final InetAddress serveur;
    private final int port;
    private final int intervalleNormal = Config.entier("signal.intervalle.normal.secondes");
    private final int intervalleEconomie = Config.entier("signal.intervalle.economie.secondes");
    private final int seuilBatterie = Config.entier("signal.seuil.batterie.economie");

    // volatile : modifiés par le thread Swing, lus par le thread d'envoi
    private volatile double latitude;
    private volatile double longitude;
    private volatile int batterie = 80;
    private volatile boolean signalCoupe;
    private volatile long dernierEnvoi;
    private volatile boolean actif = true;

    public EmetteurSignal(Civil moi) throws SocketException, UnknownHostException {
        this.id = moi.getId();
        this.latitude = moi.getLatitude();
        this.longitude = moi.getLongitude();
        this.socket = new DatagramSocket();
        this.serveur = InetAddress.getByName(Config.texte("serveur.hote"));
        this.port = Config.entier("udp.port");
    }

    public void demarrer() {
        Thread t = new Thread(this::boucle, "emetteur-udp");
        t.setDaemon(true);
        t.start();
    }

    /** On vérifie toutes les 0,5 s si c'est l'heure d'envoyer : un changement de batterie s'applique tout de suite. */
    private void boucle() {
        while (actif) {
            if (!signalCoupe && System.currentTimeMillis() - dernierEnvoi >= intervalleSecondes() * 1000L) {
                envoyer();
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void envoyer() {
        // petite dérive aléatoire pour simuler un GPS
        ThreadLocalRandom hasard = ThreadLocalRandom.current();
        latitude += (hasard.nextDouble() - 0.5) * 0.0004;
        longitude += (hasard.nextDouble() - 0.5) * 0.0004;
        // Double.toString : toujours un point décimal, même sur un Windows réglé en français
        String message = "VIVANT;" + id + ";" + latitude + ";" + longitude + ";" + batterie + ";" + intervalleSecondes();
        byte[] donnees = message.getBytes(StandardCharsets.UTF_8);
        try {
            socket.send(new DatagramPacket(donnees, donnees.length, serveur, port));
            dernierEnvoi = System.currentTimeMillis();
        } catch (IOException e) {
            System.err.println("Signal UDP non envoyé : " + e.getMessage());
        }
    }

    public int intervalleSecondes() {
        return batterie < seuilBatterie ? intervalleEconomie : intervalleNormal;
    }

    public boolean modeEconomie() {
        return batterie < seuilBatterie;
    }

    public void setBatterie(int batterie) {
        this.batterie = batterie;
    }

    /** Simulation pour la démo : un téléphone détruit n'envoie plus rien. */
    public void setSignalCoupe(boolean coupe) {
        this.signalCoupe = coupe;
    }

    public long getDernierEnvoi() {
        return dernierEnvoi;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void arreter() {
        actif = false;
        socket.close();
    }
}
