package view;

import java.util.List;
import java.util.OptionalDouble;
import java.util.function.BooleanSupplier;

/**
 * The questions the bench asks the student while pouring: how much, which pipette action, and
 * the drop-by-drop counter. A real window in the app ({@link SwingTransferPrompts}); a fake in
 * tests, so no dialog ever blocks them.
 */
interface TransferPrompts {

  /** What a pipette can do to the vessel it is dropped on. */
  enum Mode {
    /** Empty the pipette into the vessel. */
    DISPENSE,
    /** Draw liquid up from the vessel. */
    DRAW,
    /** Pump the pipette to mix the vessel. */
    PUMP
  }

  /** The student's pick in the pipette prompt. */
  final class PipetteChoice {
    private final Mode mode;
    private final double amount;

    /**
     * Creates a choice.
     *
     * @param mode what the pipette does
     * @param amount mL for dispense and draw, the number of pumps for pump
     */
    PipetteChoice(Mode mode, double amount) {
      this.mode = mode;
      this.amount = amount;
    }

    Mode getMode() {
      return mode;
    }

    double getAmount() {
      return amount;
    }
  }

  /**
   * Asks how much to move.
   *
   * @param title the prompt's title, e.g. "Pour into the cylinder"
   * @param unit what the number is, e.g. "mL" or "g"
   * @param initial the pre-filled amount
   * @param max the most it allows
   * @return the amount, or empty if the student cancelled
   */
  OptionalDouble amount(String title, String unit, double initial, double max);

  /**
   * Asks how much to draw up into a pipette from a container. Asking for more than the
   * pipette has room for, or more than the container holds, tells the student so and draws
   * nothing.
   *
   * @param title the prompt's title, e.g. "Draw up from water"
   * @param initial the pre-filled amount, in mL
   * @param holds how much the pipette holds now, in mL
   * @param available how much the container holds, in mL
   * @return the amount, or empty if the student cancelled or asked for too much
   */
  OptionalDouble draw(String title, double initial, double holds, double available);

  /**
   * Asks what the pipette should do.
   *
   * @param title the prompt's title
   * @param canDispense whether the pipette has liquid to give
   * @param canDraw whether the vessel has liquid to draw
   * @param canPump whether the vessel has liquid to mix
   * @param holds how much the pipette holds now, in mL
   * @param available how much the vessel holds, in mL
   * @param pumps the pre-filled number of pumps
   * @param drawStart the most a draw starts at, e.g. 0.5 mL when the step adds drops (B4)
   * @return the choice, or null if the student cancelled
   */
  PipetteChoice pipette(String title, boolean canDispense, boolean canDraw, boolean canPump,
      double holds, double available, int pumps, double drawStart);

  /**
   * Shows a counter with an add-a-drop button and a take-one-back button. The counter starts
   * from the drops already in the container, so it shows the total. Each add calls
   * {@code addDrop}, which says whether the drop went in; the counter only counts the ones that
   * did. Take one back calls {@code removeDrop} (an Undo of the last drop) and only works on
   * drops added in this prompt. Returns when the student is done.
   *
   * @param title the prompt's title
   * @param what what is being dropped, e.g. "NaOH"
   * @param goal how many drops the step asks for, or 0 if it does not say
   * @param alreadyIn drops of it already in the container, from earlier
   * @param addDrop adds one drop, returning false if it was refused
   * @param removeDrop takes back the last drop, returning false if nothing was undone
   */
  void drops(String title, String what, int goal, int alreadyIn, BooleanSupplier addDrop,
      BooleanSupplier removeDrop);

  /**
   * Asks for a line of text, e.g. what to write on a label.
   *
   * @param title the prompt's title
   * @param message what is being asked
   * @return the text, or null if the student cancelled
   */
  String text(String title, String message);

  /**
   * Asks the student to pick one of a few answers.
   *
   * @param title the prompt's title
   * @param message what is being asked
   * @param options the answers
   * @return the answer picked, or null if the student cancelled
   */
  String choice(String title, String message, List<String> options);

  /**
   * Tells the student something, e.g. that there is nothing to draw up.
   *
   * @param message the text
   */
  void notice(String message);
}
