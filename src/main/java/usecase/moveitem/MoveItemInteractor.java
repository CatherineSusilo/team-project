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

  // A4: how far from the scale's centre an item can be dropped and still go on it, so dropping
  // it on top of the scale counts, not just over the middle
  private static final double SCALE_REACH = 100;
  // How far above the scale's centre an item sits once it's on it, so it rests on the pan
  private static final double ON_SCALE_RISE = 80;
  private static final double GLASS_ON_SCALE_RISE = 39;   // the watch glass is flat (B5, B6)
  private static final double TUBE_ON_SCALE_RISE = 87;
  // How far above the beaker's centre a tube sits once it's in it, so its tip is at the bottom
  private static final double TUBE_IN_BEAKER_RISE = 15;
  // B2: where a clamped flask sits from the stand's centre, so its neck is in the clamp's jaws
  private static final double FLASK_IN_CLAMP_RIGHT = 23;
  private static final double FLASK_IN_CLAMP_DOWN = 28;
  // B2: how far above the flask's centre the funnel sits, with its stem in the flask's mouth,
  // and how far from there it can be dropped and still go on
  private static final double FUNNEL_ON_FLASK_RISE = 83;
  private static final double FUNNEL_REACH = 100;
  // B2: how far from the ice bath's centre a tube or cylinder can be and still be in it, where
  // it sits in the bath, and the three places side by side it can sit in
  private static final double BATH_REACH = 85;
  private static final double IN_BATH_RISE = 19;
  private static final double[] BATH_SLOTS = {-60, 0, 60};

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
    Vec2 before = item.getPosition();
    item.setPosition(new Vec2(in.getX(), in.getY()));
    // what it holds comes with it (the tube in the beaker, the flask in the clamp, ...)
    carryAlong(lab.getBench(), item, in.getX() - before.getX(), in.getY() - before.getY());
    String nearId = null;
    for (LabItem other : lab.getBench().getItems()) {
      if (other != item && item.isNear(other)) {
        nearId = other.getId();
        break;
      }
    }
    updatePlacements(lab.getBench(), item);
    lineUp(lab.getBench());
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
        if (within(item, bath, BATH_REACH)) {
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
      if (flask.getFunnelId() != null && (funnel == null || !within(funnel, flask, FUNNEL_REACH))) {
        flask.removeFunnel();
      }
      if (flask.getFunnelId() == null) {
        for (LabItem other : bench.getItems()) {
          if (other.getType() == ItemType.BUCHNER_FUNNEL && within(other, flask, FUNNEL_REACH)) {
            flask.placeFunnel(other.getId());
            break;
          }
        }
      }
    }
  }

  // A4: a tube dropped by a beaker goes in it, and a vessel dropped by the scale goes on it.
  // Moving an item away takes it off the scale / out of the beaker again.
  private static void updatePlacements(Bench bench, LabItem item) {
    refreshFiltration(bench);
    refreshIceBath(bench);
    sitInBath(bench, item);
    for (LabItem other : bench.getItems()) {
      if (other instanceof Scale && item.getId().equals(((Scale) other).getPlacedId())
          && !onScale(item, other)) {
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
          && (item.isNear(other) || onScaleUnder(bench, item, other))) {
        ((Vessel) other).hold(item.getId()); // the beaker comes first: tube in beaker
        item.setPosition(new Vec2(other.getPosition().getX(),
            other.getPosition().getY() - TUBE_IN_BEAKER_RISE));
        return;
      }
    }
    for (LabItem other : bench.getItems()) {
      if (other instanceof Scale && onScale(item, other) && isFree((Scale) other, item)) {
        ((Scale) other).place(item.getId());
        item.setPosition(new Vec2(other.getPosition().getX(),
            other.getPosition().getY() - riseOnScale(item)));
        return;
      }
    }
  }

  // Whether an item is close enough to the scale to be on it (see SCALE_REACH).
  private static boolean onScale(LabItem item, LabItem scale) {
    return within(item, scale, SCALE_REACH);
  }

  // Whether the scale is empty (or already has this item), so an item dropped near it doesn't
  // push off what's being weighed (the funnel dropped by the watch glass in B6, say).
  private static boolean isFree(Scale scale, LabItem item) {
    return scale.getPlacedId() == null || scale.getPlacedId().equals(item.getId());
  }

  // Whether two items' centres are at most this far apart.
  private static boolean within(LabItem item, LabItem other, double distance) {
    return Math.hypot(item.getPosition().getX() - other.getPosition().getX(),
        item.getPosition().getY() - other.getPosition().getY()) <= distance;
  }

  // Whether the item was dropped on the scale this beaker sits on, so a tube dropped there goes
  // into the beaker rather than onto the scale beside it.
  private static boolean onScaleUnder(Bench bench, LabItem item, LabItem beaker) {
    for (LabItem other : bench.getItems()) {
      if (other instanceof Scale && beaker.getId().equals(((Scale) other).getPlacedId())
          && onScale(item, other)) {
        return true;
      }
    }
    return false;
  }

  // How high an item sits on the scale: its bottom rests on the pan.
  private static double riseOnScale(LabItem item) {
    if (item.getType() == ItemType.WATCH_GLASS) {
      return GLASS_ON_SCALE_RISE;
    }
    if (item.getType() == ItemType.CONICAL_TUBE) {
      return TUBE_ON_SCALE_RISE;
    }
    return ON_SCALE_RISE;
  }

  // Moves what an item holds along with it: the beaker on the scale, the tube in the beaker,
  // the flask in the clamp, the funnel on the flask and what's in the ice bath.
  private static void carryAlong(Bench bench, LabItem item, double dx, double dy) {
    for (LabItem held : heldBy(bench, item)) {
      held.setPosition(new Vec2(held.getPosition().getX() + dx, held.getPosition().getY() + dy));
      carryAlong(bench, held, dx, dy);
    }
  }

  // The items this one holds or has on it.
  private static java.util.List<LabItem> heldBy(Bench bench, LabItem item) {
    java.util.List<LabItem> held = new java.util.ArrayList<>();
    String id = null;
    if (item instanceof Scale) {
      id = ((Scale) item).getPlacedId();
    } else if (item instanceof ClampStand) {
      id = ((ClampStand) item).getFlaskId();
    } else if (item instanceof FiltrationFlask) {
      id = ((FiltrationFlask) item).getFunnelId();
    } else if (item instanceof Vessel) {
      id = ((Vessel) item).getHoldingId();
    }
    if (id != null && bench.getItem(id) != null) {
      held.add(bench.getItem(id));
    }
    if (item instanceof IceBath) {
      for (LabItem other : bench.getItems()) {
        if (((IceBath) item).isImmersed(other.getId())) {
          held.add(other);
        }
      }
    }
    return held;
  }

  // Puts everything that sits on or in something exactly in place: on the scale's pan, in the
  // beaker, in the clamp's jaws and on the flask, whichever was moved.
  private static void lineUp(Bench bench) {
    for (LabItem item : bench.getItems()) {
      if (item instanceof Scale) {
        LabItem placed = bench.getItem(((Scale) item).getPlacedId());
        if (placed != null) {
          placed.setPosition(above(item, riseOnScale(placed)));
        }
      }
    }
    for (LabItem item : bench.getItems()) {
      if (item.getType() == ItemType.BEAKER) {
        LabItem tube = bench.getItem(((Vessel) item).getHoldingId());
        if (tube != null) {
          tube.setPosition(above(item, TUBE_IN_BEAKER_RISE));
        }
      }
      if (item instanceof ClampStand) {
        LabItem flask = bench.getItem(((ClampStand) item).getFlaskId());
        if (flask != null) {
          flask.setPosition(new Vec2(item.getPosition().getX() + FLASK_IN_CLAMP_RIGHT,
              item.getPosition().getY() + FLASK_IN_CLAMP_DOWN));
        }
      }
    }
    for (LabItem item : bench.getItems()) {
      if (item instanceof FiltrationFlask) {
        LabItem funnel = bench.getItem(((FiltrationFlask) item).getFunnelId());
        if (funnel != null) {
          funnel.setPosition(above(item, FUNNEL_ON_FLASK_RISE));
        }
      }
    }
  }

  // B2: a tube or cylinder just put in the ice bath goes into the nearest of its three places.
  private static void sitInBath(Bench bench, LabItem item) {
    for (LabItem other : bench.getItems()) {
      if (other instanceof IceBath && ((IceBath) other).isImmersed(item.getId())) {
        double best = BATH_SLOTS[0];
        for (double slot : BATH_SLOTS) {
          double here = other.getPosition().getX() + slot;
          double bestX = other.getPosition().getX() + best;
          if (Math.abs(item.getPosition().getX() - here)
              < Math.abs(item.getPosition().getX() - bestX)) {
            best = slot;
          }
        }
        item.setPosition(new Vec2(other.getPosition().getX() + best,
            other.getPosition().getY() - IN_BATH_RISE));
        return;
      }
    }
  }

  // The point this far straight above an item's centre.
  private static Vec2 above(LabItem item, double rise) {
    return new Vec2(item.getPosition().getX(), item.getPosition().getY() - rise);
  }
}
