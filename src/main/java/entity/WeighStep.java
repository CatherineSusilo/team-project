package entity;

import java.util.List;

/**
 * Weighing something on the scale and writing the result into the lab's record: the unknown
 * scooped into the tube on the tared scale in A4, and the empty watch glass in B5 (so B6 can
 * work out the % recovery), and the glass with the product in B6 (FINAL). The reading is written
 * down after each action until the step is done, and the step is done once a reading in the
 * range has been written down.
 */
public class WeighStep extends LabStep {
  private final RecordField field;
  private final Range grams;

  /**
   * Creates the part. It sits inside a {@link MultiPartStep}, which has the step's title, text
   * and tray, so the part has none of its own.
   *
   * @param field which result the reading is, e.g. WATCH_GLASS
   * @param grams the readings that count, e.g. 19.5-20.5 g for the empty watch glass
   */
  public WeighStep(RecordField field, Range grams) {
    super(0, "", "", "", List.of(), false);
    this.field = field;
    this.grams = grams;
  }

  /**
   * Writes the scale reading into the record when it is in the range, after each action (for
   * example the glass dropped on the scale). A reading out of the range clears it, so scooping
   * too much in A4 before the step is done undoes the start mass. An empty scale keeps the last
   * reading, so the watch glass can come off the scale again in B5. Once the step is done, the
   * lab stops calling this, so the reading it finished with stays put.
   *
   * @param lab the lab the action happened in
   */
  @Override
  public void onAction(Lab lab) {
    for (LabItem item : lab.getBench().getItems()) {
      if (item.getType() == ItemType.SCALE && ((Scale) item).getPlacedId() != null) {
        double reading = ((Scale) item).reading(lab.getBench());
        if (grams.contains(reading)) {
          record(lab.getRecord(), reading);
        } else {
          record(lab.getRecord(), 0);
        }
        return;
      }
    }
  }

  @Override
  public boolean isComplete(Lab lab) {
    // done once a reading in the range is written down; only looks, never writes
    return grams.contains(recorded(lab.getRecord()));
  }

  /**
   * The most unknown A4 allows in the tube, so AmountRule flags a scoop too many (even one after
   * the step is done, which no longer changes the start mass). The other weighings only read
   * the scale, so they have none.
   *
   * @return the grams range for START, otherwise null
   */
  @Override
  public Range amountRange() {
    if (field == RecordField.START) {
      return grams;
    }
    return null;
  }

  @Override
  public boolean expects(Action action) {
    // taking things out, moving them onto the scale, using an item (Tare, the vacuum tap) and
    // scooping the unknown into the tube (A4)
    return action.getKind() == ActionKind.SPAWN || action.getKind() == ActionKind.MOVE
        || action.getKind() == ActionKind.USE || action.getKind() == ActionKind.MOVE_LIQUID;
  }

  // Helper Function
  // Writes the reading into the field this step is for.
  private void record(LabRecord record, double reading) {
    switch (field) {
      case START:
        record.setStartMassG(reading);
        break;
      case WATCH_GLASS:
        record.setWatchGlassMassG(reading);
        break;
      default:
        record.setFinalMassG(reading);
        break;
    }
  }

  // Helper Function
  // The reading written down so far for this step's field (0 if none yet).
  private double recorded(LabRecord record) {
    switch (field) {
      case START:
        return record.getStartMassG();
      case WATCH_GLASS:
        return record.getWatchGlassMassG();
      default:
        return record.getFinalMassG();
    }
  }
}
