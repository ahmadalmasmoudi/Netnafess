package com.netnafess.serveur.jms;
import com.netnafess.commun.Journal;
import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.TypeDemande;
/**
 * Ce dont le serveur a besoin pour prévenir les secours et les familles.
 * Deux implémentations : PublicateurJms (normal) et HORS_LIGNE (broker absent).
 * Grâce à cette interface, le registre RMI ne dépend pas directement de JMS.
 */
public interface Notificateur {
    /** Envoie une demande dans la Queue des secours. */
    void envoyerDemande(Civil civil, TypeDemande type, String details);
    /** Publie une nouvelle sur le Topic des familles. */
    void notifierFamille(Civil civil, String texte);
    /** Utilisé quand ActiveMQ n'est pas démarré : le serveur continue de fonctionner. */
    Notificateur HORS_LIGNE = new Notificateur() {
        @Override
        public void envoyerDemande(Civil civil, TypeDemande type, String details) {
            Journal.erreur("JMS", "broker absent : demande NON transmise (" + type.getLibelle() + ", " + civil +
                    ")");
        }
        @Override
        public void notifierFamille(Civil civil, String texte) {
            Journal.erreur("JMS", "broker absent : famille NON prévenue (" + texte + ")");
        }
    };
}