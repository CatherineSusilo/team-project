package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class OrderRuleTest {

  private static Lab labExpecting(ActionKind kind) {
    CheckStep step = new CheckStep(0, "A6", "Add NaOH", "Add the NaOH first.", List.of(), false,
        lab -> false, action -> action.getKind() == kind);
    return new Lab(List.of(step), new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
  }

  @Test
  void anActionTheStepExpectsIsFine() {
    Lab lab = labExpecting(ActionKind.ADD);
    Action add = new Action(ActionKind.ADD, "naoh_bottle-1", "conical_tube-1", 0.5, null, "");

    assertNull(new OrderRule().check(lab, add));
  }

  @Test
  void anActionTheStepDoesNotExpectIsFlaggedWithTheStepsHint() {
    Lab lab = labExpecting(ActionKind.ADD);
    Action mix = new Action(ActionKind.MIX, "pipette-1", "conical_tube-1", 30, null, "");

    assertEquals("Add the NaOH first.", new OrderRule().check(lab, mix));
  }

  /** A step that expects nothing but moves, with a water bottle, a cylinder and a test tube. */
  private static Lab labWithBottles() {
    Lab lab = labExpecting(ActionKind.MOVE);
    lab.getBench().addItem(new StockBottle("water_bottle-1", ItemType.SOLVENT_BOTTLE,
        new Vec2(0, 0), Substances.WATER), new Vec2(0, 0));
    lab.getBench().addItem(new Vessel("cylinder-1", ItemType.GRADUATED_CYLINDER, new Vec2(0, 0),
        10, 25), new Vec2(0, 0));
    lab.getBench().addItem(new Vessel("test_tube-1", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8),
        new Vec2(0, 0));
    return lab;
  }

  @Test
  void toppingUpACylinderFromABottleIsNeverOutOfOrder() {
    Action topUp = new Action(ActionKind.ADD, "water_bottle-1", "cylinder-1", 2, null, "");

    assertNull(new OrderRule().check(labWithBottles(), topUp));   // e.g. low on water in B3
  }

  @Test
  void pouringABottleStraightIntoATubeIsStillOutOfOrder() {
    Action pour = new Action(ActionKind.ADD, "water_bottle-1", "test_tube-1", 1, null, "");

    assertEquals("Add the NaOH first.", new OrderRule().check(labWithBottles(), pour));
  }
}
