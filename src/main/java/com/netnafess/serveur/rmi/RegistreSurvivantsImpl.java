package com.netnafess.serveur.rmi;

import com.netnafess.commun.Journal;
import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.Statut;
import com.netnafess.commun.modele.TypeAide;
import com.netnafess.commun.modele.TypeDemande;
import com.netnafess.commun.modele.Zone;
import com.netnafess.commun.rmi.RegistreSurvivants;
import com.netnafess.serveur.jms.Notificateur;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Implémentation du registre des survivants (objet distant RMI).
 * Chaque appel RMI s'exécute dans un thread différent : la map est une ConcurrentHashMap
 * et chaque fiche est modifiée dans un bloc synchronized(civil).
 */
public class RegistreSurvivantsImpl extends UnicastRemoteObject implements RegistreSurvivants {

    private static final long serialVersionUID = 1L;

    private final Map<String, Civil> civils = new ConcurrentHashMap<>();
    private transient volatile Notificateur notificateur = Notificateur.HORS_LIGNE;

    public RegistreSurvivantsImpl() throws RemoteException {
        super();   // exporte l'objet : il peut maintenant recevoir des appels distants
    }

    public void setNotificateur(Notificateur notificateur) {
        this.notificateur = notificateur;
    }

    public Notificateur notificateur() {
        return notificateur;
    }

    // ------------------------------------------------------------------
    //  Méthodes distantes (appelées par les clients via RMI)
    // ------------------------------------------------------------------

    @Override
    public Civil enregistrer(String nom, int age, Zone zone, String signes) {
        if (nom == null || nom.trim().isEmpty()) {
            throw new IllegalArgumentException("Le nom est obligatoire.");
        }
        if (zone == null) {
            throw new IllegalArgumentException("La zone est obligatoire.");
        }
        String id = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Civil civil = new Civil(id, nom.trim(), age, zone, signes);
        if (zone.estDansGaza()) {
            // position simulée autour du centre de la zone (le vrai GPS mettra à jour par UDP)
            ThreadLocalRandom hasard = ThreadLocalRandom.current();
            civil.setPosition(zone.getLatitude() + (hasard.nextDouble() - 0.5) * 0.016,
                    zone.getLongitude() + (hasard.nextDouble() - 0.5) * 0.020);
        }
        civils.put(id, civil);
        Journal.info("RMI", "Enregistrement : " + civil);
        return civil.copie();
    }

    @Override
    public Civil getCivil(String id) {
        Civil civil = civils.get(id);
        return civil == null ? null : civil.copie();
    }

    @Override
    public List<Civil> rechercher(String nom) {
        String cherche = normaliser(nom == null ? "" : nom);
        List<Civil> resultats = new ArrayList<>();
        for (Civil civil : civils.values()) {
            if (normaliser(civil.getNom()).contains(cherche)) {
                resultats.add(civil.copie());
            }
        }
        resultats.sort(Comparator.comparing(Civil::getNom));
        Journal.info("RMI", "Recherche « " + nom + " » : " + resultats.size() + " résultat(s)");
        return resultats;
    }

    @Override
    public List<Civil> listerCivils() {
        List<Civil> liste = new ArrayList<>();
        for (Civil civil : civils.values()) {
            if (civil.getZone().estDansGaza()) {
                liste.add(civil.copie());
            }
        }
        return liste;
    }

    @Override
    public void confirmerConscience(String id) {
        Civil civil = exiger(id);
        Statut avant;
        Civil instantane;
        synchronized (civil) {
            avant = civil.getStatut();
            civil.setVerificationDemandeeA(0);
            civil.setDerniereConfirmation(System.currentTimeMillis());
            if (avant != Statut.RETROUVE) {
                civil.setStatut(Statut.VIVANT);
            }
            instantane = civil.copie();
        }
        Journal.info("RMI", civil.getNom() + " confirme : « Je vais bien »");
        if (avant == Statut.ACTIF_SANS_REPONSE || avant == Statut.SANS_SIGNAL) {
            notificateur.notifierFamille(instantane, civil.getNom() + " a confirmé être en vie.");
        }
    }

    @Override
    public void signalerSOS(String id) {
        Civil civil = exiger(id);
        Civil instantane;
        synchronized (civil) {
            civil.setSos(true);
            instantane = civil.copie();
        }
        Journal.info("RMI", "SOS de " + civil.getNom() + " (personne coincée)");
        notificateur.notifierFamille(instantane, civil.getNom() + " a déclenché un SOS : personne coincée. "
                + "Les secours ont été alertés.");
    }

