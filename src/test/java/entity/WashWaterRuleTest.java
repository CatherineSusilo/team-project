package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class WashWaterRuleTest {

  private static final String FROM_THE_CYLINDER =
      "Use the water in your water cylinder, drawn up with your water pipette.";
  private static final String NOT_THE_AQUEOUS_LAYER = "That's your aqueous layer, with your "
      + "drug in it. Leave it in the test tube and use the water in your water cylinder.";

  private final Lab lab = new Lab(
      List.of(new CheckStep(0, "A9", "Second wash", "Hint", List.of(), false, l -> false,
          a -> true)), new Bench(), new UnknownSample('A', ApiType.ASPIRIN));

  WashWaterRuleTest() {
    lab.getBench().addItem(new StockBottle("water_bottle-1", ItemType.SOLVENT_BOTTLE,
        new Vec2(0, 0), Substances.WATER), new Vec2(0, 0));
    lab.getBench().addItem(new StockBottle("ether_bottle-1", ItemType.SOLVENT_BOTTLE,
        new Vec2(0, 0), Substances.ETHER), new Vec2(0, 0));
    lab.getBench().addItem(new Vessel("cylinder-1", ItemType.GRADUATED_CYLINDER, new Vec2(0, 0),
        10, 25), new Vec2(0, 0));
    lab.getBench().addItem(new Vessel("conical_tube-1", ItemType.CONICAL_TUBE, new Vec2(0, 0),
        15, 6), new Vec2(0, 0));
    Vessel aqueous = new Vessel("test_tube-1", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);
    aqueous.setLabel(" Aqueous ");                        // A2, written loosely
    lab.getBench().addItem(aqueous, new Vec2(0, 0));
    lab.getBench().addItem(new Vessel("test_tube-2", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8),
        new Vec2(0, 0));                                  // a spare, unlabelled
    lab.getBench().addItem(new PasteurPipette("pipette-1", new Vec2(0, 0)), new Vec2(0, 0));
  }

  // the wash water isn't in yet, as at the start of A9
  private static String check(Lab lab, int washStep, Action action) {
    return new WashWaterRule(washStep, l -> false).check(lab, action);
  }

  private static Action add(String from, String to) {
    return new Action(ActionKind.ADD, from, to, 2, null, "");
  }

  private static Action move(String from, String to) {
    return new Action(ActionKind.MOVE_LIQUID, from, to, 2, null, "");
  }

  @Test
  void theWaterBottleIntoTheConicalTubeIsFlagged() {
    assertEquals(FROM_THE_CYLINDER, check(lab, 0, add("water_bottle-1", "conical_tube-1")));
  }

  @Test
  void theWaterBottleDrawnStraightIntoAPipetteIsFlagged() {
    assertEquals(FROM_THE_CYLINDER, check(lab, 0, add("water_bottle-1", "pipette-1")));
  }

  @Test
  void drawingFromTheAqueousTestTubeIsFlagged() {
    assertEquals(NOT_THE_AQUEOUS_LAYER, check(lab, 0, move("test_tube-1", "pipette-1")));
  }

  @Test
  void drawingFromATubeNotLabelledAqueousIsFine() {
    assertNull(check(lab, 0, move("test_tube-2", "pipette-1")));
  }

  @Test
  void drawingBackOutOfTheAqueousTubeAfterTheWashIsFine() {
    // the end of A9: too much went into the test tube, so some is drawn back to fix it
    assertNull(new WashWaterRule(0, l -> true).check(lab, move("test_tube-1", "pipette-1")));
  }

  @Test
  void waterFromTheCylinderIsFine() {
    assertNull(check(lab, 0, move("cylinder-1", "pipette-1")));
    assertNull(check(lab, 0, move("pipette-1", "conical_tube-1")));
  }

  @Test
  void movingTheWaterLayerIntoTheTestTubeIsFine() {
    assertNull(check(lab, 0, move("pipette-1", "test_tube-1")));      // A9's last part
  }

  @Test
  void toppingUpTheWaterCylinderIsFine() {
    assertNull(check(lab, 0, add("water_bottle-1", "cylinder-1")));    // allowed in any step
  }

  @Test
  void otherStepsAreNotChecked() {
    assertNull(check(lab, 5, add("water_bottle-1", "conical_tube-1")));   // not on A9
  }
}
