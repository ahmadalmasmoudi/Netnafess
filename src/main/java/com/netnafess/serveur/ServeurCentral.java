package com.netnafess.serveur;

import com.netnafess.commun.Journal;
import com.netnafess.commun.config.Config;
import com.netnafess.commun.jms.ConnexionJms;
import com.netnafess.commun.rmi.AnnuaireRmi;
import com.netnafess.serveur.jms.EcouteurFrappes;
import com.netnafess.serveur.jms.PublicateurJms;
import com.netnafess.serveur.rmi.RegistreSurvivantsImpl;
import com.netnafess.serveur.surveillance.DetecteurDetresse;
import com.netnafess.serveur.tcp.ServeurChat;
import com.netnafess.serveur.udp.RecepteurSignaux;

import javax.jms.JMSException;
import javax.naming.Context;
import javax.naming.NamingException;
import java.rmi.registry.LocateRegistry;

/**
 * Point d'entrée du serveur central Netnafess.
 * Ordre de lancement : ActiveMQ  ->  ServeurCentral  ->  clients.
 */
public class ServeurCentral {

    public static void main(String[] args) {
        Journal.info("SERVEUR", "=== Démarrage du serveur central Netnafess ===");
        // Adresse que RMI écrit dans ses stubs (évite les soucis de cartes réseau multiples sous Windows)
        System.setProperty("java.rmi.server.hostname", Config.texte("serveur.hote"));
        try {
            // 1) RMI : création du registre puis publication via JNDI
            RegistreSurvivantsImpl registre = new RegistreSurvivantsImpl();
            LocateRegistry.createRegistry(Config.entier("rmi.port"));
            Context annuaire = AnnuaireRmi.contexte();
            annuaire.rebind(Config.texte("rmi.nom"), registre);
            annuaire.close();
            Journal.info("RMI", "Registre publié dans l'annuaire JNDI sous le nom « " + Config.texte("rmi.nom")
                    + " » (port " + Config.entier("rmi.port") + ")");

            // 2) JMS : ressources trouvées par JNDI (jndi.properties). Mode dégradé si ActiveMQ est absent.
            ConnexionJms jms = null;
            try {
                jms = new ConnexionJms(null);
                registre.setNotificateur(new PublicateurJms(jms));
                new EcouteurFrappes(jms, registre);
                Journal.info("JMS", "Connecté au broker ActiveMQ");
            } catch (NamingException | JMSException e) {
                Journal.erreur("JMS", "ActiveMQ injoignable (" + e.getMessage() + ").");
                Journal.erreur("JMS", "Le serveur continue SANS alertes ni demandes de secours : "
                        + "démarrez ActiveMQ puis relancez le serveur.");
            }

            // 3) UDP : réception des signaux « je suis vivant »
            RecepteurSignaux udp = new RecepteurSignaux(Config.entier("udp.port"), registre);
            new Thread(udp, "recepteur-udp").start();

            // 4) Surveillance : vérification de conscience et perte de signal
            DetecteurDetresse surveillance = new DetecteurDetresse(registre);
            surveillance.demarrer();

            // 5) TCP (+ SSL) : chat famille <-> secouriste et commande « faire sonner »
            ServeurChat chat = new ServeurChat(Config.entier("tcp.port"));
            new Thread(chat, "serveur-chat").start();

            // Fermeture propre quand on arrête le serveur
            final ConnexionJms jmsAFermer = jms;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                Journal.info("SERVEUR", "Arrêt du serveur...");
                udp.arreter();
                surveillance.arreter();
                chat.arreter();
                if (jmsAFermer != null) {
                    jmsAFermer.close();
                }
            }));
            Journal.info("SERVEUR", "Serveur prêt. Vous pouvez lancer les clients.");
        } catch (Exception e) {
            Journal.erreur("SERVEUR", "Démarrage impossible : " + e);
            Journal.erreur("SERVEUR", "Vérifiez qu'aucun autre serveur Netnafess n'est déjà lancé (ports 1099, 9876, 5000).");
            e.printStackTrace();
            System.exit(1);
        }
    }
}