    @Override
    public void demanderAide(String id, TypeAide type) {
        Civil civil = exiger(id);
        notificateur.envoyerDemande(civil.copie(), TypeDemande.AIDE, type.getLibelle());
    }

    @Override
    public void prendreEnCharge(String idCivil, String idSecouriste, String nomSecouriste) {
        Civil civil = exiger(idCivil);
        Civil instantane;
        synchronized (civil) {
            civil.setSecouriste(nomSecouriste);
            civil.setIdSecouriste(idSecouriste);
            instantane = civil.copie();
        }
        Journal.info("RMI", nomSecouriste + " prend en charge " + civil.getNom());
        notificateur.notifierFamille(instantane, "Le secouriste " + nomSecouriste + " a pris en charge la recherche de "
                + civil.getNom() + ". Vous pouvez lui écrire depuis l'onglet « Mes proches ».");
    }

    @Override
    public void marquerRetrouve(String idCivil, String secouriste) {
        Civil civil = exiger(idCivil);
        Civil instantane;
        synchronized (civil) {
            civil.setStatut(Statut.RETROUVE);
            civil.setSos(false);
            civil.setVerificationDemandeeA(0);
            civil.setSecouriste(secouriste);
            instantane = civil.copie();
        }
        Journal.info("STATUT", civil.getNom() + " -> Retrouvé (par " + secouriste + ")");
        notificateur.notifierFamille(instantane, civil.getNom() + " a été retrouvé(e) par le secouriste "
                + secouriste + ".");
    }

    @Override
    public void orienterVersHopital(String idCivil, String hopital) {
        Civil civil = exiger(idCivil);
        Civil instantane;
        synchronized (civil) {
            civil.setHopital(hopital);
            instantane = civil.copie();
        }
        Journal.info("RMI", civil.getNom() + " orienté(e) vers " + hopital);
        notificateur.notifierFamille(instantane, "Un lit est réservé pour " + civil.getNom() + " à l'hôpital "
                + hopital + ".");
    }

    // ------------------------------------------------------------------
    //  Méthodes internes (utilisées par UDP, JMS et la surveillance)
    // ------------------------------------------------------------------

    /** Appelée par le récepteur UDP à chaque signal « je suis vivant ». */
    public void enregistrerSignal(String id, double latitude, double longitude, int batterie, int intervalle) {
        Civil civil = civils.get(id);
        if (civil == null) {
            return;   // identifiant inconnu (ex. serveur redémarré) : on ignore
        }
        boolean signalRetrouve;
        Civil instantane;
        synchronized (civil) {
            civil.setPosition(latitude, longitude);
            civil.setBatterie(batterie);
            civil.setIntervalleSecondes(intervalle);
            civil.setDernierSignal(System.currentTimeMillis());
            signalRetrouve = civil.getStatut() == Statut.SANS_SIGNAL;
            if (signalRetrouve) {
                civil.setStatut(Statut.VIVANT);
            }
            instantane = civil.copie();
        }
        if (signalRetrouve) {
            Journal.info("STATUT", civil.getNom() + " -> Vivant (le téléphone émet de nouveau)");
            notificateur.notifierFamille(instantane, "Le téléphone de " + civil.getNom() + " émet de nouveau.");
        }
    }

    /** Appelée quand une frappe est signalée dans une zone : démarre le compte à rebours. */
    public int lancerVerification(Zone zone) {
        int nombre = 0;
        long maintenant = System.currentTimeMillis();
        for (Civil civil : civils.values()) {
            if (civil.getZone() == zone) {
                synchronized (civil) {
                    if (civil.getStatut() == Statut.VIVANT) {
                        civil.setVerificationDemandeeA(maintenant);
                        nombre++;
                    }
                }
            }
        }
        return nombre;
    }

    public Collection<Civil> tous() {
        return civils.values();
    }

    private Civil exiger(String id) {
        Civil civil = civils.get(id);
        if (civil == null) {
            throw new IllegalArgumentException("Identifiant inconnu : " + id);
        }
        return civil;
    }

    /** « Ámal » -> « amal » : recherche sans tenir compte des accents ni des majuscules. */
    private static String normaliser(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase().trim();
    }
}
