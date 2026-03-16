package org.main;

import java.awt.Point;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import jeu.Joueur;
import jeu.Plateau;
import jeu.aetoile.Noeud;

public class MonJoueur extends Joueur {

    private static final int SEUIL_RESSOURCES_BASSES = 30;
    private static final int SEUIL_RESSOURCES_CRITIQUES = 15;

    private Point cibleMemoiree = null;
    private TypeCible typeCibleMemoiree = null;

    private enum TypeCible {
        RESSOURCE,
        PRODUCTION
    }

    public MonJoueur(String sonNom) {
        super(sonNom);
    }

    @Override
    protected void debutDePartie(int nbTours) {
        this.cibleMemoiree = null;
        this.typeCibleMemoiree = null;
    }

    @Override
    public Joueur.Action faitUneAction(Plateau etatDuJeu) {
        Point maPosition = this.donnePosition();

        if (maPosition == null) {
            return Joueur.Action.RIEN;
        }

        TypeCible typeVise = choisirTypeDeCible();

        if (!cibleEncoreValable(etatDuJeu, maPosition, typeVise)) {
            cibleMemoiree = choisirNouvelleCible(etatDuJeu, maPosition, typeVise);

            if (cibleMemoiree == null) {
                TypeCible secours = (typeVise == TypeCible.RESSOURCE)
                        ? TypeCible.PRODUCTION
                        : TypeCible.RESSOURCE;

                cibleMemoiree = choisirNouvelleCible(etatDuJeu, maPosition, secours);

                if (cibleMemoiree != null) {
                    typeCibleMemoiree = secours;
                }
            } else {
                typeCibleMemoiree = typeVise;
            }
        }

        if (cibleMemoiree == null) {
            return mouvementDeSecours(etatDuJeu, maPosition);
        }

        // CORRECTION IMPORTANTE :
        // si on est déjà sur la cible, on ne bouge pas
        if (maPosition.equals(cibleMemoiree)) {
            if (typeCibleMemoiree == TypeCible.RESSOURCE && this.donneRessources() < 100) {
                return Joueur.Action.RIEN;
            }

            cibleMemoiree = null;
            typeCibleMemoiree = null;
        }

        Joueur.Action action = premiereActionVers(etatDuJeu, maPosition, cibleMemoiree);

        if (action != Joueur.Action.RIEN) {
            return action;
        }

        return mouvementDeSecours(etatDuJeu, maPosition);
    }

    private TypeCible choisirTypeDeCible() {
        int ressources = this.donneRessources();

        if (ressources <= SEUIL_RESSOURCES_BASSES) {
            return TypeCible.RESSOURCE;
        }

        return TypeCible.PRODUCTION;
    }

    private boolean cibleEncoreValable(Plateau plateau, Point maPosition, TypeCible typeSouhaite) {
        if (cibleMemoiree == null || typeCibleMemoiree == null) {
            return false;
        }

        if (typeCibleMemoiree != typeSouhaite && this.donneRessources() <= SEUIL_RESSOURCES_CRITIQUES) {
            return false;
        }

        if (!plateau.coordonneeValide(cibleMemoiree.x, cibleMemoiree.y)) {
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
        if (type == TypeCible.RESSOURCE) {
            return choisirMeilleureRessource(plateau, depart);
        }
        return choisirMeilleureProduction(plateau, depart);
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

            int score = 1000 - (distance * 20);

            if (distance == 0) {
                score += 200;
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
            int score = 1000 - (distance * 15);

            if (libre) {
                score += 120;
            }

            if (pasAMoi) {
                score += 60;
            }

            if (distance == 0) {
                score += 250;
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

            int score = 1000 - (chemin.size() * 20);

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

        for (Point voisin : voisins) {
            if (!plateau.coordonneeValide(voisin.x, voisin.y)) {
                continue;
            }

            if (plateau.joueurPeutAllerIci(voisin.x, voisin.y, true, false)) {
                return convertirEnAction(depart, voisin);
            }
        }

        return Joueur.Action.RIEN;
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