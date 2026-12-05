package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests B1's stirring: 5 stirs of the test tube with the drug out as a solid.
 */
class StirStepTest {
  private final StirStep step = new StirStep(0, 5, action -> true);
  private final Lab lab = new Lab(List.of(step), new Bench(),
      new UnknownSample('A', ApiType.ASPIRIN));
  private final Vessel tube =
      new Vessel("test_tube-1", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);

  StirStepTest() {
    lab.getBench().addItem(tube, new Vec2(0, 0));
    tube.getMixture().add(Substances.WATER, 3);
  }

  private void stirWithTheDrugOut(int times) {
    tube.getMixture().add(Substances.ASPIRIN, 0.150);    // no base, so it stays a solid
    for (int i = 0; i < times; i++) {
      tube.stir();
    }
  }

  @Test
  void itsGoalIsTheStirsItAsksFor() {
    assertEquals(5, step.stirGoal());
    assertEquals(5, new MultiPartStep(0, "B1", "", "", List.of(), false,
        List.of(new CheckStep(0, "", "", "", List.of(), false, l -> true, a -> true), step))
        .stirGoal());                                      // a multi-part step passes it on
    assertEquals(0, new MixStep(ItemType.CONICAL_TUBE, 30).stirGoal());   // others don't stir
  }

  @Test
  void fiveStirsWithTheDrugOutCompleteIt() {
    stirWithTheDrugOut(5);
    assertTrue(StirStep.bringsDrugOut(tube));
    assertTrue(step.isComplete(lab));
  }

  @Test
  void fourStirsDoNot() {
    stirWithTheDrugOut(4);
    assertFalse(step.isComplete(lab));
  }

  @Test
  void withNoSolidAStirWouldNotCount() {
    // water with nothing out of it: UseItemInteractor asks this before counting a stir, so
    // the step itself only compares the count
    assertFalse(StirStep.bringsDrugOut(tube));
  }
}
