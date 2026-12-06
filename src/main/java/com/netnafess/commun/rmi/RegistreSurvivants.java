package com.netnafess.commun.rmi;

import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.TypeAide;
import com.netnafess.commun.modele.Zone;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * Interface distante RMI : la logique métier centrale de Netnafess.
 * Pour le client, appeler registre.rechercher("Amal") ressemble à un appel local,
 * alors que la méthode s'exécute sur le serveur central.
 */
public interface RegistreSurvivants extends Remote {

    /** Enregistre une personne et renvoie sa fiche (avec son identifiant). */
    Civil enregistrer(String nom, int age, Zone zone, String signes) throws RemoteException;

    /** Renvoie la fiche d'une personne, ou null si l'identifiant est inconnu. */
    Civil getCivil(String id) throws RemoteException;

    /** Recherche d'un proche par son nom (insensible aux majuscules et aux accents). */
    List<Civil> rechercher(String nom) throws RemoteException;

    /** Toutes les personnes présentes à Gaza (pour la carte des signaux). */
    List<Civil> listerCivils() throws RemoteException;

    /** Bouton « Je vais bien » : la personne est consciente. */
    void confirmerConscience(String id) throws RemoteException;

    /** Bouton SOS « Je suis coincé(e) ». */
    void signalerSOS(String id) throws RemoteException;

    /** Messages prédéfinis : eau, nourriture, médicaments, abri. */
    void demanderAide(String id, TypeAide type) throws RemoteException;

    /** Un secouriste prend une victime en charge (son identifiant sert ensuite au chat). */
    void prendreEnCharge(String idCivil, String idSecouriste, String nomSecouriste) throws RemoteException;

    /** Fin du sauvetage : la famille est prévenue automatiquement (JMS). */
    void marquerRetrouve(String idCivil, String secouriste) throws RemoteException;

    /** Le centre de coordination a réservé un lit (CORBA) : on l'enregistre et on prévient la famille. */
    void orienterVersHopital(String idCivil, String hopital) throws RemoteException;
}
