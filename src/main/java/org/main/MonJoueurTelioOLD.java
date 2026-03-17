package org.main;

import java.awt.Point;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import jeu.Joueur;
import jeu.Plateau;
import jeu.aetoile.Noeud;

public class MonJoueurTelioOLD extends Joueur {

    private static final int ENERGIE_BASSE = 35;
    private static final int ENERGIE_CRITIQUE = 18;
    private static final int ENERGIE_MAX = 100;

    private Point cibleMemoiree;
    private TypeCible typeCibleMemoiree;

    private enum TypeCible {
        RESSOURCE,
        PRODUCTION
    }

    public MonJoueurTelioOLD(String sonNom) {
        super(sonNom);
    }

    @Override
    protected void debutDePartie(int nbTours) {
        cibleMemoiree = null;
        typeCibleMemoiree = null;
    }

    @Override
    public Joueur.Action faitUneAction(Plateau plateau) {
        Point maPosition = this.donnePosition();
        if (maPosition == null) {
            return Joueur.Action.RIEN;
        }

        int energie = this.donneRessources();
        TypeCible typeVise = choisirTypeDeCible(energie);

        if (!cibleEncoreValable(plateau, maPosition, typeVise, energie)) {
            memoriserNouvelleCible(plateau, maPosition, typeVise);
        }

        if (cibleMemoiree == null) {
            return mouvementDeSecours(plateau, maPosition);
        }

        if (maPosition.equals(cibleMemoiree)) {
            if (typeCibleMemoiree == TypeCible.RESSOURCE && energie < ENERGIE_MAX) {
                return Joueur.Action.RIEN;
            }

            cibleMemoiree = null;
            typeCibleMemoiree = null;

            memoriserNouvelleCible(plateau, maPosition, choisirTypeDeCible(this.donneRessources()));

            if (cibleMemoiree == null || maPosition.equals(cibleMemoiree)) {
                return Joueur.Action.RIEN;
            }
        }

        Joueur.Action action = premiereActionVers(plateau, maPosition, cibleMemoiree);
        if (action != Joueur.Action.RIEN) {
            return action;
        }

        return mouvementDeSecours(plateau, maPosition);
    }

    private TypeCible choisirTypeDeCible(int energie) {
        return energie <= ENERGIE_BASSE ? TypeCible.RESSOURCE : TypeCible.PRODUCTION;
    }

    private void memoriserNouvelleCible(Plateau plateau, Point depart, TypeCible typeVise) {
        Point cible = choisirNouvelleCible(plateau, depart, typeVise);

        if (cible != null) {
            cibleMemoiree = cible;
            typeCibleMemoiree = typeVise;
            return;
        }

        TypeCible secours = (typeVise == TypeCible.RESSOURCE)
                ? TypeCible.PRODUCTION
                : TypeCible.RESSOURCE;

        cible = choisirNouvelleCible(plateau, depart, secours);
        cibleMemoiree = cible;
        typeCibleMemoiree = (cible == null) ? null : secours;
    }

    private boolean cibleEncoreValable(Plateau plateau, Point maPosition, TypeCible typeSouhaite, int energie) {
        if (cibleMemoiree == null || typeCibleMemoiree == null) {
            return false;
        }

        if (!plateau.coordonneeValide(cibleMemoiree.x, cibleMemoiree.y)) {
            return false;
        }

        if (typeCibleMemoiree != typeSouhaite && energie <= ENERGIE_CRITIQUE) {
            return false;
        }

        ArrayList<Noeud> chemin = plateau.donneCheminEntre(maPosition, cibleMemoiree);
        if (chemin == null) {
            return false;
        }

        int contenu = plateau.donneContenuCelluleSansJoueur(cibleMemoiree.x, cibleMemoiree.y);

        if (typeCibleMemoiree == TypeCible.RESSOURCE) {
            return Plateau.contientUneUniteDeRessourcage(contenu);
        }

        return Plateau.contientUneUniteDeProductionLibre(contenu)
                || Plateau.contientUneUniteDeProductionQuiNeLuiAppartientPas(this, contenu);
    }

    private Point choisirNouvelleCible(Plateau plateau, Point depart, TypeCible type) {
        return type == TypeCible.RESSOURCE
                ? choisirMeilleureRessource(plateau, depart)
                : choisirMeilleureProduction(plateau, depart);
    }

    private Point choisirMeilleureRessource(Plateau plateau, Point depart) {
        HashMap<Integer, ArrayList<Point>> resultat =
                plateau.cherche(depart, plateau.donneTaille(), Plateau.CHERCHE_RESSOURCE);

        List<Point> ressources = resultat.get(Plateau.CHERCHE_RESSOURCE);
        if (ressources == null || ressources.isEmpty()) {
            return null;
        }

        Point meilleure = null;
        int meilleurScore = Integer.MIN_VALUE;

        for (Point p : ressources) {
            ArrayList<Noeud> chemin = plateau.donneCheminEntre(depart, p);
            if (chemin == null) {
                continue;
            }

            int distance = chemin.size();
            int score = 1200 - distance * 25;

            if (distance == 0) {
                score += 300;
            }

            if (score > meilleurScore) {
                meilleurScore = score;
                meilleure = p;
            }
        }

        return meilleure;
    }

