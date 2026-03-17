import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.awt.Point;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import jeu.Joueur;
import jeu.MaitreDuJeu;
import org.junit.jupiter.api.Test;
import jeu.Plateau;
import jeu.Joueur.Action;
import jeu.aetoile.Noeud;
import org.main.MonJoueurGreedy;

public class TestGreedyStrategy {

    @Test
    void testActionGreedy() throws Exception {

        Plateau plateauMock = mock(Plateau.class);
        when(plateauMock.donneNombreCoupsTotal()).thenReturn(400);
        when(plateauMock.donneNombreDeTours()).thenReturn(100);

        MonJoueurGreedy joueurGreedy = new MonJoueurGreedy("Greedy");

        java.lang.reflect.Field fieldRang = jeu.Joueur.class.getDeclaredField("rang");
        fieldRang.setAccessible(true);
        fieldRang.set(joueurGreedy, 0);

        MaitreDuJeu maitreDuJeu = new MaitreDuJeu(plateauMock);
        maitreDuJeu.metJoueurEnPosition(0, joueurGreedy);

        Point maPos = joueurGreedy.donnePosition();
        Point cible = new Point(maPos.x + 1, maPos.y);

        // Simulation du contenu (2 = Moulin neutre, donc pas à nous)
        when(plateauMock.donneContenuCellule(cible.x, cible.y)).thenReturn(2);

        // Simulation du Scan
        HashMap<Integer, ArrayList<Point>> resultScan = new HashMap<>();
        resultScan.put(2, new ArrayList<>(Arrays.asList(cible)));
        when(plateauMock.cherche(any(), anyInt(), anyInt())).thenReturn(resultScan);

        // Simulation du Chemin
        ArrayList<Noeud> chemin = new ArrayList<>();
        chemin.add(new Noeud(maPos.x, maPos.y));
        chemin.add(new Noeud(cible.x, cible.y));
        when(plateauMock.donneCheminEntre(any(Point.class), any(Point.class))).thenReturn(chemin);

        // Exécution
        Action action = joueurGreedy.stratGreedy(plateauMock);

        assertEquals(Action.DROITE, action);
    }



}
