package org.main;

import jeu.Joueur;
import jeu.Plateau;
import jeu.aetoile.Noeud;

import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Stratégie combinée améliorée.
 *
 * <p>Fusionne les apports de MonJoueur (cible mémorisée, scoring riche,
 * navigation anti-blocage, fallback symétrique) dans le squelette à quatre
 * phases de MonJoueurCombinedStrategy (urgence, fin de partie, recharge
 * préventive, phase normale).</p>
 *
 * <h2>Améliorations intégrées depuis MonJoueur</h2>
 * <ol>
 *   <li><b>Cible mémorisée</b> – la cible est conservée entre les tours et
 *       invalidée seulement si elle devient inaccessible ou obsolète, évitant
 *       des recalculs A* coûteux et les oscillations.</li>
 *   <li><b>Scoring multi-critères</b> – les ressources et les moulins sont
 *       notés selon distance, type (libre > ennemi > à moi), pénalités de
 *       distance longue et bonus de présence sur place.</li>
 *   <li><b>Navigation anti-blocage</b> – détection de joueur sur la case
 *       suivante, contournement scoré avec pénalité d'adjacence, puis
 *       mouvement de secours par évaluation du contenu des cases voisines.</li>
 *   <li><b>Gestion d'arrivée</b> – attente sur ressource jusqu'à ENERGIE_MAX,
 *       recalcul immédiat de la prochaine cible sans perdre un tour.</li>
 *   <li><b>Fallback symétrique</b> – si aucune cible du type voulu n'existe,
 *       bascule automatiquement sur l'autre type (RESSOURCE ↔ PRODUCTION).</li>
 * </ol>
 */
public class MonJoueurCombinedStrategyAmelioree extends Joueur {

    // -------------------------------------------------------------------------
    // Constantes – énergie
    // -------------------------------------------------------------------------

    /** Seuil déclenchant la recharge d'urgence (phase 1). */
    private static final int SEUIL_ENERGIE_CRITIQUE = 25;

    /** Seuil déclenchant la recharge préventive (phase 3). */
    private static final int SEUIL_ENERGIE_BAS = 45;

    /** Énergie maximale : on reste sur une ressource jusqu'à ce seuil. */
    private static final int ENERGIE_MAX = 100;

    /** Tours restants en dessous desquels on bascule en mode greedy. */
    private static final int SEUIL_FIN_PARTIE = 50;

    /** Coût en énergie pour capturer un moulin (garde-fou greedy). */
    private static final int COUT_MOULIN = 20;

    /**
     * Rayon (distance euclidienne) pour considérer une oliveraie « proche »
     * lors de la recharge préventive.
     */
    private static final int RAYON_OLIVERAIE_PROCHE = 6;

    /**
     * Rayon (distance euclidienne) pour considérer un moulin possédé comme
     * « à portée » et éviter la recharge préventive.
     */
    private static final int RAYON_MOULIN_PROCHE = 8;


    private enum TypeCible { RESSOURCE, PRODUCTION }

    /** Cible vers laquelle on se dirige ce cycle. {@code null} si inconnue. */
    private Point    cibleMemoiree;

    /** Type de la cible mémorisée. */
    private TypeCible typeCibleMemoiree;

    private final Utility routeManager = new Utility();

    public MonJoueurCombinedStrategyAmelioree(String nom) {
        super(nom);
    }