    private Point choisirMeilleureProduction(Plateau plateau, Point depart) {
        HashMap<Integer, ArrayList<Point>> resultat =
                plateau.cherche(depart, plateau.donneTaille(), Plateau.CHERCHE_PRODUCTION);

        List<Point> productions = resultat.get(Plateau.CHERCHE_PRODUCTION);
        if (productions == null || productions.isEmpty()) {
            return null;
        }

        Point meilleure = null;
        int meilleurScore = Integer.MIN_VALUE;

        for (Point p : productions) {
            int contenu = plateau.donneContenuCelluleSansJoueur(p.x, p.y);

            boolean libre = Plateau.contientUneUniteDeProductionLibre(contenu);
            boolean pasAMoi = Plateau.contientUneUniteDeProductionQuiNeLuiAppartientPas(this, contenu);

            if (!libre && !pasAMoi) {
                continue;
            }

            ArrayList<Noeud> chemin = plateau.donneCheminEntre(depart, p);
            if (chemin == null) {
                continue;
            }

            int distance = chemin.size();
            int score = 1500 - distance * 18;

            if (libre) {
                score += 220;
            }

            if (pasAMoi) {
                score += 100;
            }

            if (distance == 0) {
                score += 300;
            }

            if (distance > 12) {
                score -= 120;
            }

            if (distance > 18) {
                score -= 200;
            }

            if (score > meilleurScore) {
                meilleurScore = score;
                meilleure = p;
            }
        }

        return meilleure;
    }

    private Joueur.Action premiereActionVers(Plateau plateau, Point depart, Point cible) {
        ArrayList<Noeud> chemin = plateau.donneCheminEntre(depart, cible);

        if (chemin == null || chemin.isEmpty()) {
            return Joueur.Action.RIEN;
        }

        Noeud prochain = chemin.get(0);
        Point suivant = new Point(prochain.getX(), prochain.getY());

        if (plateau.joueurPeutAllerIci(suivant.x, suivant.y, true, false)) {
            return convertirEnAction(depart, suivant);
        }

        return meilleureActionAlternative(plateau, depart, cible);
    }

    private Joueur.Action meilleureActionAlternative(Plateau plateau, Point depart, Point cible) {
        List<Point> voisins = List.of(
                new Point(depart.x - 1, depart.y),
                new Point(depart.x + 1, depart.y),
                new Point(depart.x, depart.y - 1),
                new Point(depart.x, depart.y + 1)
        );

        Point meilleurVoisin = null;
        int meilleurScore = Integer.MIN_VALUE;

        for (Point voisin : voisins) {
            if (!plateau.coordonneeValide(voisin.x, voisin.y)) {
                continue;
            }

            if (!plateau.joueurPeutAllerIci(voisin.x, voisin.y, true, false)) {
                continue;
            }

            ArrayList<Noeud> chemin = plateau.donneCheminEntre(voisin, cible);
            if (chemin == null) {
                continue;
            }

            int score = 1000 - chemin.size() * 20 + evaluerCase(voisin, plateau);

            if (score > meilleurScore) {
                meilleurScore = score;
                meilleurVoisin = voisin;
            }
        }

        if (meilleurVoisin == null) {
            return Joueur.Action.RIEN;
        }

        return convertirEnAction(depart, meilleurVoisin);
    }

    private Joueur.Action mouvementDeSecours(Plateau plateau, Point depart) {
        List<Point> voisins = List.of(
                new Point(depart.x - 1, depart.y),
                new Point(depart.x + 1, depart.y),
                new Point(depart.x, depart.y - 1),
                new Point(depart.x, depart.y + 1)
        );

        Point meilleurVoisin = null;
        int meilleurScore = Integer.MIN_VALUE;

        for (Point voisin : voisins) {
            if (!plateau.coordonneeValide(voisin.x, voisin.y)) {
                continue;
            }

            if (!plateau.joueurPeutAllerIci(voisin.x, voisin.y, true, false)) {
                continue;
            }

            int score = evaluerCase(voisin, plateau);

            if (score > meilleurScore) {
                meilleurScore = score;
                meilleurVoisin = voisin;
            }
        }

        if (meilleurVoisin == null) {
            return Joueur.Action.RIEN;
        }

        return convertirEnAction(depart, meilleurVoisin);
    }

    private int evaluerCase(Point p, Plateau plateau) {
        int score = 0;
        int contenu = plateau.donneContenuCelluleSansJoueur(p.x, p.y);

        if (Plateau.contientUneUniteDeRessourcage(contenu)) {
            score += 80;
        }

        if (Plateau.contientUneUniteDeProductionLibre(contenu)) {
            score += 120;
        }

        if (Plateau.contientUneUniteDeProductionQuiNeLuiAppartientPas(this, contenu)) {
            score += 60;
        }

        return score;
    }

    private Joueur.Action convertirEnAction(Point depart, Point arrivee) {
        int dx = arrivee.x - depart.x;
        int dy = arrivee.y - depart.y;

        if (dx == -1 && dy == 0) return Joueur.Action.GAUCHE;
        if (dx == 1 && dy == 0) return Joueur.Action.DROITE;
        if (dx == 0 && dy == -1) return Joueur.Action.HAUT;
        if (dx == 0 && dy == 1) return Joueur.Action.BAS;

        return Joueur.Action.RIEN;
    }
}