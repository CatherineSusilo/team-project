package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class StirRodRuleTest {

  private final Lab lab = new Lab(
      List.of(new CheckStep(0, "B1", "Stir", "Hint", List.of(), false, l -> false, a -> true)),
      new Bench(), new UnknownSample('A', ApiType.ASPIRIN));

  StirRodRuleTest() {
    lab.getBench().addItem(new PasteurPipette("pipette-1", new Vec2(0, 0)), new Vec2(1, 1));
    lab.getBench().addItem(new Vessel("test_tube-1", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8),
        new Vec2(1, 1));
    lab.getBench().addItem(new Vessel("conical-1", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6),
        new Vec2(1, 1));
  }

  private static String check(Lab lab, Action action) {
    return new StirRodRule().check(lab, action);
  }

  @Test
  void pumpingAPipetteInTheTestTubeIsFlagged() {
    Action mix = new Action(ActionKind.MIX, "pipette-1", "test_tube-1", 5, null, "");

    assertEquals("Use the glass stir rod.", check(lab, mix));
  }

  @Test
  void pumpingAPipetteInTheConicalTubeIsFine() {
    Action mix = new Action(ActionKind.MIX, "pipette-1", "conical-1", 30, null, "");

    assertNull(check(lab, mix));                       // A5, A7 and A9 mix this way
  }

  @Test
  void theStirRodIsFine() {
    Action stir = new Action(ActionKind.USE, "test_tube-1", null, 0, Operation.STIR, "");

    assertNull(check(lab, stir));
  }

  @Test
  void movingLiquidWithThePipetteIsNotStirring() {
    Action pour = new Action(ActionKind.MOVE_LIQUID, "pipette-1", "test_tube-1", 1, null, "");

    assertNull(check(lab, pour));                      // A8 and A9 move the water this way
  }
}