    @Override
    protected void debutDePartie(int nbTours) {
        cibleMemoiree     = null;
        typeCibleMemoiree = null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Délègue à {@link #stratCombined(Plateau)}. Retourne {@code RIEN}
     * en cas d'exception pour ne jamais planter le jeu.</p>
     */
    @Override
    public Action faitUneAction(Plateau etatDuJeu) {
        try {
            return stratCombined(etatDuJeu);
        } catch (Exception e) {
            return Action.RIEN;
        }
    }

    /**
     * Stratégie combinée à quatre phases.
     *
     * <ol>
     *   <li>Énergie critique → recharge d'urgence (ignore la cible mémorisée).</li>
     *   <li>Fin de partie → mode greedy (moulin non possédé le plus court).</li>
     *   <li>Énergie basse sans moulin possédé proche → recharge préventive.</li>
     *   <li>Phase normale → cible mémorisée avec scoring riche + anti-blocage.</li>
     * </ol>
     */
    public Action stratCombined(Plateau etatDuJeu) {
        Point maPos         = this.donnePosition();
        int   energie       = this.donneRessources();
        int   toursRestants = etatDuJeu.donneNombreDeTours() - etatDuJeu.donneTourCourant();

        // -- Phase 1 : urgence ------------------------------------------------
        if (energie <= SEUIL_ENERGIE_CRITIQUE) {
            // On force la cible vers une ressource ; si on est déjà dessus, RIEN.
            TypeCible urgence = TypeCible.RESSOURCE;
            if (!cibleEncoreValable(etatDuJeu, maPos, urgence, energie)) {
                memoriserNouvelleCible(etatDuJeu, maPos, urgence);
            }
            if (cibleMemoiree != null) {
                if (maPos.equals(cibleMemoiree)) return Action.RIEN; // recharge en cours
                Action a = premiereActionVers(etatDuJeu, maPos, cibleMemoiree);
                if (a != Action.RIEN) return a;
            }
            // Fallback utilitaire
            Action a = routeManager.allerVersOliveraie(maPos, etatDuJeu, this);
            if (a != Action.RIEN) return a;
        }

        // -- Phase 2 : fin de partie ------------------------------------------
        if (toursRestants <= SEUIL_FIN_PARTIE) {
            return stratGreedy(maPos, toursRestants, etatDuJeu);
        }

        // -- Phase 3 : recharge préventive ------------------------------------
        if (energie <= SEUIL_ENERGIE_BAS) {
            Action a = rechargePreventiveSiNecessaire(maPos, etatDuJeu);
            if (a != Action.RIEN) return a;
        }

        // -- Phase 4 : phase normale ------------------------------------------
        return phaseNormale(etatDuJeu, maPos, energie, toursRestants);
    }

    /**
     * Gère le cycle complet de la phase normale :
     * validation de la cible mémorisée, calcul d'une nouvelle cible si besoin,
     * attente sur ressource, navigation anti-blocage.
     */
    private Action phaseNormale(Plateau plateau, Point maPos, int energie, int toursRestants) {
        TypeCible typeVise = choisirTypeDeCible(energie);

        if (!cibleEncoreValable(plateau, maPos, typeVise, energie)) {
            memoriserNouvelleCible(plateau, maPos, typeVise);
        }

        if (cibleMemoiree == null) {
            return mouvementDeSecours(plateau, maPos);
        }

        if (maPos.equals(cibleMemoiree)) {
            if (typeCibleMemoiree == TypeCible.RESSOURCE && energie < ENERGIE_MAX) {
                return Action.RIEN; // attendre la recharge complète
            }
            // Cible atteinte → recalculer immédiatement la suivante
            cibleMemoiree     = null;
            typeCibleMemoiree = null;
            memoriserNouvelleCible(plateau, maPos, choisirTypeDeCible(this.donneRessources()));
            if (cibleMemoiree == null || maPos.equals(cibleMemoiree)) {
                return Action.RIEN;
            }
        }

        Action action = premiereActionVers(plateau, maPos, cibleMemoiree);
        if (action != Action.RIEN) return action;

        return mouvementDeSecours(plateau, maPos);
    }

    /**
     * Stratégie greedy de fin de partie : moulin non possédé avec le meilleur
     * score de rentabilité {@code max(0, toursRestants−dist) / (dist+1)}.
     *
     * <p>Passe d'abord chercher de l'énergie si nécessaire.</p>
     */
    private Action stratGreedy(Point maPos, int toursRestants, Plateau etatDuJeu) {
        if (this.donneRessources() < COUT_MOULIN) {
            Action a = routeManager.allerVersOliveraie(maPos, etatDuJeu, this);
            if (a != Action.RIEN) return a;
        }

        ArrayList<Point> moulins = routeManager.donneMoulins(maPos, etatDuJeu);
        if (moulins.isEmpty()) return Action.RIEN;

        Point  cible         = null;
        double meilleurScore = Double.NEGATIVE_INFINITY;

        for (Point p : moulins) {
            if (routeManager.estAMoi(etatDuJeu, p, this)) continue;

            ArrayList<Noeud> chemin = etatDuJeu.donneCheminEntre(maPos, p);
            if (chemin == null || chemin.isEmpty()) continue;

            double score = calculerScoreRentabilite(chemin.size(), toursRestants);
            if (score > meilleurScore) {
                meilleurScore = score;
                cible = p;
            }
        }

        if (cible == null) return Action.RIEN;
        return premiereActionVers(etatDuJeu, maPos, cible);
    }

    /**
     * Déclenche une recharge préventive si une oliveraie est proche et qu'aucun
     * moulin possédé ne se trouve dans {@link #RAYON_MOULIN_PROCHE} cases.
     */
    private Action rechargePreventiveSiNecessaire(Point maPos, Plateau etatDuJeu) {
        Point oliveraieProche = routeManager.trouverOliveraieProche(
                maPos, etatDuJeu, RAYON_OLIVERAIE_PROCHE);

        if (oliveraieProche == null)                        return Action.RIEN;
        if (moulinPossedeProcheExiste(maPos, etatDuJeu))   return Action.RIEN;

        return premiereActionVers(etatDuJeu, maPos, oliveraieProche);
    }

    /** Choisit le type de cible selon l'énergie courante. */
    private TypeCible choisirTypeDeCible(int energie) {
        return energie <= SEUIL_ENERGIE_BAS ? TypeCible.RESSOURCE : TypeCible.PRODUCTION;
    }

    /**
     * Calcule et mémorise la meilleure cible du type demandé.
     * Si aucune cible de ce type n'existe, bascule sur l'autre type (fallback symétrique).
     */
    private void memoriserNouvelleCible(Plateau plateau, Point depart, TypeCible typeVise) {
        Point cible = choisirNouvelleCible(plateau, depart, typeVise);

        if (cible != null) {
            cibleMemoiree     = cible;
            typeCibleMemoiree = typeVise;
            return;
        }

        TypeCible secours = (typeVise == TypeCible.RESSOURCE)
                ? TypeCible.PRODUCTION : TypeCible.RESSOURCE;

        cible             = choisirNouvelleCible(plateau, depart, secours);
        cibleMemoiree     = cible;
        typeCibleMemoiree = (cible == null) ? null : secours;
    }

    /**
     * Vérifie si la cible mémorisée est encore valide :
     * accessible par A*, toujours du bon type, pas invalidée par énergie critique.
     */
    private boolean cibleEncoreValable(Plateau plateau, Point maPos,
                                       TypeCible typeSouhaite, int energie) {
        if (cibleMemoiree == null || typeCibleMemoiree == null) return false;
        if (!plateau.coordonneeValide(cibleMemoiree.x, cibleMemoiree.y)) return false;

        if (typeCibleMemoiree != typeSouhaite && energie <= SEUIL_ENERGIE_CRITIQUE) return false;

        ArrayList<Noeud> chemin = plateau.donneCheminEntre(maPos, cibleMemoiree);
        if (chemin == null) return false;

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

    /**
     * Sélectionne la ressource avec le meilleur score.
     * Formule : {@code 1200 − distance × 25}, bonus +300 si déjà sur place.
     */
    private Point choisirMeilleureRessource(Plateau plateau, Point depart) {
        HashMap<Integer, ArrayList<Point>> resultat =
                plateau.cherche(depart, plateau.donneTaille(), Plateau.CHERCHE_RESSOURCE);

        ArrayList<Point> ressources = resultat.get(Plateau.CHERCHE_RESSOURCE);
        if (ressources == null || ressources.isEmpty()) return null;

        Point meilleure       = null;
        int   meilleurScore   = Integer.MIN_VALUE;

        for (Point p : ressources) {
            ArrayList<Noeud> chemin = plateau.donneCheminEntre(depart, p);
            if (chemin == null) continue;

            int distance = chemin.size();
            int score    = 1200 - distance * 25;
            if (distance == 0) score += 300;

            if (score > meilleurScore) {
                meilleurScore = score;
                meilleure     = p;
            }
        }
        return meilleure;
    }

    /**
     * Sélectionne le moulin avec le meilleur score multi-critères.
     *
     * <ul>
     *   <li>Base : {@code 1500 − distance × 18}</li>
     *   <li>+220 si libre, +100 si ennemi</li>
     *   <li>+300 si déjà sur place</li>
     *   <li>−120 si distance > 12, −200 si distance > 18</li>
     * </ul>
     *
     * <p>Les moulins déjà possédés par ce joueur sont ignorés.</p>
     */
    private Point choisirMeilleureProduction(Plateau plateau, Point depart) {
        HashMap<Integer, ArrayList<Point>> resultat =
                plateau.cherche(depart, plateau.donneTaille(), Plateau.CHERCHE_PRODUCTION);

        ArrayList<Point> productions = resultat.get(Plateau.CHERCHE_PRODUCTION);
        if (productions == null || productions.isEmpty()) return null;

        Point meilleure     = null;
        int   meilleurScore = Integer.MIN_VALUE;

        for (Point p : productions) {
            int contenu  = plateau.donneContenuCelluleSansJoueur(p.x, p.y);
            boolean libre    = Plateau.contientUneUniteDeProductionLibre(contenu);
            boolean pasAMoi  = Plateau.contientUneUniteDeProductionQuiNeLuiAppartientPas(this, contenu);

            if (!libre && !pasAMoi) continue;

            ArrayList<Noeud> chemin = plateau.donneCheminEntre(depart, p);
            if (chemin == null) continue;

            int distance = chemin.size();
            int score    = 1500 - distance * 18;

            if (libre)   score += 220;
            if (pasAMoi) score += 100;
            if (distance == 0)  score += 300;
            if (distance > 12)  score -= 120;
            if (distance > 18)  score -= 200;

            if (score > meilleurScore) {
                meilleurScore = score;
                meilleure     = p;
            }
        }
        return meilleure;
    }

    /**
     * Tente de suivre le chemin A* vers la cible.
     * Si la prochaine case est occupée par un joueur, délègue au contournement.
     */
    private Action premiereActionVers(Plateau plateau, Point depart, Point cible) {
        ArrayList<Noeud> chemin = plateau.donneCheminEntre(depart, cible);
        if (chemin == null || chemin.isEmpty()) return Action.RIEN;

        Noeud prochain = chemin.get(0);
        Point suivant  = new Point(prochain.getX(), prochain.getY());

        if (plateau.contientUnJoueur(plateau.donneContenuCellule(suivant.x, suivant.y))) {
            return meilleureActionAlternative(plateau, depart, cible);
        }

        if (plateau.joueurPeutAllerIci(suivant.x, suivant.y, true, false)) {
            return convertirEnAction(depart, suivant);
        }

        return meilleureActionAlternative(plateau, depart, cible);
    }

    /**
     * Contournement : évalue les quatre voisins par score de chemin vers la
     * cible, avec une pénalité −150 si le voisin est adjacent à un autre joueur
     * (évite de longer un adversaire).
     *
     * <p>Retourne {@code RIEN} si tous les voisins sont bloqués (laisse
     * l'adversaire passer).</p>
     */
    private Action meilleureActionAlternative(Plateau plateau, Point depart, Point cible) {
        List<Point> voisins = List.of(
                new Point(depart.x,     depart.y - 1), // Haut
                new Point(depart.x + 1, depart.y    ), // Droite
                new Point(depart.x,     depart.y + 1), // Bas
                new Point(depart.x - 1, depart.y    )  // Gauche
        );

        Point meilleurVoisin = null;
        int   meilleurScore  = Integer.MIN_VALUE;

        for (Point v : voisins) {
            if (!plateau.coordonneeValide(v.x, v.y))                               continue;
            if (!plateau.joueurPeutAllerIci(v.x, v.y, true, false))                continue;
            if (plateau.contientUnJoueur(plateau.donneContenuCellule(v.x, v.y)))   continue;

            ArrayList<Noeud> cheminDepuisV = plateau.donneCheminEntre(v, cible);
            if (cheminDepuisV == null) continue;

            int score = 1000 - cheminDepuisV.size() * 20;
            if (estAdjacentAUnJoueur(plateau, v)) score -= 150; // pénalité anti-blocage

            if (score > meilleurScore) {
                meilleurScore  = score;
                meilleurVoisin = v;
            }
        }

        if (meilleurVoisin == null) return Action.RIEN;
        return convertirEnAction(depart, meilleurVoisin);
    }

    /**
     * Mouvement de secours (aucune cible connue) : se déplace vers le voisin
     * le mieux noté selon le contenu de la case (ressource, moulin libre,
     * moulin ennemi).
     */
    private Action mouvementDeSecours(Plateau plateau, Point depart) {
        List<Point> voisins = List.of(
                new Point(depart.x - 1, depart.y),
                new Point(depart.x + 1, depart.y),
                new Point(depart.x,     depart.y - 1),
                new Point(depart.x,     depart.y + 1)
        );

        Point meilleurVoisin = null;
        int   meilleurScore  = Integer.MIN_VALUE;

        for (Point v : voisins) {
            if (!plateau.coordonneeValide(v.x, v.y))                    continue;
            if (!plateau.joueurPeutAllerIci(v.x, v.y, true, false))    continue;

            int score = evaluerCase(v, plateau);
            if (score > meilleurScore) {
                meilleurScore  = score;
                meilleurVoisin = v;
            }
        }

        if (meilleurVoisin == null) return Action.RIEN;
        return convertirEnAction(depart, meilleurVoisin);
    }

    /** Score d'intérêt d'une case voisine selon son contenu. */
    private int evaluerCase(Point p, Plateau plateau) {
        int score   = 0;
        int contenu = plateau.donneContenuCelluleSansJoueur(p.x, p.y);
        if (Plateau.contientUneUniteDeRessourcage(contenu))                              score += 80;
        if (Plateau.contientUneUniteDeProductionLibre(contenu))                          score += 120;
        if (Plateau.contientUneUniteDeProductionQuiNeLuiAppartientPas(this, contenu))   score += 60;
        return score;
    }

    /** {@code true} si au moins un joueur adverse est sur une case adjacente (4-connexité). */
    private boolean estAdjacentAUnJoueur(Plateau plateau, Point p) {
        int[] dx = {-1, 1,  0, 0};
        int[] dy = { 0, 0, -1, 1};
        for (int i = 0; i < 4; i++) {
            int nx = p.x + dx[i], ny = p.y + dy[i];
            if (plateau.coordonneeValide(nx, ny)
                    && plateau.contientUnJoueur(plateau.donneContenuCellule(nx, ny))) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code true} si au moins un moulin possédé par ce joueur se trouve
     * dans {@link #RAYON_MOULIN_PROCHE} cases (distance euclidienne).
     */
    private boolean moulinPossedeProcheExiste(Point maPos, Plateau etatDuJeu) {
        for (Point p : routeManager.donneMoulins(maPos, etatDuJeu)) {
            if (routeManager.estAMoi(etatDuJeu, p, this)
                    && maPos.distance(p) <= RAYON_MOULIN_PROCHE) {
                return true;
            }
        }
        return false;
    }

    /**
     * Score de rentabilité d'un moulin pour la phase greedy.
     * Formule : {@code max(0, toursRestants − dist) / (dist + 1)}.
     */
    private double calculerScoreRentabilite(int distanceChemin, int toursRestants) {
        return (double) Math.max(0, toursRestants - distanceChemin) / (distanceChemin + 1);
    }

    /** Convertit un déplacement (Δx, Δy) en action de déplacement. */
    private Action convertirEnAction(Point depart, Point arrivee) {
        int dx = arrivee.x - depart.x;
        int dy = arrivee.y - depart.y;
        if (dx == -1 && dy ==  0) return Action.GAUCHE;
        if (dx ==  1 && dy ==  0) return Action.DROITE;
        if (dx ==  0 && dy == -1) return Action.HAUT;
        if (dx ==  0 && dy ==  1) return Action.BAS;
        return Action.RIEN;
    }
}