package com.netnafess.serveur.tcp;

import com.netnafess.commun.Journal;
import com.netnafess.commun.modele.MessageChat;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;

/** Gère UN client connecté au chat, dans son propre thread. */
class GestionnaireClient implements Runnable {

    private final Socket socket;
    private final ServeurChat serveur;
    private volatile ObjectOutputStream sortie;   // volatile : lu par d'autres threads (router)
    private volatile String id;
    private String nom = "?";

    GestionnaireClient(Socket socket, ServeurChat serveur) {
        this.socket = socket;
        this.serveur = serveur;
    }

    @Override
    public void run() {
        try (Socket s = socket) {
            // Sortie d'abord + flush (voir ClientChat), puis entrée
            ObjectOutputStream out = new ObjectOutputStream(s.getOutputStream());
            out.flush();
            sortie = out;
            ObjectInputStream entree = new ObjectInputStream(s.getInputStream());
            while (true) {
                Object objet = entree.readObject();
                if (objet instanceof MessageChat) {
                    traiter((MessageChat) objet);
                }
            }
        } catch (EOFException | SocketException e) {
            // le client s'est déconnecté normalement
        } catch (IOException | ClassNotFoundException e) {
            Journal.erreur("TCP", (id == null ? "connexion refusée (client sans SSL ?)" : "client " + id)
                    + " : " + e.getMessage());
        } finally {
            serveur.desinscrire(id, this);
            if (id != null) {
                Journal.info("TCP", nom + " (" + id + ") déconnecté");
            }
        }
    }

    private void traiter(MessageChat m) {
        if (m.getType() == MessageChat.Type.CONNEXION) {
            id = m.getDe();
            nom = m.getNomExpediteur();
            serveur.inscrire(id, this);
            Journal.info("TCP", nom + " (" + id + ") connecté au chat");
            return;
        }
        if (id == null || !id.equals(m.getDe())) {
            Journal.erreur("TCP", "message refusé : expéditeur non identifié ou usurpé (" + m.getDe() + ")");
            return;
        }
        if (m.getType() == MessageChat.Type.SONNERIE) {
            Journal.info("TCP", nom + " fait sonner le téléphone de " + m.getA());
        } else {
            Journal.info("TCP", nom + " -> " + m.getA() + " : " + m.getType());
        }
        serveur.router(m, this);
    }

    /** synchronized : plusieurs threads peuvent écrire à ce client en même temps. */
    synchronized void envoyer(MessageChat m) {
        if (sortie == null) {
            return;
        }
        try {
            sortie.writeObject(m);
            sortie.flush();
            sortie.reset();
        } catch (IOException e) {
            Journal.erreur("TCP", "envoi impossible vers " + id + " : " + e.getMessage());
        }
    }

    void fermer() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // rien à faire
        }
    }
}
