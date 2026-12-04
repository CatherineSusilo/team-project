package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import adapter.viewmodel.ItemState;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BenchPaintTest {

  @Test
  void aTubeWithSolidOrTwoLayersPaintsWithoutTrouble() {
    BenchPanel bench = new BenchPanel(new DragDropManager(null, null));
    bench.setSize(560, 480);
    ItemState solid = new ItemState("conical_tube-1", "CONICAL_TUBE", "", 100, 100,
        List.of("SOLID"), List.of(0.0), true, true, false, false, "", 7.0);
    ItemState layers = new ItemState("conical_tube-2", "CONICAL_TUBE", "x", 250, 100,
        List.of("AQUEOUS", "ORGANIC"), List.of(2.0, 4.0), false, true, false, false, "", 7.0);
    bench.showItems(List.of(solid, layers));
    BufferedImage image = new BufferedImage(560, 480, BufferedImage.TYPE_INT_ARGB);
    bench.paint(image.createGraphics());
  }

  /** A test tube in B1 with some HCl in it, stirred this many times. */
  private static ItemState tube(int stirs) {
    return new ItemState("test_tube-1", "TEST_TUBE", "aqueous", 100, 100, List.of("AQUEOUS"),
        List.of(4.0), true, true, false, false, "", 1.0, "", Map.of(), stirs);
  }

  @Test
  void aStirredTubeSaysHowFarAlongItIs() {
    assertEquals("stirred 3 / 5", BenchPanel.stirText(3, 5));
    assertEquals("stirred 2", BenchPanel.stirText(2, 0));             // the step names no count
    assertEquals("", BenchPanel.stirText(0, 5));                      // not stirred yet
  }

  @Test
  void aStirMakesTheTubeWobble() {
    BenchPanel bench = new BenchPanel(new DragDropManager(null, null));
    bench.showItems(List.of(tube(2)));

    bench.wobble("test_tube-1");                                      // the student's stir

    assertTrue(bench.isWobbling("test_tube-1"));
  }

  @Test
  void aHigherCountFromANewLabOrUndoDoesNotWobble() {
    // only the student's own stir shakes the tube, never a state that happens to have more
    // stirs (a new lab whose test_tube-1 was stirred more, a redo, an Undo)
    BenchPanel bench = new BenchPanel(new DragDropManager(null, null));
    bench.showItems(List.of(tube(2)));

    bench.showItems(List.of(tube(5)));
    bench.showItems(List.of(tube(3)));

    assertFalse(bench.isWobbling("test_tube-1"));
  }

  @Test
  void aStirredTubePaintsWithoutTrouble() {
    BenchPanel bench = new BenchPanel(new DragDropManager(null, null));
    bench.setSize(560, 480);
    bench.showStirGoal(5);
    bench.showItems(List.of(tube(5)));                                // green
    bench.wobble("test_tube-1");                                      // and shaking
    bench.paint(new BufferedImage(560, 480, BufferedImage.TYPE_INT_ARGB).createGraphics());
  }
}
