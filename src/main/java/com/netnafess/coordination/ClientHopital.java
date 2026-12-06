package com.netnafess.coordination;

import com.netnafess.commun.config.Config;
import com.netnafess.corba.hopital.EtatHopital;
import com.netnafess.corba.hopital.ServiceHopital;
import com.netnafess.corba.hopital.ServiceHopitalHelper;
import org.omg.CORBA.ORB;
import org.omg.CosNaming.NamingContextExt;
import org.omg.CosNaming.NamingContextExtHelper;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client CORBA des hôpitaux. Les serveurs sont écrits en PYTHON (omniORBpy) :
 * grâce à l'IDL commun et au protocole IIOP, Java les appelle comme des objets Java.
 * 1) on cherche l'hôpital par son nom dans le service de nommage CORBA (orbd, port 1050) ;
 * 2) en secours, on lit sa référence (IOR) dans python-hopital/ior/<nom>.ior.
 */
public class ClientHopital {

    private final ORB orb;
    private final Map<String, ServiceHopital> references = new ConcurrentHashMap<>();

    public ClientHopital() {
        Properties proprietes = new Properties();
        proprietes.put("org.omg.CORBA.ORBInitialHost", Config.texte("corba.naming.hote"));
        proprietes.put("org.omg.CORBA.ORBInitialPort", Config.texte("corba.naming.port"));
        orb = ORB.init(new String[0], proprietes);
    }

    public List<String> nomsHopitaux() {
        return Config.liste("corba.hopitaux");
    }

    public EtatHopital etat(String nom) {
        try {
            return trouver(nom).getEtat();          // appel distant Java -> Python
        } catch (org.omg.CORBA.SystemException e) {
            references.remove(nom);
            throw new IllegalStateException("Hôpital « " + nom + " » injoignable : " + e, e);
        }
    }

    public boolean reserverLit(String nom, String idBlesse) {
        try {
            return trouver(nom).reserverLit(idBlesse);
        } catch (org.omg.CORBA.SystemException e) {
            references.remove(nom);
            throw new IllegalStateException("Hôpital « " + nom + " » injoignable : " + e, e);
        }
    }

    private ServiceHopital trouver(String nom) {
        ServiceHopital hopital = references.get(nom);
        if (hopital != null) {
            return hopital;
        }
        try {
            org.omg.CORBA.Object objet = orb.resolve_initial_references("NameService");
            NamingContextExt annuaire = NamingContextExtHelper.narrow(objet);
            hopital = ServiceHopitalHelper.narrow(annuaire.resolve_str(nom));
        } catch (Exception e) {
            hopital = depuisFichierIor(nom, e);
        }
        references.put(nom, hopital);
        return hopital;
    }

    private ServiceHopital depuisFichierIor(String nom, Exception cause) {
        File fichier = new File(Config.texte("corba.ior.dossier"), nom + ".ior");
        if (!fichier.isFile()) {
            throw new IllegalStateException("Hôpital « " + nom + " » introuvable dans le service de nommage CORBA ("
                    + cause + ") ni dans " + fichier.getPath() + ". Le serveur Python est-il démarré ?", cause);
        }
        try {
            String ior = new String(Files.readAllBytes(fichier.toPath()), StandardCharsets.US_ASCII).trim();
            return ServiceHopitalHelper.narrow(orb.string_to_object(ior));
        } catch (IOException e) {
            throw new IllegalStateException("Fichier IOR illisible : " + fichier.getPath(), e);
        }
    }

    public void fermer() {
        orb.destroy();
    }
}
