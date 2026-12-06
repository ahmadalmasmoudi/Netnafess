package com.netnafess.commun.jms;

import com.netnafess.commun.modele.Zone;

/** Noms JNDI des ressources JMS (voir jndi.properties) et noms des propriétés des messages. */
public final class NomsJms {

    private NomsJms() {
    }

    // --- Noms JNDI ---------------------------------------------------
    public static final String FABRIQUE = "ConnectionFactory";
    public static final String QUEUE_SECOURS = "demandes.secours";
    public static final String TOPIC_FAMILLES = "familles.notifications";

    public static String topicAlertes(Zone zone) {
        return "alertes." + zone.name();
    }

    // --- Propriétés posées sur les messages --------------------------
    // (elles permettent aussi de filtrer avec un sélecteur, ex. "type = 'FRAPPE'")
    public static final String P_TYPE = "type";
    public static final String P_ZONE = "zone";
    public static final String P_ID_CIVIL = "idCivil";
    public static final String P_NOM = "nom";
    public static final String P_LATITUDE = "latitude";
    public static final String P_LONGITUDE = "longitude";
    public static final String P_STATUT = "statut";
    public static final String P_DETAILS = "details";
}
