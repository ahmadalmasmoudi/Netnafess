package com.netnafess.serveur.jms;

import com.netnafess.commun.Journal;
import com.netnafess.commun.jms.ConnexionJms;
import com.netnafess.commun.jms.NomsJms;
import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.TypeDemande;

import javax.jms.DeliveryMode;
import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageProducer;
import javax.jms.TextMessage;
import javax.naming.NamingException;

/**
 * Producteur JMS du serveur :
 *  - Queue « demandes.secours »       : chaque demande va à UN SEUL secouriste, avec une priorité ;
 *  - Topic « familles.notifications » : nouvelles des proches (filtrées par idCivil côté famille).
 */
public class PublicateurJms implements Notificateur {

    private final ConnexionJms jms;
    private final MessageProducer versSecours;
    private final MessageProducer versFamilles;

    public PublicateurJms(ConnexionJms jms) throws NamingException, JMSException {
        this.jms = jms;
        versSecours = jms.envoi().createProducer(jms.queue(NomsJms.QUEUE_SECOURS));
        versFamilles = jms.envoi().createProducer(jms.topic(NomsJms.TOPIC_FAMILLES));
    }

    /** synchronized : la session d'envoi est partagée par plusieurs threads du serveur. */
    @Override
    public synchronized void envoyerDemande(Civil civil, TypeDemande type, String details) {
        try {
            TextMessage m = jms.envoi().createTextMessage(type.getLibelle() + " - " + civil.getNom()
                    + " (" + civil.getZone().getLibelle() + ") : " + details);
            remplir(m, civil);
            m.setStringProperty(NomsJms.P_TYPE, type.name());
            m.setStringProperty(NomsJms.P_DETAILS, details);
            // PERSISTENT : la demande survit à un redémarrage du broker ; 0 = n'expire jamais
            versSecours.send(m, DeliveryMode.PERSISTENT, type.getPriorite(), 0);
            Journal.info("JMS", "Queue secours <- " + type.getLibelle() + " (priorité " + type.getPriorite()
                    + ") pour " + civil.getNom());
        } catch (JMSException e) {
            Journal.erreur("JMS", "demande non envoyée : " + e.getMessage());
        }
    }

    @Override
    public synchronized void notifierFamille(Civil civil, String texte) {
        try {
            TextMessage m = jms.envoi().createTextMessage(texte);
            remplir(m, civil);
            m.setStringProperty(NomsJms.P_STATUT, civil.getStatut().name());
            versFamilles.send(m);
            Journal.info("JMS", "Topic familles <- " + texte);
        } catch (JMSException e) {
            Journal.erreur("JMS", "notification famille non envoyée : " + e.getMessage());
        }
    }

    private static void remplir(Message m, Civil civil) throws JMSException {
        m.setStringProperty(NomsJms.P_ID_CIVIL, civil.getId());
        m.setStringProperty(NomsJms.P_NOM, civil.getNom());
        m.setStringProperty(NomsJms.P_ZONE, civil.getZone().name());
        m.setDoubleProperty(NomsJms.P_LATITUDE, civil.getLatitude());
        m.setDoubleProperty(NomsJms.P_LONGITUDE, civil.getLongitude());
    }
}
