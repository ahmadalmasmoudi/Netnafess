package com.netnafess.commun.ui;

import com.netnafess.commun.modele.Civil;
import com.netnafess.commun.modele.Statut;
import com.netnafess.commun.modele.Zone;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Carte schématique de la bande de Gaza : un point par personne, coloré selon son statut.
 * Dessinée à la main avec paintComponent (aucune API externe).
 */
public class CarteSignaux extends JPanel {

    private static final double LAT_MIN = 31.20, LAT_MAX = 31.62;
    private static final double LON_MIN = 34.19, LON_MAX = 34.60;
    private static final double KM_PAR_DEGRE_LAT = 111.0, KM_PAR_DEGRE_LON = 95.0;
    private static final int MARGE = 30;

    /** Contour simplifié de la bande de Gaza (latitude, longitude). */
    private static final double[][] CONTOUR = {
            {31.596, 34.490}, {31.590, 34.560}, {31.220, 34.267}, {31.322, 34.218}
    };

    private volatile List<Civil> civils = Collections.emptyList();

    public CarteSignaux() {
        setBackground(new Color(16, 32, 48));   // la mer
        setPreferredSize(new Dimension(430, 520));
        setToolTipText("");                       // active les infobulles
    }

    /** Peut être appelée depuis n'importe quel thread. */
    public void setCivils(List<Civil> liste) {
        civils = new ArrayList<>(liste);
        repaint();
    }

    private Point2D.Double projeter(double lat, double lon) {
        double largeurKm = (LON_MAX - LON_MIN) * KM_PAR_DEGRE_LON;
        double hauteurKm = (LAT_MAX - LAT_MIN) * KM_PAR_DEGRE_LAT;
        double echelle = Math.min((getWidth() - 2.0 * MARGE) / largeurKm, (getHeight() - 2.0 * MARGE) / hauteurKm);
        double decalageX = (getWidth() - largeurKm * echelle) / 2;
        double decalageY = (getHeight() - hauteurKm * echelle) / 2;
        double x = decalageX + (lon - LON_MIN) * KM_PAR_DEGRE_LON * echelle;
        double y = decalageY + (LAT_MAX - lat) * KM_PAR_DEGRE_LAT * echelle;
        return new Point2D.Double(x, y);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 1) la terre
        Polygon terre = new Polygon();
        for (double[] p : CONTOUR) {
            Point2D.Double pt = projeter(p[0], p[1]);
            terre.addPoint((int) pt.x, (int) pt.y);
        }
        g2.setColor(new Color(58, 52, 44));
        g2.fillPolygon(terre);
        g2.setColor(new Color(150, 140, 120));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawPolygon(terre);

        // 2) les noms des zones, dans la mer à droite de la frontière est (pour ne pas cacher les points)
        g2.setFont(getFont().deriveFont(Font.BOLD, 12f));
        g2.setColor(new Color(170, 185, 200));
        for (Zone z : Zone.zonesDeGaza()) {
            double lonFrontiere = 34.267 + (z.getLatitude() - 31.220) * (0.293 / 0.370);
            Point2D.Double pt = projeter(z.getLatitude(), lonFrontiere);
            g2.drawString(z.getLibelle(), (int) pt.x + 12, (int) pt.y + 4);
        }

        // 3) les personnes
        g2.setFont(getFont().deriveFont(11f));
        for (Civil c : civils) {
            Point2D.Double pt = projeter(c.getLatitude(), c.getLongitude());
            int x = (int) pt.x, y = (int) pt.y;
            if (c.isSos() && c.getStatut() != Statut.RETROUVE) {
                g2.setColor(Ui.ROUGE);
                g2.setStroke(new BasicStroke(2f));
                g2.drawOval(x - 11, y - 11, 22, 22);
            }
            g2.setColor(Ui.couleur(c.getStatut()));
            g2.fillOval(x - 6, y - 6, 12, 12);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1f));
            g2.drawOval(x - 6, y - 6, 12, 12);
            g2.drawString(c.getNom(), x + 9, y - 6);
        }

        // 4) la légende
        int y = getHeight() - 78;
        g2.setFont(getFont().deriveFont(11f));
        for (Statut s : Statut.values()) {
            g2.setColor(Ui.couleur(s));
            g2.fillOval(10, y - 9, 10, 10);
            g2.setColor(Color.WHITE);
            g2.drawOval(10, y - 9, 10, 10);
            g2.drawString(s.getLibelle(), 26, y);
            y += 16;
        }
        g2.setColor(new Color(200, 200, 200));
        g2.drawString("Carte schématique - " + civils.size() + " personne(s)", 10, 18);
        g2.dispose();
    }

    /** Infobulle : survoler un point affiche la fiche de la personne. */
    @Override
    public String getToolTipText(MouseEvent e) {
        for (Civil c : civils) {
            Point2D.Double pt = projeter(c.getLatitude(), c.getLongitude());
            if (pt.distance(e.getX(), e.getY()) < 9) {
                return "<html><b>" + c.getNom() + "</b> (" + c.getAge() + " ans) - " + c.getZone().getLibelle()
                        + "<br>Statut : " + c.getStatut().getLibelle()
                        + "<br>Batterie : " + c.getBatterie() + " %"
                        + "<br>Dernier signal : " + Ui.heure(c.getDernierSignal())
                        + (c.getSecouriste() != null ? "<br>Secouriste : " + c.getSecouriste() : "")
                        + "</html>";
            }
        }
        return null;
    }
}
