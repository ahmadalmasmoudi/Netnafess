package com.netnafess.commun.jms;

import com.netnafess.commun.Journal;

import javax.jms.Connection;
import javax.jms.ConnectionFactory;
import javax.jms.JMSException;
import javax.jms.Queue;
import javax.jms.Session;
import javax.jms.Topic;
import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;

/**
 * Connexion JMS obtenue entièrement par JNDI (fichier jndi.properties).
 * Deux sessions séparées : une session JMS ne doit être utilisée que par un seul thread,
 * or on envoie depuis l'interface (thread Swing) et on reçoit dans le thread JMS.
 */
public class ConnexionJms implements AutoCloseable {

    private final Context annuaire;
    private final Connection connexion;
    private final Session sessionEnvoi;
    private final Session sessionReception;

    /**
     * @param clientId identifiant unique de la connexion ; obligatoire pour un abonnement
     *                 durable (sinon null).
     */
    public ConnexionJms(String clientId) throws NamingException, JMSException {
        annuaire = new InitialContext();   // lit jndi.properties
        Connection c = null;
        try {
            ConnectionFactory fabrique = (ConnectionFactory) annuaire.lookup(NomsJms.FABRIQUE);
            c = fabrique.createConnection();
            if (clientId != null) {
                c.setClientID(clientId);
            }
            c.setExceptionListener(e -> Journal.erreur("JMS", "connexion au broker perdue : " + e.getMessage()));
            sessionEnvoi = c.createSession(false, Session.AUTO_ACKNOWLEDGE);
            sessionReception = c.createSession(false, Session.AUTO_ACKNOWLEDGE);
            c.start();
            connexion = c;
        } catch (JMSException | NamingException | RuntimeException e) {
            fermerSansErreur(c);
            annuaire.close();
            throw e;
        }
    }

    /** lookup JNDI d'un Topic, ex. "alertes.RAFAH". */
    public Topic topic(String nomJndi) throws NamingException {
        return (Topic) annuaire.lookup(nomJndi);
    }

    /** lookup JNDI d'une Queue, ex. "demandes.secours". */
    public Queue queue(String nomJndi) throws NamingException {
        return (Queue) annuaire.lookup(nomJndi);
    }

    public Session envoi() {
        return sessionEnvoi;
    }

    public Session reception() {
        return sessionReception;
    }

    /** Session supplémentaire, pour un abonné créé plus tard depuis un autre thread. */
    public Session nouvelleSession() throws JMSException {
        return connexion.createSession(false, Session.AUTO_ACKNOWLEDGE);
    }

    @Override
    public void close() {
        fermerSansErreur(connexion);
        try {
            annuaire.close();
        } catch (NamingException ignored) {
            // rien à faire à la fermeture
        }
    }

    private static void fermerSansErreur(Connection c) {
        if (c != null) {
            try {
                c.close();
            } catch (JMSException ignored) {
                // rien à faire à la fermeture
            }
        }
    }
}
