package view;

import adapter.controller.GuessUnknownController;
import adapter.controller.MoveItemController;
import adapter.controller.RemoveItemController;
import adapter.controller.SpawnItemController;
import adapter.controller.TransferContentsController;
import adapter.controller.UseItemController;
import adapter.viewmodel.ItemState;
import java.awt.Component;
import java.awt.Point;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;

/**
 * Turns dragging into use case calls: dropping a tray item on the bench spawns it, and
 * letting go of an item already on the bench moves it.
 */
class DragDropManager {

  private final SpawnItemController spawn;
  private final MoveItemController move;
  private BenchPanel bench;
  private String draggingTemplate;
  private TransferContentsController transfer;
  private Supplier<List<ItemState>> stateToken = () -> null;
  private Supplier<String> instruction = () -> "";
  private Supplier<String> title = () -> "";
  private TransferPrompts prompts;
  private UseItemController use;
  private GuessUnknownController guess;
  private RemoveItemController remove;
  private Runnable undo = () -> { };
  private Runnable pauseClock = () -> { };
  private Runnable resumeClock = () -> { };

  /**
   * Creates the manager.
   *
   * @param spawn puts a tray item on the bench
   * @param move moves an item on the bench
   */
  DragDropManager(SpawnItemController spawn, MoveItemController move) {
    this.spawn = spawn;
    this.move = move;
  }

  /**
   * Says which bench the drops land on.
   *
   * @param benchPanel the bench
   */
  void attach(BenchPanel benchPanel) {
    this.bench = benchPanel;
  }

  /**
   * Turns on pouring: dropping a bottle, vial or pipette on a container moves what is in it.
   *
   * @param controller moves contents between items
   * @param token the items as the lab shows them now. The list is replaced whenever the lab
   *     state is, so a transfer that went through can be told from one that was refused
   * @param instructionText the current step's instruction, which names how many drops to add
   * @param titleText the current step's title
   * @param questions how the student is asked how much
   */
  void enableTransfers(TransferContentsController controller, Supplier<List<ItemState>> token,
      Supplier<String> instructionText, Supplier<String> titleText, TransferPrompts questions) {
    this.transfer = controller;
    this.stateToken = token;
    this.instruction = instructionText;
    this.title = titleText;
    this.prompts = questions;
  }

  /**
   * Says how to undo, so the drop counter can take back the last drop.
   *
   * @param action undoes the last action, as the Undo button does
   */
  void enableUndo(Runnable action) {
    this.undo = action;
  }

  /**
   * Says how to hold the wait bar still while the drop counter is open, so nothing but drops
   * gets an Undo point there and take-one-back always takes back a drop.
   *
   * @param pause stops the wait bar's clock
   * @param resume starts it again
   */
  void pauseClockWhileDropping(Runnable pause, Runnable resume) {
    this.pauseClock = pause;
    this.resumeClock = resume;
  }

  /**
   * Turns on the right-click actions (label, cover, tare, stir, paper, vacuum).
   *
   * @param controller carries out an action on one item
   * @param questions how the student is asked for a label
   */
  void enableUse(UseItemController controller, TransferPrompts questions) {
    this.use = controller;
    this.prompts = questions;
  }

  /**
   * Turns on the drug picker of the melting point app.
   *
   * @param controller records the student's guess
   */
  void enableGuess(GuessUnknownController controller) {
    this.guess = controller;
  }

  /**
   * Turns on "Put away" in the right-click menu.
   *
   * @param controller takes an item off the bench
   */
  void enableRemove(RemoveItemController controller) {
    this.remove = controller;
  }

  /**
   * An entry of an item's right-click menu was chosen.
   *
   * @param itemId the item
   * @param action what to do to it
   */
  void useItem(String itemId, ItemActions.Action action) {
    if (ItemActions.GUESS.equals(action.getOperation())) {
      pickDrug();
      return;
    }
    if (ItemActions.PUT_AWAY.equals(action.getOperation())) {
      if (remove != null) {
        remove.execute(itemId);
      }
      return;
    }
    if (use == null) {
      return;
    }
    if ("STIR".equals(action.getOperation())) {
      stir(itemId);
      return;
    }
    String text = "";
    if (action.asksText()) {
      String typed = prompts.text("Label", "What do you write on the label?");
      if (typed == null || typed.isBlank()) {
        return;
      }
      text = typed;
    }
    use.execute(itemId, action.getOperation(), text);
  }

