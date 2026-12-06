package com.netnafess.serveur.tcp;

import com.netnafess.commun.Journal;
import com.netnafess.commun.modele.MessageChat;
import com.netnafess.commun.tcp.FabriqueSockets;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Serveur TCP du chat : accepte les connexions (SSL si activé) et confie chaque client
 * à un thread du pool. Il route ensuite chaque message vers son destinataire.
 */
public class ServeurChat implements Runnable {

    private final ServerSocket serveur;
    private final ExecutorService pool = Executors.newFixedThreadPool(50);
    private final Map<String, GestionnaireClient> connectes = new ConcurrentHashMap<>();

    public ServeurChat(int port) throws IOException, GeneralSecurityException {
        serveur = FabriqueSockets.creerServerSocket(port);
    }

    @Override
    public void run() {
        Journal.info("TCP", "Chat en écoute sur le port " + serveur.getLocalPort()
                + (FabriqueSockets.sslActif() ? " (chiffré SSL/TLS)" : " (NON chiffré)"));
        while (!serveur.isClosed()) {
            try {
                Socket client = serveur.accept();          // attend un nouveau client
                pool.submit(new GestionnaireClient(client, this));
            } catch (IOException e) {
                if (!serveur.isClosed()) {
                    Journal.erreur("TCP", e.getMessage());
                }
            }
        }
    }

    void inscrire(String id, GestionnaireClient gestionnaire) {
        GestionnaireClient ancien = connectes.put(id, gestionnaire);
        if (ancien != null && ancien != gestionnaire) {
            ancien.fermer();   // même personne reconnectée : on ferme l'ancienne connexion
        }
    }

    void desinscrire(String id, GestionnaireClient gestionnaire) {
        if (id != null) {
            connectes.remove(id, gestionnaire);
        }
    }

    void router(MessageChat message, GestionnaireClient expediteur) {
        GestionnaireClient destinataire = message.getA() == null ? null : connectes.get(message.getA());
        if (destinataire == null) {
            expediteur.envoyer(MessageChat.info(message.getDe(),
                    "Message non remis : " + message.getA() + " n'est pas connecté pour le moment."));
            return;
        }
        destinataire.envoyer(message);
    }

    public void arreter() {
        try {
            serveur.close();
        } catch (IOException ignored) {
            // rien à faire
        }
        pool.shutdownNow();
    }
}
