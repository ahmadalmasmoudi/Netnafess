package com.netnafess.commun.tcp;

import com.netnafess.commun.config.Config;
import com.netnafess.commun.modele.MessageChat;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.security.GeneralSecurityException;
import java.util.function.Consumer;

/**
 * Client TCP du chat (utilisé par le civil, la famille et le secouriste).
 * Un thread dédié lit en continu les messages arrivant du serveur.
 */
public class ClientChat implements AutoCloseable {

    private final Socket socket;
    private final ObjectOutputStream sortie;
    private final ObjectInputStream entree;
    private volatile boolean actif = true;

    public ClientChat(String monId, String monNom, Consumer<MessageChat> recepteur, Runnable siDeconnexion)
            throws IOException, GeneralSecurityException {
        socket = FabriqueSockets.creerSocket(Config.texte("serveur.hote"), Config.entier("tcp.port"));
        // Important : créer le flux de SORTIE et le vider (flush) AVANT le flux d'entrée,
        // sinon client et serveur attendent chacun l'en-tête de l'autre (interblocage).
        sortie = new ObjectOutputStream(socket.getOutputStream());
        sortie.flush();
        entree = new ObjectInputStream(socket.getInputStream());
        envoyer(MessageChat.connexion(monId, monNom));

        Thread lecteur = new Thread(() -> lire(recepteur, siDeconnexion), "lecteur-chat-" + monId);
        lecteur.setDaemon(true);
        lecteur.start();
    }

    private void lire(Consumer<MessageChat> recepteur, Runnable siDeconnexion) {
        try {
            while (actif) {
                Object objet = entree.readObject();
                if (objet instanceof MessageChat) {
                    recepteur.accept((MessageChat) objet);
                }
            }
        } catch (EOFException | SocketException e) {
            // connexion fermée
        } catch (IOException | ClassNotFoundException e) {
            if (actif) {
                System.err.println("Chat : lecture interrompue : " + e.getMessage());
            }
        } finally {
            if (actif && siDeconnexion != null) {
                siDeconnexion.run();
            }
        }
    }

    /** synchronized : deux threads ne doivent jamais écrire en même temps dans le flux. */
    public synchronized void envoyer(MessageChat message) throws IOException {
        sortie.writeObject(message);
        sortie.flush();
        sortie.reset();   // évite que le flux garde en mémoire tous les objets déjà envoyés (photos)
    }

    @Override
    public void close() {
        actif = false;
        try {
            socket.close();
        } catch (IOException ignored) {
            // rien à faire à la fermeture
        }
    }
}
