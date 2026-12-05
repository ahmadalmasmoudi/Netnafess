package com.netnafess.commun;
import java.text.SimpleDateFormat;
import java.util.Date;
/** Affichage horodaté dans la console : [12:04:31] [UDP] message */
public final class Journal {
    private Journal() {
    }
    public static synchronized void info(String module, String message) {
        System.out.println("[" + heure() + "] [" + module + "] " + message);
    }
    public static synchronized void erreur(String module, String message) {
        System.err.println("[" + heure() + "] [" + module + "] ERREUR : " + message);
    }
    /** SimpleDateFormat n'est pas thread-safe : on en crée un à chaque appel. */
    public static String heure() {
        return new SimpleDateFormat("HH:mm:ss").format(new Date());
    }
}