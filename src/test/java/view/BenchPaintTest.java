package view;


import adapter.viewmodel.ItemState;
import java.awt.image.BufferedImage;
import java.util.List;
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
}
