package com.netnafess.serveur.jms;

import com.netnafess.commun.Journal;
import com.netnafess.commun.jms.ConnexionJms;
import com.netnafess.commun.jms.NomsJms;
import com.netnafess.commun.modele.TypeAlerte;
import com.netnafess.commun.modele.Zone;
import com.netnafess.serveur.rmi.RegistreSurvivantsImpl;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageConsumer;
import javax.jms.MessageListener;
import javax.naming.NamingException;

/**
 * Le serveur est lui aussi ABONNÉ aux Topics d'alertes, mais avec un sélecteur
 * « type = 'FRAPPE' » : il ne reçoit que les frappes. Le même message publié une seule fois
 * par le coordinateur déclenche donc deux réactions indépendantes :
 *   - chez les civils : affichage de l'alerte et de la question « Êtes-vous en sécurité ? » ;
 *   - au serveur      : démarrage du compte à rebours de la vérification de conscience.
 */
public class EcouteurFrappes implements MessageListener {

    private final RegistreSurvivantsImpl registre;

    public EcouteurFrappes(ConnexionJms jms, RegistreSurvivantsImpl registre) throws NamingException, JMSException {
        this.registre = registre;
        String selecteur = NomsJms.P_TYPE + " = '" + TypeAlerte.FRAPPE.name() + "'";
        for (Zone zone : Zone.zonesDeGaza()) {
            MessageConsumer abonne = jms.reception().createConsumer(jms.topic(NomsJms.topicAlertes(zone)), selecteur);
            abonne.setMessageListener(this);
        }
    }

    @Override
    public void onMessage(Message message) {
        try {
            Zone zone = Zone.valueOf(message.getStringProperty(NomsJms.P_ZONE));
            int nombre = registre.lancerVerification(zone);
            Journal.info("JMS", "Frappe signalée à " + zone.getLibelle() + " : vérification de conscience lancée pour "
                    + nombre + " personne(s)");
        } catch (JMSException | RuntimeException e) {
            Journal.erreur("JMS", "alerte de frappe illisible : " + e.getMessage());
        }
    }
}
