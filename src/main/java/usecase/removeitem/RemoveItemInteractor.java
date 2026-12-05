package usecase.removeitem;

import entity.Bench;
import entity.BuchnerFunnel;
import entity.ClampStand;
import entity.FiltrationFlask;
import entity.IceBath;
import entity.ItemType;
import entity.Lab;
import entity.LabItem;
import entity.Scale;
import entity.StepStatus;
import entity.Vessel;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.function.BiPredicate;
import usecase.LabDataAccessInterface;
import usecase.LabStateMapper;

/**
 * Puts an item away, off the bench, so the fume hood doesn't fill up (the lab manual's B5 tip:
 * "clean up any glassware you no longer need"). Whatever is in it is thrown out with it, as
 * when glassware is cleaned. It is refused while a mistake is standing, for the unknown's vial,
 * for the last of each piece of equipment or reagent bottle, for anything holding something or
 * set up with other equipment, and for anything a later step still needs. This is the only
 * place these rules live: the right-click menu offers "Put away" on every item and shows the
 * reason it's refused.
 * Undo brings the item back. Putting something away isn't a lab action, so it is not recorded
 * and can't set a mistake or finish a step.
 */
public class RemoveItemInteractor implements RemoveItemInputBoundary {

  /**
   * Equipment and reagent bottles: the student takes these from the tray, so a spare one can be
   * put away, but the last of each stays on the bench.
   */
  private static final Set<ItemType> KEEP_ONE = Set.of(ItemType.SCALE, ItemType.VACUUM_TAP,
      ItemType.MELTING_POINT_APP, ItemType.IR_SPECTROMETER, ItemType.DROPPER,
      ItemType.SOLVENT_BOTTLE);

  private final LabDataAccessInterface dataAccess;
  private final RemoveItemOutputBoundary presenter;
  private final BiPredicate<Lab, LabItem> stillNeeded;

  /**
   * Creates the interactor.
   *
   * @param dataAccess where the lab is kept
   * @param presenter receives the result
   * @param stillNeeded whether the lab still needs an item in this or a later step (from the
   *     lab's definition, e.g. Lab 3's test tube until B3), so putting it away would leave the
   *     student stuck or undo their progress
   */
  public RemoveItemInteractor(LabDataAccessInterface dataAccess,
      RemoveItemOutputBoundary presenter, BiPredicate<Lab, LabItem> stillNeeded) {
    this.dataAccess = dataAccess;
    this.presenter = presenter;
    this.stillNeeded = stillNeeded;
  }

  @Override
  public void execute(RemoveItemInputData in) {
    Lab lab = dataAccess.getLab();
    Bench bench = lab.getBench();
    LabItem item = bench.getItem(in.getItemId());
    // a standing mistake is cleared by Undo; putting the item behind it away wouldn't clear it,
    // and would add an undo point in front of the mistake
    // (the mistake's own hint is kept, e.g. "Press Undo once for each extra drop")
    String refusal = lab.status() == StepStatus.MISTAKE
        ? "Undo your mistake first. " + lab.message() : whyItStays(bench, item);
    if (refusal == null && stillNeeded.test(lab, item)) {
      refusal = "You'll still need that.";
    }
    if (refusal != null) {
      presenter.prepareFailView(refusal);
      return;
    }
    dataAccess.pushSnapshot();                    // before changing anything, so Undo can go back
    letGo(bench, item.getId());
    bench.removeItem(item.getId());               // what's in it goes with it
    presenter.prepareSuccessView(new RemoveItemOutputData(LabStateMapper.from(lab)));
    try {
      dataAccess.saveLab(lab);
    } catch (UncheckedIOException e) {
      // the item is already put away; only writing the save file failed, so don't redo it
      presenter.prepareFailView("Done, but your progress couldn't be saved.");
    }
  }

  // Nothing left on the bench keeps pointing at the item, as when it's moved away (MoveItem):
  // the scale it sat on would otherwise weigh a missing item (A4's tare going negative), a
  // beaker would still "hold" it, and the ice bath would still cool it.
  private static void letGo(Bench bench, String id) {
    for (LabItem other : bench.getItems()) {
      if (other instanceof IceBath) {
        ((IceBath) other).release(id);
      }
      if (other instanceof Scale && id.equals(((Scale) other).getPlacedId())) {
        ((Scale) other).remove();
      }
      if (other instanceof Vessel && id.equals(((Vessel) other).getHoldingId())) {
        ((Vessel) other).releaseHeld();
      }
    }
  }

  // Why the item has to stay on the bench, or null if it can be put away.
  private static String whyItStays(Bench bench, LabItem item) {
    if (item == null) {
      return "That isn't on the bench.";
    }
    if (item.getType() == ItemType.VIAL) {
      return "That's your unknown. It stays in the fume hood.";
    }
    if (KEEP_ONE.contains(item.getType())
        && bench.countOf(Bench.templateIdOf(item.getId())) <= 1) {
      return "That stays in the fume hood.";
    }
    if (isSetUp(bench, item)) {
      return "That's part of the filtration setup. Take it apart first.";
    }
    if (item instanceof Scale && ((Scale) item).getPlacedId() != null) {
      return "Take off what's on it first.";
    }
    if (holdsSomething(item)) {
      return "Take out what's in it first.";
    }
    return null;
  }

  // In use as a holder: the ice bath with a tube or cylinder cooling in it (B2), or a beaker
  // holding the tube (A4). Putting it away would lose the cooling minutes or the weighing.
  private static boolean holdsSomething(LabItem item) {
    if (item instanceof IceBath) {
      return ((IceBath) item).holdsAnything();
    }
    return item instanceof Vessel && ((Vessel) item).getHoldingId() != null;
  }

  // Part of the filtration setup: a stand holding the flask, a flask on the stand or with the
  // funnel in it, or the funnel sitting in a flask.
  private static boolean isSetUp(Bench bench, LabItem item) {
    if (item instanceof ClampStand) {
      return ((ClampStand) item).getFlaskId() != null;
    }
    if (item instanceof FiltrationFlask) {
      FiltrationFlask flask = (FiltrationFlask) item;
      return flask.isClamped() || flask.getFunnelId() != null;
    }
    if (item instanceof BuchnerFunnel) {
      for (LabItem other : bench.getItems()) {
        if (other instanceof FiltrationFlask
            && item.getId().equals(((FiltrationFlask) other).getFunnelId())) {
          return true;
        }
      }
    }
    return false;
  }
}
