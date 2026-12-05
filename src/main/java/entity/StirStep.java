package entity;

import java.util.List;
import java.util.function.Predicate;

/**
 * B1's stirring: the test tube is stirred a set number of times after the HCl, so the drug comes
 * out as a solid. Only stirs that bring the drug out count (see {@link #bringsDrugOut(Vessel)}),
 * so stirring before the HCl, or in an earlier step, doesn't count towards it.
 */
public class StirStep extends LabStep {

  private final int stirs;
  private final Predicate<Action> expected;

  /**
   * Creates the part.
   *
   * @param id the step's position in the lab, from 0
   * @param stirs how many stirs the step asks for, e.g. 5 in B1
   * @param expected true for the actions that belong to the step
   */
  public StirStep(int id, int stirs, Predicate<Action> expected) {
    super(id, "", "", "", List.of(), false);
    this.stirs = stirs;
    this.expected = expected;
  }

  /**
   * Whether the drug is out of the water as a solid in this tube, which is what a stir with the
   * HCl in does. Only such stirs count.
   *
   * @param tube the tube that was just stirred
   * @return true if the drug (aspirin or mefenamic acid) is solid in it
   */
  public static boolean bringsDrugOut(Vessel tube) {
    for (Layer layer : tube.getMixture().getLayers()) {
      if (layer.getSolids().containsKey(Substances.ASPIRIN)
          || layer.getSolids().containsKey(Substances.MEFENAMIC_ACID)) {
        return true;
      }
    }
    return false;
  }

  // A stir is only counted when it brings the drug out (UseItemInteractor checks that, once),
  // so reaching the count is enough.
  @Override
  public boolean isComplete(Lab lab) {
    for (LabItem item : lab.getBench().getItems()) {
      if (item.getType() == ItemType.TEST_TUBE && ((Vessel) item).getStirCount() >= stirs) {
        return true;
      }
    }
    return false;
  }

  @Override
  public boolean expects(Action action) {
    return expected.test(action);
  }

  @Override
  public int stirGoal() {
    return stirs;
  }
}
