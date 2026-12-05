package com.netnafess.commun.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Lit la configuration de Netnafess.
 * Ordre de priorité : option -Dcle=valeur  >  ./netnafess.properties  >  netnafess.properties du classpath.
 * Ainsi, aucune adresse, aucun port et aucun délai n'est écrit en dur dans le code.
 */
public final class Config {

    private static final Properties PROPS = new Properties();

    static {
        // 1) valeurs par défaut (src/main/resources/netnafess.properties)
        try (InputStream in = Config.class.getResourceAsStream("/netnafess.properties")) {
            if (in != null) {
                PROPS.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            System.err.println("Configuration par défaut illisible : " + e.getMessage());
        }
        // 2) surcharge facultative : fichier netnafess.properties dans le dossier de lancement
        File externe = new File("netnafess.properties");
        if (externe.isFile()) {
            try (InputStream in = new FileInputStream(externe)) {
                PROPS.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            } catch (IOException e) {
                System.err.println("Fichier " + externe.getAbsolutePath() + " illisible : " + e.getMessage());
            }
        }
    }

    private Config() {
    }

    public static String texte(String cle) {
        String valeur = System.getProperty(cle, PROPS.getProperty(cle));
        if (valeur == null) {
            throw new IllegalStateException("Clé de configuration manquante : " + cle);
        }
        return valeur.trim();
    }

    public static int entier(String cle) {
        return Integer.parseInt(texte(cle));
    }

    public static boolean booleen(String cle) {
        return Boolean.parseBoolean(texte(cle));
    }

    /** Valeur du type « a,b,c » transformée en liste. */
    public static List<String> liste(String cle) {
        List<String> resultat = new ArrayList<>();
        for (String morceau : texte(cle).split(",")) {
            if (!morceau.trim().isEmpty()) {
                resultat.add(morceau.trim());
            }
        }
        return resultat;
    }
}
