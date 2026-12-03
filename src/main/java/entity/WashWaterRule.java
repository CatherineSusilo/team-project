package entity;

/**
 * Catches the A9 wash water coming from the wrong place. The lab manual adds "an additional
 * ~2 mL of H2O" with the solvent pipettes from A3, so the water comes from the water cylinder:
 * not straight from the water bottle, and never back out of the "aqueous" test tube, which
 * holds the drug the student just separated.
 */
public final class WashWaterRule implements MistakeRule {

  private final int washStep;

  /**
   * Creates the rule.
   *
   * @param washStep the index of the second wash step (A9)
   */
  public WashWaterRule(int washStep) {
    this.washStep = washStep;
  }

  @Override
  public String check(Lab lab, Action action) {
    if (lab.getCurrentIndex() != washStep) {
      return null;
    }
    LabItem source = lab.getBench().getItem(action.getSourceId());
    if (source == null) {
      return null;
    }
    // the water bottle poured into the conical tube, or drawn straight into a pipette (topping
    // up the water cylinder from it is fine, as in any step)
    LabItem target = lab.getBench().getItem(action.getTargetId());
    if (action.getKind() == ActionKind.ADD && source instanceof StockBottle
        && ((StockBottle) source).getSubstance() == Substances.WATER && target != null
        && (target.getType() == ItemType.CONICAL_TUBE || target.getType() == ItemType.PIPETTE)) {
      return "Use the water in your water cylinder, drawn up with your water pipette.";
    }
    // drawing from the aqueous test tube: liquid only moves by pipette, so this is a draw
    if (action.getKind() == ActionKind.MOVE_LIQUID && source.getType() == ItemType.TEST_TUBE) {
      return "That's your aqueous layer, with your drug in it. Leave it in the test tube and "
          + "use the water in your water cylinder.";
    }
    return null;
  }
}