  private void pickDrug() {
    if (guess == null) {
      return;
    }
    String picked = prompts.choice("Which drug?",
        "Which drug do you think the unknown is?", List.of("Aspirin", "Mefenamic acid"));
    if (picked != null) {
      guess.execute("Aspirin".equals(picked) ? "ASPIRIN" : "MEFENAMIC_ACID");
    }
  }

  /**
   * A tray tile was pressed.
   *
   * @param templateId the template the tile stands for
   */
  void startTrayDrag(String templateId) {
    draggingTemplate = templateId;
  }

  /**
   * The mouse moved while holding a tray tile.
   *
   * @param source the tile
   * @param point where the mouse is, in the tile's coordinates
   */
  void trayDragged(Component source, Point point) {
    if (draggingTemplate == null) {
      return;
    }
    Point onBench = SwingUtilities.convertPoint(source, point, bench);
    bench.showGhost(draggingTemplate, bench.contains(onBench) ? onBench : null);
  }

  /**
   * A tray tile was let go.
   *
   * @param source the tile
   * @param point where the mouse is, in the tile's coordinates
   */
  void trayReleased(Component source, Point point) {
    if (draggingTemplate == null) {
      return;
    }
    Point onBench = SwingUtilities.convertPoint(source, point, bench);
    String templateId = draggingTemplate;
    draggingTemplate = null;
    bench.showGhost(null, null);
    if (bench.contains(onBench)) {
      spawn.execute(templateId, onBench.x, onBench.y);
    }
  }

  /**
   * An item on the bench was let go.
   *
   * @param itemId the item's id
   * @param x where its centre now is, horizontally
   * @param y where its centre now is, vertically
   */
  void itemMoved(String itemId, int x, int y) {
    if (tryTransfer(itemId, new Point(x, y))) {
      return;
    }
    move.execute(itemId, x, y);
  }

  // Returns true when the drop was a pour (or a cancelled one), so the item stays where it was.
  private boolean tryTransfer(String sourceId, Point point) {
    String targetId = bench.itemAt(point, sourceId);
    if (targetId == null) {
      return false;
    }
    ItemState source = bench.stateOf(sourceId);
    ItemState target = bench.stateOf(targetId);
    if (use != null && ItemActions.isStirRod(source) && "TEST_TUBE".equals(target.getType())) {
      stir(targetId);
      return true;
    }
    if (use != null && "MELTING_POINT_APP".equals(target.getType())
        && ItemActions.isSample(source)) {
      use.execute(targetId, "START", sourceId, "");
      return true;
    }
    if (transfer == null) {
      return false;
    }
    if ("BUCHNER_FUNNEL".equals(source.getType()) && "WATCH_GLASS".equals(target.getType())) {
      // B6: dropping the funnel on the watch glass scrapes all the solid off, so any amount
      // above 0 does
      send(sourceId, targetId, 1, "GRAMS");
      return true;
    }
    TransferRouter.Kind kind = TransferRouter.kindFor(source, target);
    switch (kind) {
      case SOLVENT:
        askMl("Pour " + source.getLabel() + " into " + target.getLabel(), source, target,
            TransferRouter.defaultSolventMl(target), 50);
        return true;
      case GRAMS:
        askGrams(source, target);
        return true;
      case DROPS:
        countDrops(source, target);
        return true;
      case POUR:
        askMl("Pour " + source.getLabel() + " onto the funnel", source, target,
            TransferRouter.volumeOf(source), TransferRouter.volumeOf(source));
        return true;
      case DRAW:
        draw(source, target);
        return true;
      case PIPETTE:
        usePipette(source, target);
        return true;
      default:
        return false;
    }
  }

  // A container dropped on a pipette: the amount can't be more than the pipette has room for
  // or more than the container holds (0.3 mL in a cylinder can't become a 1.5 mL draw).
  private void draw(ItemState source, ItemState pipette) {
    double holds = TransferRouter.volumeOf(pipette);
    double available = TransferRouter.volumeOf(source);
    double most = Math.min(TransferRouter.PIPETTE_ML - holds, available);
    OptionalDouble ml = prompts.draw("Draw up from " + source.getLabel(),
        TransferRouter.drawStart(instruction.get(), most), holds, available);
    if (ml.isPresent() && ml.getAsDouble() > 0) {
      send(source.getId(), pipette.getId(), ml.getAsDouble(), "ML");
    }
  }

  private void askMl(String text, ItemState source, ItemState target, double initial,
      double max) {
    OptionalDouble ml = prompts.amount(text, "mL", initial, Math.max(max, 0.5));
    if (ml.isPresent() && ml.getAsDouble() > 0) {
      send(source.getId(), target.getId(), ml.getAsDouble(), "ML");
    }
  }

