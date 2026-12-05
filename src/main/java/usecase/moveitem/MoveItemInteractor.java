package usecase.moveitem;

import entity.Action;
import entity.Bench;
import entity.ClampStand;
import entity.FiltrationFlask;
import entity.IceBath;
import entity.ItemType;
import entity.Lab;
import entity.LabItem;
import entity.Scale;
import entity.Vec2;
import entity.Vessel;
import java.io.UncheckedIOException;
import usecase.LabDataAccessInterface;
import usecase.LabStateMapper;

/**
 * Moves an item to where the student let go of it.
 */
public class MoveItemInteractor implements MoveItemInputBoundary {

  private final LabDataAccessInterface dataAccess;
  private final MoveItemOutputBoundary presenter;

  /**
   * Creates the interactor.
   *
   * @param dataAccess where the lab is kept
   * @param presenter receives the result
   */
  public MoveItemInteractor(LabDataAccessInterface dataAccess,
      MoveItemOutputBoundary presenter) {
    this.dataAccess = dataAccess;
    this.presenter = presenter;
  }

  @Override
  public void execute(MoveItemInputData in) {
    Lab lab = dataAccess.getLab();
    LabItem item = lab.getBench().getItem(in.getItemId());
    if (item == null) {
      presenter.prepareFailView("That item isn't on the bench.");
      return;
    }
    item.setPosition(new Vec2(in.getX(), in.getY()));
    String nearId = null;
    for (LabItem other : lab.getBench().getItems()) {
      if (other != item && item.isNear(other)) {
        nearId = other.getId();
        break;
      }
    }
    updatePlacements(lab.getBench(), item);
    lab.record(Action.move(item.getId(), nearId));
    presenter.prepareSuccessView(new MoveItemOutputData(LabStateMapper.from(lab)));
    try {
      dataAccess.saveLab(lab);
    } catch (UncheckedIOException e) {
      // the move already happened; only writing the save file failed, so don't redo it
      presenter.prepareFailView("Done, but your progress couldn't be saved.");
    }
  }

  // B2: a test tube or cylinder dropped on the ice bath is in it (and gets cold); dragging it out
  // takes it out again. Looked at after every move.
  private static void refreshIceBath(Bench bench) {
    for (LabItem bathItem : bench.getItems()) {
      if (!(bathItem instanceof IceBath)) {
        continue;
      }
      IceBath bath = (IceBath) bathItem;
      for (LabItem item : bench.getItems()) {
        if (!canBeChilled(item)) {
          continue;
        }
        if (item.isNear(bath)) {
          bath.immerse((Vessel) item);
        } else if (bath.isImmersed(item.getId())) {
          bath.release(item.getId());
        }
      }
    }
  }

  private static boolean canBeChilled(LabItem item) {
    return item.getType() == ItemType.TEST_TUBE || item.getType() == ItemType.GRADUATED_CYLINDER
        || item.getType() == ItemType.CONICAL_TUBE;
  }

  // B2: the flask dropped by the clamp stand is clamped, and the funnel dropped by the flask sits
  // on it. Moving either away undoes it again. Looked at after every move, so it's always true.
  private static void refreshFiltration(Bench bench) {
    for (LabItem flaskItem : bench.getItems()) {
      if (!(flaskItem instanceof FiltrationFlask)) {
        continue;
      }
      FiltrationFlask flask = (FiltrationFlask) flaskItem;
      for (LabItem standItem : bench.getItems()) {
        if (!(standItem instanceof ClampStand)) {
          continue;
        }
        ClampStand stand = (ClampStand) standItem;
        boolean holdsIt = flask.getId().equals(stand.getFlaskId());
        if (holdsIt && !flask.isNear(stand)) {
          stand.release(flask);
        } else if (!holdsIt && stand.getFlaskId() == null && !flask.isClamped()
            && flask.isNear(stand)) {
          stand.clamp(flask);
        }
      }
      LabItem funnel = flask.getFunnelId() == null ? null
          : bench.getItem(flask.getFunnelId());
      if (flask.getFunnelId() != null && (funnel == null || !funnel.isNear(flask))) {
        flask.removeFunnel();
      }
      if (flask.getFunnelId() == null) {
        for (LabItem other : bench.getItems()) {
          if (other.getType() == ItemType.BUCHNER_FUNNEL && other.isNear(flask)) {
            flask.placeFunnel(other.getId());
            break;
          }
        }
      }
    }
  }

  // A4: a tube dropped by a beaker goes in it, and a vessel dropped by the scale goes on it.
  // Moving an item away takes it off the scale / out of the beaker again, and so does moving
  // the scale or beaker away from it: what was on or in it is left behind, so a scale or beaker
  // that looks empty is empty.
  private static void updatePlacements(Bench bench, LabItem item) {
    refreshFiltration(bench);
    refreshIceBath(bench);
    if (item instanceof Scale && isLeftBehind(bench, item, ((Scale) item).getPlacedId())) {
      ((Scale) item).remove();
    }
    if (item instanceof Vessel && isLeftBehind(bench, item, ((Vessel) item).getHoldingId())) {
      ((Vessel) item).releaseHeld();
    }
    for (LabItem other : bench.getItems()) {
      if (other instanceof Scale && item.getId().equals(((Scale) other).getPlacedId())
          && !item.isNear(other)) {
        ((Scale) other).remove();
      }
      if (other instanceof Vessel && item.getId().equals(((Vessel) other).getHoldingId())
          && !item.isNear(other)) {
        ((Vessel) other).releaseHeld();
      }
    }
    if (!(item instanceof Vessel)) {
      return;
    }
    for (LabItem other : bench.getItems()) {
      if (item.getType() == ItemType.CONICAL_TUBE && other.getType() == ItemType.BEAKER
          && item.isNear(other)) {
        ((Vessel) other).hold(item.getId()); // the beaker comes first: tube in beaker
        return;
      }
    }
    for (LabItem other : bench.getItems()) {
      if (other instanceof Scale && item.isNear(other)) {
        ((Scale) other).place(item.getId());
        return;
      }
    }
  }

  // Whether the item a scale or beaker had on or in it is no longer by it (or gone).
  private static boolean isLeftBehind(Bench bench, LabItem holder, String heldId) {
    if (heldId == null) {
      return false;
    }
    LabItem held = bench.getItem(heldId);
    return held == null || !held.isNear(holder);
  }
}
