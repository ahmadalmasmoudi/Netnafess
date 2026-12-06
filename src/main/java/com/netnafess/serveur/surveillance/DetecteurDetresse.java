package com.netnafess.serveur.surveillance;

import com.netnafess.commun.Journal;
import com.netnafess.commun.config.Config;
import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.Statut;
import com.netnafess.commun.modele.TypeDemande;
import com.netnafess.serveur.rmi.RegistreSurvivantsImpl;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Thread planifié qui croise les signaux UDP et les réponses humaines (RMI) :
 *  - vérification expirée + téléphone actif  -> « Téléphone actif, ne répond pas » (priorité 9)
 *  - plus aucun signal depuis le délai prévu -> « Sans signal » (priorité 7)
 * Le délai « sans signal » est plus long quand la batterie est faible (mode économie).
 */
public class DetecteurDetresse {

    private enum Decision { AUCUNE, NE_REPOND_PAS, SANS_SIGNAL }

    private final RegistreSurvivantsImpl registre;
    private final ScheduledExecutorService planificateur = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "surveillance-detresse");
        t.setDaemon(true);
        return t;
    });

    private final long delaiVerification = Config.entier("verification.delai.secondes") * 1000L;
    private final long perteNormale = Config.entier("signal.perdu.normal.secondes") * 1000L;
    private final long perteEconomie = Config.entier("signal.perdu.economie.secondes") * 1000L;
    private final int seuilBatterie = Config.entier("signal.seuil.batterie.economie");

    public DetecteurDetresse(RegistreSurvivantsImpl registre) {
        this.registre = registre;
    }

    public void demarrer() {
        int periode = Config.entier("surveillance.periode.secondes");
        planificateur.scheduleAtFixedRate(this::verifier, periode, periode, TimeUnit.SECONDS);
        Journal.info("SURVEILLANCE", "Détection de détresse active (toutes les " + periode + " s)");
    }

    public void arreter() {
        planificateur.shutdownNow();
    }

    /** Toujours attraper les exceptions : sinon scheduleAtFixedRate arrête la tâche pour toujours. */
    void verifier() {
        try {
            long maintenant = System.currentTimeMillis();
            for (Civil civil : registre.tous()) {
                if (civil.getZone().estDansGaza()) {
                    examiner(civil, maintenant);
                }
            }
        } catch (RuntimeException e) {
            Journal.erreur("SURVEILLANCE", e.toString());
        }
    }

    private void examiner(Civil civil, long maintenant) {
        Decision decision = Decision.AUCUNE;
        long silence;
        Civil instantane;
        // 1) décision ET changement de statut sous le même verrou (pas de « course » avec un clic « Je vais bien »)
        synchronized (civil) {
            Statut actuel = civil.getStatut();
            if (actuel == Statut.RETROUVE) {
                return;
            }
            silence = maintenant - civil.getDernierSignal();
            boolean economie = civil.getBatterie() < seuilBatterie;
            long seuilPerte = economie ? perteEconomie : perteNormale;
            // « actif » = au plus 3 signaux manqués (30 s en mode normal, 3 min en mode économie)
            boolean telephoneActif = silence <= 3L * civil.getIntervalleSecondes() * 1000L;
            boolean verificationExpiree = civil.getVerificationDemandeeA() > 0
                    && maintenant - civil.getVerificationDemandeeA() > delaiVerification;

            if (verificationExpiree) {
                civil.setVerificationDemandeeA(0);
            }
            if (verificationExpiree && telephoneActif && actuel == Statut.VIVANT) {
                civil.setStatut(Statut.ACTIF_SANS_REPONSE);
                decision = Decision.NE_REPOND_PAS;
            } else if (silence > seuilPerte && actuel != Statut.SANS_SIGNAL) {
                civil.setStatut(Statut.SANS_SIGNAL);
                civil.setVerificationDemandeeA(0);
                decision = Decision.SANS_SIGNAL;
            }
            instantane = civil.copie();
        }

        // 2) les envois réseau (JMS) se font HORS du verrou
        if (decision == Decision.NE_REPOND_PAS) {
            Journal.info("STATUT", civil.getNom() + " -> Téléphone actif, ne répond pas");
            registre.notificateur().envoyerDemande(instantane, TypeDemande.SANS_REPONSE,
                    "aucune réponse après la frappe, le téléphone émet toujours : position en direct "
                            + position(instantane));
            registre.notificateur().notifierFamille(instantane, civil.getNom()
                    + " ne répond pas après la frappe. Son téléphone émet toujours : les secours sont prévenus.");
        } else if (decision == Decision.SANS_SIGNAL) {
            Journal.info("STATUT", civil.getNom() + " -> Sans signal (" + silence / 1000 + " s de silence)");
            registre.notificateur().envoyerDemande(instantane, TypeDemande.SANS_SIGNAL,
                    "aucun signal depuis " + silence / 1000 + " s, batterie " + instantane.getBatterie()
                            + " %, dernière position connue " + position(instantane));
            registre.notificateur().notifierFamille(instantane, "Le téléphone de " + civil.getNom()
                    + " n'émet plus. Les secours sont prévenus.");
        }
    }

    private static String position(Civil c) {
        return String.format(java.util.Locale.ROOT, "%.4f, %.4f", c.getLatitude(), c.getLongitude());
    }
}