  private void askGrams(ItemState source, ItemState target) {
    OptionalDouble grams = prompts.amount("Add the unknown to " + target.getLabel(), "g",
        TransferRouter.DEFAULT_GRAMS, TransferRouter.MAX_GRAMS);
    if (grams.isPresent() && grams.getAsDouble() > 0) {
      send(source.getId(), target.getId(), grams.getAsDouble(), "GRAMS");
    }
  }

  private void countDrops(ItemState source, ItemState target) {
    int goal = TransferRouter.dropGoal(instruction.get());
    // a dropper bottle has no label, so it's named by what it holds, e.g. "HCl"
    String what = source.getLabel().isEmpty() ? source.getSubstance() : source.getLabel();
    openDropCounter(what, goal, target.dropsOf(source.getSubstance()),
        () -> send(source.getId(), target.getId(), 1, "DROPS"));
  }

  private void usePipette(ItemState pipette, ItemState target) {
    double holds = TransferRouter.volumeOf(pipette);
    double available = TransferRouter.volumeOf(target);
    if (target.getType().equals("BUCHNER_FUNNEL")) {
      if (holds <= 0) {
        prompts.notice("The pipette is empty. Draw up some liquid first.");
        return;
      }
      int goal = TransferRouter.dropGoal(instruction.get());
      if (goal == 0) {
        prompts.notice("To rinse, put the water in the test tube first (pipette onto the test "
            + "tube, Dispense), then drag the test tube onto the funnel.");
        return;
      }
      openDropCounter("liquid", goal, 0,
          () -> send(pipette.getId(), target.getId(), 1, "DROPS"));
      return;
    }
    boolean canDispense = holds > 0;
    boolean canDraw = TransferRouter.isDrawable(target.getType()) && available > 0
        && holds < TransferRouter.PIPETTE_ML;
    boolean canPump = available > 0;
    if (!canDispense && !canDraw) {
      prompts.notice("The pipette is empty and there is nothing to draw up here.");
      return;
    }
    TransferPrompts.PipetteChoice choice = prompts.pipette("Pipette and "
        + target.getLabel(), canDispense, canDraw, canPump, holds, available,
        TransferRouter.pumpGoal(title.get(), instruction.get()),
        TransferRouter.drawStart(instruction.get(), TransferRouter.PIPETTE_ML));
    if (choice == null || choice.getAmount() <= 0) {
      return;
    }
    switch (choice.getMode()) {
      case DISPENSE:
        send(pipette.getId(), target.getId(), choice.getAmount(), "ML");
        break;
      case DRAW:
        send(target.getId(), pipette.getId(), choice.getAmount(), "ML");
        break;
      default:
        send(pipette.getId(), target.getId(), choice.getAmount(), "MIXES");
        break;
    }
  }

  // Stirs a tube once (B1), from the menu or the stir rod. A stir that counted makes the tube
  // wobble, so the student sees it go in. One that was refused ("There's nothing to stir yet.")
  // or didn't count (no HCl yet, which the lab explains in its message) doesn't.
  private void stir(String tubeId) {
    int before = stirsOf(tubeId);
    use.execute(tubeId, "STIR", "");
    if (stirsOf(tubeId) > before) {
      bench.wobble(tubeId);
    }
  }

  // The tube's counted stirs as the lab shows them now, or 0 if it isn't there.
  private int stirsOf(String tubeId) {
    List<ItemState> items = stateToken.get();
    if (items == null) {
      return 0;
    }
    for (ItemState item : items) {
      if (item.getId().equals(tubeId)) {
        return item.getStirs();
      }
    }
    return 0;
  }

  // Runs one transfer and says whether the lab accepted it.
  private boolean send(String sourceId, String targetId, double amount, String unit) {
    Object before = stateToken.get();
    transfer.execute(sourceId, targetId, amount, unit);
    return stateToken.get() != before;
  }

  // The drop counter, with the wait bar held still while it's open.
  private void openDropCounter(String what, int goal, int alreadyIn, BooleanSupplier addDrop) {
    pauseClock.run();
    try {
      prompts.drops(title.get(), what, goal, alreadyIn, addDrop, this::undoLast);
    } finally {
      resumeClock.run();
    }
  }

  // The drop counter's take-one-back: Undo, and whether it changed anything.
  private boolean undoLast() {
    Object before = stateToken.get();
    undo.run();
    return stateToken.get() != before;
  }
}
