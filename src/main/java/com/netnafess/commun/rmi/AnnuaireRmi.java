package com.netnafess.commun.rmi;

import com.netnafess.commun.config.Config;

import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.util.Hashtable;

/**
 * JNDI au-dessus du registre RMI : le serveur PUBLIE le registre des survivants sous un nom,
 * les clients le CHERCHENT par ce nom. Personne n'écrit d'adresse dans le code.
 */
public final class AnnuaireRmi {

    private AnnuaireRmi() {
    }

    /** Contexte JNDI branché sur le registre RMI (rmi://hote:port). */
    public static Context contexte() throws NamingException {
        Hashtable<String, String> env = new Hashtable<>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.rmi.registry.RegistryContextFactory");
        env.put(Context.PROVIDER_URL, "rmi://" + Config.texte("serveur.hote") + ":" + Config.entier("rmi.port"));
        return new InitialContext(env);
    }

    /** lookup JNDI du registre des survivants. */
    public static RegistreSurvivants chercherRegistre() throws NamingException {
        Context ctx = contexte();
        try {
            return (RegistreSurvivants) ctx.lookup(Config.texte("rmi.nom"));
        } finally {
            ctx.close();
        }
    }
}
