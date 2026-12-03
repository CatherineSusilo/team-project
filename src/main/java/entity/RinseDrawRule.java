package entity;

import java.util.Locale;

/**
 * Catches drawing far more ether than the B4 rinse needs. The rinse is only 2-3 drops, and the
 * lab manual cools just ~1 mL of ether for it (B2), so a pipette with more than that is a sign
 * the student is about to pour too much over the product.
 */
public final class RinseDrawRule implements MistakeRule {

  /** The most ether worth drawing for the rinse, in mL: what the manual cools in B2. */
  static final double MOST_ML = 1.0;

  private final int rinseStep;

  /**
   * Creates the rule.
   *
   * @param rinseStep the index of the ether rinse step (B4)
   */
  public RinseDrawRule(int rinseStep) {
    this.rinseStep = rinseStep;
  }

  @Override
  public String check(Lab lab, Action action) {
    if (lab.getCurrentIndex() != rinseStep
        || action.getKind() != ActionKind.ADD && action.getKind() != ActionKind.MOVE_LIQUID) {
      return null;
    }
    LabItem target = lab.getBench().getItem(action.getTargetId());
    if (!(target instanceof PasteurPipette)) {
      return null;                                 // only drawing up is checked here
    }
    double ether = 0;
    for (Layer layer : ((PasteurPipette) target).getMixture().getLayers()) {
      if (layer.getPhase() == Phase.ORGANIC) {
        ether += layer.getVolume();
      }
    }
    if (ether <= MOST_ML + 1e-9) {
      return null;
    }
    return String.format(Locale.ROOT, "You only need 2-3 drops. Undo and draw up about %.1f mL "
        + "of ether.", MOST_ML / 2);
  }
}
