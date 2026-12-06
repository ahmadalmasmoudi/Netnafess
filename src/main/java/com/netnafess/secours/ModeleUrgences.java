package com.netnafess.secours;

import com.netnafess.commun.modele.Zone;
import com.netnafess.commun.ui.Ui;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Tableau des urgences, toujours trié : priorité la plus haute d'abord, puis la plus ancienne.
 * (ActiveMQ respecte les priorités JMS seulement si le broker est configuré pour ; on trie donc
 * aussi côté client pour être sûr que l'urgence la plus grave est en haut.)
 */
public class ModeleUrgences extends AbstractTableModel {

    private static final String[] COLONNES = {"Priorité", "Type", "Nom", "Zone", "Position", "Heure", "Pris en charge par"};

    private final List<DemandeRecue> demandes = new ArrayList<>();

    void ajouter(DemandeRecue d) {
        demandes.add(d);
        demandes.sort(Comparator.comparingInt((DemandeRecue x) -> -x.priorite).thenComparingLong(x -> x.heure));
        fireTableDataChanged();
    }

    DemandeRecue get(int ligne) {
        return demandes.get(ligne);
    }

    void miseAJour() {
        fireTableDataChanged();
    }

    /** Retire toutes les demandes d'une personne (quand elle est retrouvée). */
    void retirer(String idCivil) {
        demandes.removeIf(d -> d.idCivil.equals(idCivil));
        fireTableDataChanged();
    }

    @Override
    public int getRowCount() {
        return demandes.size();
    }

    @Override
    public int getColumnCount() {
        return COLONNES.length;
    }

    @Override
    public String getColumnName(int colonne) {
        return COLONNES[colonne];
    }

    @Override
    public Class<?> getColumnClass(int colonne) {
        return colonne == 0 ? Integer.class : String.class;
    }

    @Override
    public Object getValueAt(int ligne, int colonne) {
        DemandeRecue d = demandes.get(ligne);
        switch (colonne) {
            case 0: return d.priorite;
            case 1: return d.type.getLibelle();
            case 2: return d.nom;
            case 3: return libelleZone(d.zone);
            case 4: return d.position();
            case 5: return Ui.heure(d.heure);
            case 6: return d.priseEnChargePar == null ? "-" : d.priseEnChargePar;
            default: return "";
        }
    }

    private static String libelleZone(String code) {
        try {
            return Zone.valueOf(code).getLibelle();
        } catch (RuntimeException e) {
            return code;
        }
    }
}
