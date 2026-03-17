import jeu.Plateau;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.awt.Point;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import jeu.MaitreDuJeu;
import jeu.Joueur.Action;
import jeu.aetoile.Noeud;
import org.main.MonJoueurCombinedStrategy;

public class TestCombinedStrategy {

    private Plateau plateauMock;
    private MonJoueurCombinedStrategy joueur;
    private java.lang.reflect.Field fieldRang;
    private java.lang.reflect.Field fieldEnergy;

    @BeforeEach
    void setUp() throws Exception {
        plateauMock = mock(Plateau.class);
        // Configuration minimale pour éviter l'AssertionError du MaitreDuJeu
        when(plateauMock.donneNombreCoupsTotal()).thenReturn(400);

        joueur = new MonJoueurCombinedStrategy("CombinedBot");

        // Récupération des champs privés par réflexion
        fieldRang = jeu.Joueur.class.getDeclaredField("rang");
        fieldRang.setAccessible(true);
        fieldEnergy = jeu.Joueur.class.getDeclaredField("ressources");
        fieldEnergy.setAccessible(true);

        // Initialisation par défaut : J1 (Bleu), Rang 0
        fieldRang.set(joueur, 0);
        fieldEnergy.set(joueur, 100);

        MaitreDuJeu m = new MaitreDuJeu(plateauMock);
        m.metJoueurEnPosition(0, joueur);
    }

    /**
     * Teste du scénario 1 : Énergie critique (<= 25).
     * Le joueur doit foncer à l'oliveraie peu importe le reste.
     */
    @Test
    void testScnénario1_EnergieCritique() throws Exception {
        fieldEnergy.set(joueur, 20); // Sous le seuil de 25

        Point maPos = joueur.donnePosition();
        Point oliveraie = new Point(maPos.x, maPos.y + 1);

        // Mock du scan pour une oliveraie (Code 1)
        HashMap<Integer, ArrayList<Point>> scan = new HashMap<>();
        scan.put(1, new ArrayList<>(Arrays.asList(oliveraie)));
        when(plateauMock.cherche(any(), anyInt(), eq(1))).thenReturn(scan);

        // Mock du chemin
        ArrayList<Noeud> chemin = new ArrayList<>();
        chemin.add(new Noeud(maPos.x, maPos.y));
        chemin.add(new Noeud(oliveraie.x, oliveraie.y));
        when(plateauMock.donneCheminEntre(any(), eq(oliveraie))).thenReturn(chemin);

        assertEquals(Action.BAS, joueur.faitUneAction(plateauMock));
    }

    /**
     * Teste du Scénario 2 : Fin de partie (toursRestants <= 50).
     * Le joueur doit ignorer la rentabilité et prendre le moulin le plus proche (Greedy).
     */
    @Test
    void testScenario2_FinDePartie_Greedy() throws Exception {
        // 100 tours au total, tour 60 -> 40 tours restants (<= 50)
        when(plateauMock.donneNombreDeTours()).thenReturn(100);
        when(plateauMock.donneTourCourant()).thenReturn(60);

        Point maPos = joueur.donnePosition();
        Point moulinProche = new Point(maPos.x + 1, maPos.y);

        // Mock du scan pour un moulin (Code 2)
        HashMap<Integer, ArrayList<Point>> scan = new HashMap<>();
        scan.put(2, new ArrayList<>(Arrays.asList(moulinProche)));
        when(plateauMock.cherche(any(), anyInt(), eq(2))).thenReturn(scan);
        when(plateauMock.donneContenuCellule(moulinProche.x, moulinProche.y)).thenReturn(2);

        ArrayList<Noeud> chemin = new ArrayList<>();
        chemin.add(new Noeud(maPos.x, maPos.y));
        chemin.add(new Noeud(moulinProche.x, moulinProche.y));
        when(plateauMock.donneCheminEntre(any(), eq(moulinProche))).thenReturn(chemin);

        assertEquals(Action.DROITE, joueur.faitUneAction(plateauMock));
    }

    /**
     * Teste du Scénario 3 : Recharge préventive (Energie <= 45).
     * Si une oliveraie est proche (<= 6) et qu'aucun moulin possédé n'est proche.
     */
    @Test
    void testScénario3_RechargePreventive() throws Exception {
        fieldEnergy.set(joueur, 40); // Entre 25 et 45
        when(plateauMock.donneNombreDeTours()).thenReturn(100);
        when(plateauMock.donneTourCourant()).thenReturn(0); // Début de partie

        Point maPos = joueur.donnePosition();
        Point oliveraieProche = new Point(maPos.x - 1, maPos.y);

        // Mock scan oliveraie (Code 1)
        HashMap<Integer, ArrayList<Point>> scan = new HashMap<>();
        scan.put(1, new ArrayList<>(Arrays.asList(oliveraieProche)));
        // On mock aussi donneMoulins vide pour éviter de détecter un moulin possédé proche
        scan.put(2, new ArrayList<>());

        when(plateauMock.cherche(any(), anyInt(), anyInt())).thenReturn(scan);

        ArrayList<Noeud> chemin = new ArrayList<>();
        chemin.add(new Noeud(maPos.x, maPos.y));
        chemin.add(new Noeud(oliveraieProche.x, oliveraieProche.y));
        when(plateauMock.donneCheminEntre(any(), eq(oliveraieProche))).thenReturn(chemin);

        assertEquals(Action.GAUCHE, joueur.faitUneAction(plateauMock));
    }

    /**
     * Teste du Scénario 4 : Rentabilité.
     * En milieu de partie, avec assez d'énergie, choisit le meilleur score.
     */
    @Test
    void testScénario4_Normal_Rentabilite() throws Exception {
        fieldEnergy.set(joueur, 100);
        when(plateauMock.donneNombreDeTours()).thenReturn(100);
        when(plateauMock.donneTourCourant()).thenReturn(0);

        Point maPos = joueur.donnePosition();
        Point moulinHaut = new Point(maPos.x, maPos.y - 1);

        HashMap<Integer, ArrayList<Point>> scan = new HashMap<>();
        scan.put(2, new ArrayList<>(Arrays.asList(moulinHaut)));
        when(plateauMock.cherche(any(), anyInt(), eq(2))).thenReturn(scan);
        when(plateauMock.donneContenuCellule(moulinHaut.x, moulinHaut.y)).thenReturn(2);

        ArrayList<Noeud> chemin = new ArrayList<>();
        chemin.add(new Noeud(maPos.x, maPos.y));
        chemin.add(new Noeud(moulinHaut.x, moulinHaut.y));
        when(plateauMock.donneCheminEntre(any(), eq(moulinHaut))).thenReturn(chemin);

        assertEquals(Action.HAUT, joueur.faitUneAction(plateauMock));
    }

}
