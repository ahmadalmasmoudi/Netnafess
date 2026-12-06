package com.netnafess.secours;

import com.netnafess.commun.jms.NomsJms;
import com.netnafess.commun.modele.TypeDemande;

import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.TextMessage;

/** Une demande de secours reçue depuis la Queue JMS. */
public class DemandeRecue {

    final String idCivil;
    final String nom;
    final String zone;
    final TypeDemande type;
    final int priorite;
    final String details;
    final double latitude;
    final double longitude;
    final long heure;
    String priseEnChargePar;

    private DemandeRecue(Message m) throws JMSException {
        idCivil = m.getStringProperty(NomsJms.P_ID_CIVIL);
        nom = m.getStringProperty(NomsJms.P_NOM);
        zone = m.getStringProperty(NomsJms.P_ZONE);
        type = TypeDemande.valueOf(m.getStringProperty(NomsJms.P_TYPE));
        priorite = m.getJMSPriority();          // priorité posée par l'expéditeur (0 à 9)
        details = m instanceof TextMessage ? ((TextMessage) m).getText() : "";
        latitude = m.getDoubleProperty(NomsJms.P_LATITUDE);
        longitude = m.getDoubleProperty(NomsJms.P_LONGITUDE);
        heure = m.getJMSTimestamp();
    }

    static DemandeRecue depuis(Message m) throws JMSException {
        return new DemandeRecue(m);
    }

    String position() {
        return String.format(java.util.Locale.ROOT, "%.4f, %.4f", latitude, longitude);
    }
}
