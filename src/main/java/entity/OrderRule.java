package entity;

/**
 * Catches an action the current step doesn't call for, such as adding a reagent a later step
 * adds. The hint is the current step's own hint, which says what to do now.
 *
 * <p>Topping up a graduated cylinder from a water or ether bottle is never out of order: a
 * cylinder can run low before B3 or B4, and refilling it is the obvious fix. Pouring the wrong
 * solvent in is still caught by {@link EtherInWaterCylinderRule}.
 */
public final class OrderRule implements MistakeRule {

  @Override
  public String check(Lab lab, Action action) {
    if (isTopUp(lab, action)) {
      return null;
    }
    LabStep step = lab.currentStep();
    return step.expects(action) ? null : step.getHint();
  }

  // A solvent bottle poured into a graduated cylinder.
  private static boolean isTopUp(Lab lab, Action action) {
    if (action.getKind() != ActionKind.ADD) {
      return false;
    }
    LabItem source = lab.getBench().getItem(action.getSourceId());
    LabItem target = lab.getBench().getItem(action.getTargetId());
    return source != null && source.getType() == ItemType.SOLVENT_BOTTLE
        && target != null && target.getType() == ItemType.GRADUATED_CYLINDER;
  }
}
