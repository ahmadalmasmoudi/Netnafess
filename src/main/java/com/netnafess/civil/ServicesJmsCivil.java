package com.netnafess.civil;

import com.netnafess.commun.jms.ConnexionJms;
import com.netnafess.commun.jms.NomsJms;
import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.Statut;
import com.netnafess.commun.modele.TypeAlerte;
import com.netnafess.commun.modele.TypeDemande;

import javax.jms.DeliveryMode;
import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.MessageProducer;
import javax.jms.Session;
import javax.jms.TextMessage;
import javax.jms.Topic;
import javax.jms.TopicSubscriber;
import javax.naming.NamingException;

/**
 * Tout le JMS du téléphone :
 *  - abonnement DURABLE aux alertes de sa zone : une alerte envoyée pendant que le téléphone
 *    était éteint est reçue dès qu'il se reconnecte ;
 *  - envoi direct du SOS dans la Queue des secours (priorité 9) : même si le serveur central
 *    tombe, l'appel au secours arrive au broker puis aux secouristes ;
 *  - suivi d'un proche : abonnement au Topic des familles avec un sélecteur « idCivil = '...' ».
 */
public class ServicesJmsCivil implements AutoCloseable {

    /** Reçoit une alerte de la zone. */
    public interface RecepteurAlerte {
        void alerte(TypeAlerte type, String texte, long heure);
    }

    /** Reçoit une nouvelle d'un proche suivi. */
    public interface RecepteurNouvelle {
        void nouvelle(String idCivil, Statut statut, String texte);
    }

    private final Civil moi;
    private final ConnexionJms jms;
    private final MessageProducer versSecours;

    public ServicesJmsCivil(Civil moi, RecepteurAlerte recepteur) throws NamingException, JMSException {
        this.moi = moi;
        // clientID unique et STABLE : indispensable pour retrouver l'abonnement durable
        this.jms = new ConnexionJms("civil-" + moi.getId());
        if (moi.getZone().estDansGaza()) {
            Topic alertes = jms.topic(NomsJms.topicAlertes(moi.getZone()));
            TopicSubscriber abonne = jms.reception().createDurableSubscriber(alertes, "alertes-" + moi.getId());
            abonne.setMessageListener(message -> {
                try {
                    TypeAlerte type = TypeAlerte.valueOf(message.getStringProperty(NomsJms.P_TYPE));
                    recepteur.alerte(type, ((TextMessage) message).getText(), message.getJMSTimestamp());
                } catch (JMSException | RuntimeException e) {
                    System.err.println("Alerte illisible : " + e.getMessage());
                }
            });
        }
        versSecours = jms.envoi().createProducer(jms.queue(NomsJms.QUEUE_SECOURS));
    }

    /** SOS « Je suis coincé(e) » : message JMS immédiat, priorité 9, avec la position. */
    public synchronized void envoyerSOS(double latitude, double longitude) throws JMSException {
        TextMessage m = jms.envoi().createTextMessage(TypeDemande.SOS.getLibelle() + " - " + moi.getNom()
                + " (" + moi.getZone().getLibelle() + ")");
        m.setStringProperty(NomsJms.P_TYPE, TypeDemande.SOS.name());
        m.setStringProperty(NomsJms.P_ID_CIVIL, moi.getId());
        m.setStringProperty(NomsJms.P_NOM, moi.getNom());
        m.setStringProperty(NomsJms.P_ZONE, moi.getZone().name());
        m.setDoubleProperty(NomsJms.P_LATITUDE, latitude);
        m.setDoubleProperty(NomsJms.P_LONGITUDE, longitude);
        m.setStringProperty(NomsJms.P_DETAILS, "personne coincée, a appuyé sur SOS ; signes : " + moi.getSignes());
        versSecours.send(m, DeliveryMode.PERSISTENT, TypeDemande.SOS.getPriorite(), 0);
    }

    /** Suivre un proche : seules SES nouvelles arrivent, grâce au sélecteur JMS. */
    public void suivre(String idCivil, RecepteurNouvelle recepteur) throws JMSException, NamingException {
        Session session = jms.nouvelleSession();
        String selecteur = NomsJms.P_ID_CIVIL + " = '" + idCivil.replace("'", "''") + "'";
        MessageConsumer abonne = session.createConsumer(jms.topic(NomsJms.TOPIC_FAMILLES), selecteur);
        abonne.setMessageListener((Message message) -> {
            try {
                Statut statut = Statut.valueOf(message.getStringProperty(NomsJms.P_STATUT));
                recepteur.nouvelle(idCivil, statut, ((TextMessage) message).getText());
            } catch (JMSException | RuntimeException e) {
                System.err.println("Nouvelle illisible : " + e.getMessage());
            }
        });
    }

    @Override
    public void close() {
        jms.close();   // l'abonnement durable reste enregistré dans le broker
    }
}
