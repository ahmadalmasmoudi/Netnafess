package com.netnafess.commun.tcp;

import com.netnafess.commun.config.Config;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

/**
 * Crée les sockets TCP du chat, en clair ou chiffrées par SSL/TLS selon tcp.ssl.actif.
 * Un SSLSocket EST un Socket : le reste du code du chat ne change pas.
 *  - serveur : keystore  (sa « carte d'identité » : certificat + clé privée)
 *  - client  : truststore (la liste des serveurs auxquels il fait confiance)
 */
public final class FabriqueSockets {

    private FabriqueSockets() {
    }

    public static boolean sslActif() {
        return Config.booleen("tcp.ssl.actif");
    }

    public static ServerSocket creerServerSocket(int port) throws IOException, GeneralSecurityException {
        if (!sslActif()) {
            return new ServerSocket(port);
        }
        char[] motDePasse = Config.texte("ssl.motdepasse").toCharArray();
        KeyStore keystore = charger(Config.texte("ssl.keystore"), motDePasse);
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keystore, motDePasse);
        SSLContext contexte = SSLContext.getInstance("TLS");
        contexte.init(kmf.getKeyManagers(), null, null);
        return contexte.getServerSocketFactory().createServerSocket(port);
    }

    public static Socket creerSocket(String hote, int port) throws IOException, GeneralSecurityException {
        if (!sslActif()) {
            return new Socket(hote, port);
        }
        char[] motDePasse = Config.texte("ssl.motdepasse").toCharArray();
        KeyStore truststore = charger(Config.texte("ssl.truststore"), motDePasse);
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(truststore);
        SSLContext contexte = SSLContext.getInstance("TLS");
        contexte.init(null, tmf.getTrustManagers(), null);
        SSLSocket socket = (SSLSocket) contexte.getSocketFactory().createSocket(hote, port);
        socket.startHandshake();   // vérifie le certificat du serveur dès maintenant
        return socket;
    }

    private static KeyStore charger(String chemin, char[] motDePasse) throws IOException, GeneralSecurityException {
        File fichier = new File(chemin);
        if (!fichier.isFile()) {
            throw new IOException("Fichier " + fichier.getAbsolutePath() + " introuvable. "
                    + "Lancez d'abord scripts\\generer-certificats.bat (ou mettez tcp.ssl.actif=false).");
        }
        KeyStore ks = KeyStore.getInstance("JKS");
        try (InputStream in = new FileInputStream(fichier)) {
            ks.load(in, motDePasse);
        }
        return ks;
    }
}
