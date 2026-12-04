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
import entity.Vessel;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.function.BiPredicate;
import usecase.LabDataAccessInterface;
import usecase.LabStateMapper;

/**
 * Puts an item away, off the bench, so the fume hood doesn't fill up (the lab manual's B5 tip:
 * "clean up any glassware you no longer need"). Only empty, loose items go: the fume hood's
 * equipment, the reagent bottles and the unknown stay, and anything still holding something,
 * set up with other equipment, or still needed by a later step is refused.
 * Undo brings the item back. Putting something away isn't a lab action, so it is not recorded
 * and can't set a mistake or finish a step.
 */
public class RemoveItemInteractor implements RemoveItemInputBoundary {

  /**
   * What is never put away: the fume hood's own equipment, the reagent bottles (HCl, NaOH,
   * water, ether) and the unknown sample's vial.
   */
  private static final Set<ItemType> FIXED = Set.of(ItemType.SCALE, ItemType.VACUUM_TAP,
      ItemType.MELTING_POINT_APP, ItemType.IR_SPECTROMETER, ItemType.DROPPER,
      ItemType.SOLVENT_BOTTLE, ItemType.VIAL);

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
   *     student stuck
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
    String refusal = whyItStays(bench, item);
    if (refusal == null && stillNeeded.test(lab, item)) {
      refusal = "You'll still need that.";
    }
    if (refusal != null) {
      presenter.prepareFailView(refusal);
      return;
    }
    dataAccess.pushSnapshot();                    // before changing anything, so Undo can go back
    letGo(bench, item.getId());
    bench.removeItem(item.getId());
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
    if (FIXED.contains(item.getType())) {
      return "That stays in the fume hood.";
    }
    if (isSetUp(bench, item)) {
      return "That's part of the filtration setup. Take it apart first.";
    }
    if (item instanceof Vessel && !((Vessel) item).getMixture().getLayers().isEmpty()) {
      return "Empty it first.";
    }
    return null;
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
