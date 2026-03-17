package org.main;

import jeu.Joueur;
import jeu.Plateau;
import jeu.aetoile.Noeud;

import java.awt.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;

public class Utility {

    private static final int RAYON_MAX = 45;

    public Joueur.Action cheminVersAction(Point pos, ArrayList<Noeud> chemin){

        if(chemin == null || chemin.isEmpty()) return Joueur.Action.RIEN;

        Noeud prochain = null;
        for(Noeud n : chemin){
            if(n.getX() != pos.x || n.getY() != pos.y){
                prochain = n;
                break;
            }
        }

        if(prochain == null) return Joueur.Action.RIEN;

        int dx = prochain.getX() - pos.x;
        int dy = prochain.getY() - pos.y;

        if(dx < 0) return Joueur.Action.GAUCHE;
        if(dx > 0) return Joueur.Action.DROITE;
        if(dy < 0) return Joueur.Action.HAUT;
        if(dy > 0) return Joueur.Action.BAS;

        return Joueur.Action.RIEN;
    }

    public Joueur.Action allerVersOliveraie(Point pos, Plateau etatDuJeu, Joueur joueur){

        ArrayList<Joueur> autresJoueurs = donneAutresJoueurs(etatDuJeu, joueur);

        ArrayList<Noeud> joueursObstacles = new ArrayList<>();

        for(Joueur j : autresJoueurs){
            joueursObstacles.add(new Noeud(j.donnePosition().x,j.donnePosition().y));
        }



        ArrayList<Point> oliveraies = donneOliveraies(pos,etatDuJeu);

        if(oliveraies.isEmpty()) return Joueur.Action.RIEN;

        Point cible = null;
        int longueurMin = Integer.MAX_VALUE;

        for(Point p : oliveraies){
            ArrayList<Noeud> chemin = etatDuJeu.donneCheminEntre(pos,p);

            if(chemin != null && chemin.size() < longueurMin){
                longueurMin = chemin.size();
                cible = p;
            }

        }

        if(cible == null) return Joueur.Action.RIEN;

        return cheminVersAction(pos, etatDuJeu.donneCheminEntre(pos,cible));

    }

    public ArrayList<Joueur> donneAutresJoueurs(Plateau etatDuJeu, Joueur joueur){
        //Récupérer les joueurs :
        Joueur[] joueursList = etatDuJeu.donneJoueurs();
        ArrayList<Joueur> joueursArrayList = new ArrayList<>();

        joueursArrayList.addAll(Arrays.asList(joueursList));

        System.out.println("#######JOUEURS#######");
        joueursArrayList.removeIf(j -> j.donneNom().equals(joueur.donneNom()));
        for(Joueur j : joueursArrayList){
            System.out.println(j.donneNom());
        }
        System.out.println("#####################");

        return joueursArrayList;
    }

    public ArrayList<Point> donneOliveraies(Point pos, Plateau etatDuJeu){

        HashMap<Integer,ArrayList<Point>> scan = etatDuJeu.cherche(pos,RAYON_MAX,Plateau.CHERCHE_RESSOURCE);

        ArrayList<Point> oliveraies = scan.get(Plateau.CHERCHE_RESSOURCE);

        return (oliveraies != null) ? oliveraies : new ArrayList<>();

    }

    public ArrayList<Point> donneMoulins(Point maPos, Plateau etatDuJeu) {
        HashMap<Integer, ArrayList<Point>> scan =
                etatDuJeu.cherche(maPos, RAYON_MAX, Plateau.CHERCHE_PRODUCTION);
        ArrayList<Point> moulins = scan.get(Plateau.CHERCHE_PRODUCTION);
        return (moulins != null) ? moulins : new ArrayList<>();
    }

    public Point trouverOliverateProche(Point pos, Plateau etatDuJeu,int rayonMax){
        Point plusProche = null;
        double distanceMin = Double.MAX_VALUE;

        for(Point p : donneOliveraies(pos,etatDuJeu)){
            double distance = pos.distance(p);
            if(distance <= rayonMax && distance < distanceMin){
                distanceMin = distance;
                plusProche = p;
            }
        }
        return plusProche;
    }

    public boolean estAMoi(Plateau etatDuJeu, Point p, Joueur j) {
        int contenu      = etatDuJeu.donneContenuCellule(p.x, p.y);
        int proprietaire = Plateau.donneUtilisateurDeLUniteDeProduction(contenu);
        // donneUtilisateurDeLUniteDeProduction renvoie rang+1 pour le joueur propriétaire
        return proprietaire == (j.donneRang() + 1);
    }

}
