package view;

import adapter.viewmodel.ItemState;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What the student can do to an item on the bench by right-clicking it: write a label, cover it,
 * tare the scale, stir, add filter paper, turn the vacuum on or off, put it away.
 */
final class ItemActions {

  private static final Set<String> LABELLABLE = Set.of("CONICAL_TUBE", "TEST_TUBE",
      "GRADUATED_CYLINDER", "BEAKER", "WATCH_GLASS");

  /** One entry of the menu. */
  static final class Action {
    private final String text;
    private final String operation;
    private final boolean asksText;

    Action(String text, String operation, boolean asksText) {
      this.text = text;
      this.operation = operation;
      this.asksText = asksText;
    }

    String getText() {
      return text;
    }

    String getOperation() {
      return operation;
    }

    boolean asksText() {
      return asksText;
    }
  }

  /** The pseudo-operation that opens the drug picker (it is not a UseItem operation). */
  static final String GUESS = "GUESS";

  /** The pseudo-operation that puts an item away (the RemoveItem use case, not UseItem). */
  static final String PUT_AWAY = "PUT_AWAY";

  // never put away: the fume hood's own equipment, the reagent bottles and the unknown's vial
  // (the RemoveItem use case turns them down too)
  private static final Set<String> FIXED = Set.of("SCALE", "VACUUM_TAP", "MELTING_POINT_APP",
      "IR_SPECTROMETER", "DROPPER", "SOLVENT_BOTTLE", "VIAL");

  private ItemActions() {
  }

  /**
   * Lists the actions for an item.
   *
   * @param item the item that was right-clicked
   * @return its actions, empty if there is nothing to do to it
   */
  static List<Action> forItem(ItemState item) {
    List<Action> actions = new ArrayList<>();
    String type = item.getType();
    if (LABELLABLE.contains(type)) {
      actions.add(new Action("Write a label...", "LABEL", true));
    }
    if (("GRADUATED_CYLINDER".equals(type) || "BEAKER".equals(type)) && !item.isCovered()) {
      actions.add(new Action("Cover it", "COVER", false));
    }
    if ("TEST_TUBE".equals(type)) {
      actions.add(new Action("Stir once", "STIR", false));
    }
    if ("SCALE".equals(type)) {
      actions.add(new Action("Tare (zero) the scale", "TARE", false));
    }
    if ("BUCHNER_FUNNEL".equals(type)) {
      actions.add(new Action("Add filter paper", "ADD_PAPER", false));
    }
    if ("VACUUM_TAP".equals(type)) {
      actions.add(new Action("Turn the vacuum on", "VACUUM_ON", false));
      actions.add(new Action("Turn the vacuum off", "VACUUM_OFF", false));
    }
    if ("MELTING_POINT_APP".equals(type)) {
      actions.add(new Action("Pick which drug it is...", GUESS, false));
    }
    // last, so it's never clicked by accident instead of the item's own actions. Anything that
    // still holds something is turned down with "Empty it first."
    if (!FIXED.contains(type)) {
      actions.add(new Action("Put away", PUT_AWAY, false));
    }
    return actions;
  }

  /**
   * Whether the item is something that can be loaded into the melting point app.
   *
   * @param item the dragged item
   * @return true for the containers that can hold the dried solid
   */
  static boolean isSample(ItemState item) {
    return Set.of("WATCH_GLASS", "BUCHNER_FUNNEL", "CONICAL_TUBE", "TEST_TUBE")
        .contains(item.getType());
  }

  /**
   * Whether an item is the stir rod, which stirs a test tube when dropped on it.
   *
   * @param item the dragged item
   * @return true for the stir rod
   */
  static boolean isStirRod(ItemState item) {
    return "TOOL".equals(item.getType()) && item.getId().startsWith("stir_rod");
  }
}
