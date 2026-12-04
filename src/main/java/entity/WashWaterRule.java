package entity;

import java.util.function.Predicate;

/**
 * Catches the A9 wash water coming from the wrong place. The lab manual adds "an additional
 * ~2 mL of H2O" with the solvent pipettes from A3, so the water comes from the water cylinder:
 * not straight from the water bottle, and not out of the "aqueous" test tube, which holds the
 * drug the student just separated.
 */
public final class WashWaterRule implements MistakeRule {

  private final int washStep;
  private final Predicate<Lab> washAdded;

  /**
   * Creates the rule.
   *
   * @param washStep the index of the second wash step (A9)
   * @param washAdded whether the wash water is already in. After that, drawing from the
   *     aqueous tube is fixing an overfill at the end of A9, not using it as wash water.
   */
  public WashWaterRule(int washStep, Predicate<Lab> washAdded) {
    this.washStep = washStep;
    this.washAdded = washAdded;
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
    // drawing from the "aqueous" test tube (liquid only moves by pipette, so this is a draw)
    // before the wash water is in: that would be the drug layer used as wash water
    if (action.getKind() == ActionKind.MOVE_LIQUID && isAqueousTube(source)
        && !washAdded.test(lab)) {
      return "That's your aqueous layer, with your drug in it. Leave it in the test tube and "
          + "use the water in your water cylinder.";
    }
    return null;
  }

  // the test tube labelled "aqueous" in A2 (any case, any spaces), not just any test tube
  private static boolean isAqueousTube(LabItem item) {
    return item.getType() == ItemType.TEST_TUBE && item instanceof Vessel
        && ((Vessel) item).labelMatches("aqueous");
  }
}
