package entity;

/**
 * Catches pouring onto the Büchner funnel before the filter paper is in (B3). With no paper the
 * solid runs straight through into the flask with the liquid, so none of it is collected.
 */
public final class FilterPaperRule implements MistakeRule {

  @Override
  public String check(Lab lab, Action action) {
    if (action.getKind() != ActionKind.MOVE_LIQUID && action.getKind() != ActionKind.ADD) {
      return null;
    }
    LabItem target = lab.getBench().getItem(action.getTargetId());
    if (target instanceof BuchnerFunnel && !((BuchnerFunnel) target).hasPaper()) {
      return "There's no filter paper, so the solid went through. Undo and add the paper first.";
    }
    return null;
  }
}
