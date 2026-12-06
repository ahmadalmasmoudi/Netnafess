package com.netnafess.commun.ui;

import com.netnafess.commun.modele.Statut;

import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.Color;
import java.awt.Component;

/** Colore la cellule « Statut » d'un tableau avec la couleur du statut. */
public class RenduStatut extends DefaultTableCellRenderer {

    @Override
    public Component getTableCellRendererComponent(JTable table, Object valeur, boolean selection,
                                                   boolean focus, int ligne, int colonne) {
        Component c = super.getTableCellRendererComponent(table, valeur, selection, focus, ligne, colonne);
        if (valeur instanceof Statut && !selection) {
            c.setBackground(Ui.couleur((Statut) valeur));
            c.setForeground(Color.WHITE);
        } else if (!selection) {
            c.setBackground(table.getBackground());
            c.setForeground(table.getForeground());
        }
        return c;
    }
}
