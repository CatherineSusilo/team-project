package entity;

/**
 * Catches stirring the aqueous test tube by pumping a pipette in it (B1). The test tube is
 * stirred with the glass stir rod, so the pipette never goes in to mix.
 */
public final class StirRodRule implements MistakeRule {

  @Override
  public String check(Lab lab, Action action) {
    if (action.getKind() != ActionKind.MIX) {
      return null;
    }
    LabItem source = lab.getBench().getItem(action.getSourceId());
    LabItem target = lab.getBench().getItem(action.getTargetId());
    if (source instanceof PasteurPipette && target != null
        && target.getType() == ItemType.TEST_TUBE) {
      return "Use the glass stir rod.";
    }
    return null;
  }
}
