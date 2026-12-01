package entity;

/**
 * Catches the ether rinse (B4) done with a pipette left over from an earlier step. The lab
 * manual says to use a new, dry pipette: an old one can still hold water or the wrong solvent,
 * which would dissolve some of the product on the funnel. A pipette taken out during the
 * rinse step is fine, and so is drawing ether into it again during that step.
 */
public final class NewPipetteRule implements MistakeRule {
  private final int rinseStep;

  /**
   * Creates the rule.
   *
   * @param rinseStep the index of the ether rinse step (B4)
   */
  public NewPipetteRule(int rinseStep) {
    this.rinseStep = rinseStep;
  }

  @Override
  public String check(Lab lab, Action action) {
    if (lab.getCurrentIndex() != rinseStep
        || action.getKind() != ActionKind.MOVE_LIQUID && action.getKind() != ActionKind.ADD) {
      return null;
    }
    if (isOldPipette(lab, action.getSourceId()) || isOldPipette(lab, action.getTargetId())) {
      return "Use a new, dry pipette.";
    }
    return null;
  }

  private boolean isOldPipette(Lab lab, String itemId) {
    LabItem item = lab.getBench().getItem(itemId);
    return item instanceof PasteurPipette && ((PasteurPipette) item).wasUsedBefore(rinseStep);
  }
}
