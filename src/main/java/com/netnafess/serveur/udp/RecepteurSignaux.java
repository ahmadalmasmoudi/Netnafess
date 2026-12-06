package com.netnafess.serveur.udp;
import com.netnafess.commun.Journal;
import com.netnafess.serveur.rmi.RegistreSurvivantsImpl;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
/**
 * Reçoit les signaux « je suis vivant » envoyés en UDP par les téléphones.
 * Format d'un datagramme : VIVANT;id;latitude;longitude;batterie;intervalleSecondes
 * UDP n'a pas de connexion : un seul thread suffit pour recevoir les signaux de tout le monde.
 */
public class RecepteurSignaux implements Runnable {
    private final DatagramSocket socket;
    private final RegistreSurvivantsImpl registre;
    private volatile boolean actif = true;
    public RecepteurSignaux(int port, RegistreSurvivantsImpl registre) throws SocketException {
        this.socket = new DatagramSocket(port);
        this.registre = registre;
    }
    @Override
    public void run() {
        Journal.info("UDP", "En écoute des signaux sur le port " + socket.getLocalPort());
        byte[] tampon = new byte[512];
        while (actif) {
            try {
                DatagramPacket paquet = new DatagramPacket(tampon, tampon.length);
                socket.receive(paquet); // bloquant jusqu'à l'arrivée d'un signal
                traiter(new String(paquet.getData(), 0, paquet.getLength(), StandardCharsets.UTF_8));
            } catch (IOException e) {

                if (actif) {
                    Journal.erreur("UDP", e.getMessage());
                }
            }
        }
    }
    void traiter(String texte) {
        String[] morceaux = texte.trim().split(";");
        if (morceaux.length != 6 || !"VIVANT".equals(morceaux[0])) {
            Journal.erreur("UDP", "signal mal formé ignoré : " + texte);
            return;
        }
        try {
            registre.enregistrerSignal(morceaux[1],
                    Double.parseDouble(morceaux[2]),
                    Double.parseDouble(morceaux[3]),
                    Integer.parseInt(morceaux[4]),
                    Integer.parseInt(morceaux[5]));
        } catch (NumberFormatException e) {
            Journal.erreur("UDP", "valeur numérique invalide dans : " + texte);
        }
    }
    public void arreter() {
        actif = false;
        socket.close();
    }
}