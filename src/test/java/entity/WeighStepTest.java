package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests weighing on the scale (B5: the empty watch glass, recorded for B6's % recovery).
 */
class WeighStepTest {
  private final WeighStep step = new WeighStep(RecordField.WATCH_GLASS, new Range(19.5, 20.5));
  private final Lab lab = new Lab(List.of(step), new Bench(),
      new UnknownSample('A', ApiType.ASPIRIN));
  private final Scale scale = new Scale("scale-1", new Vec2(0, 0));
  private final Vessel watchGlass =
      new Vessel("watch_glass-1", ItemType.WATCH_GLASS, new Vec2(0, 0), 0, 20);

  WeighStepTest() {
    lab.getBench().addItem(scale, new Vec2(0, 0));
    lab.getBench().addItem(watchGlass, new Vec2(0, 0));
  }

  @Test
  void nothingOnTheScaleIsIncomplete() {
    assertFalse(step.isComplete(lab));
  }

  /** The glass dropped on the scale (what MoveItem does: place it, then record the move). */
  private void weigh() {
    scale.place("watch_glass-1");
    lab.record(Action.move("watch_glass-1", "scale-1"));
  }

  @Test
  void theEmptyWatchGlassOnTheScaleIsComplete() {
    weigh();
    assertTrue(step.isComplete(lab));
  }

  @Test
  void itsMassIsRecorded() {
    weigh();
    assertEquals(20.0, lab.getRecord().getWatchGlassMassG(), 1e-9);   // B6 uses this
  }

  @Test
  void checkingTheStepDoesNotWriteAnything() {
    scale.place("watch_glass-1");                          // no action recorded yet
    assertFalse(step.isComplete(lab));
    assertEquals(0, lab.getRecord().getWatchGlassMassG(), 1e-9);
  }

  @Test
  void takingTheGlassOffKeepsItsMass() {
    weigh();
    scale.remove();
    lab.record(Action.move("watch_glass-1", null));
    assertTrue(step.isComplete(lab));
    assertEquals(20.0, lab.getRecord().getWatchGlassMassG(), 1e-9);
  }

  @Test
  void taredWithTheGlassOnItIsIncomplete() {
    scale.place("watch_glass-1");
    scale.tare(lab.getBench());                            // reads 0.000: not its mass
    lab.record(new Action(ActionKind.USE, "scale-1", null, 0, Operation.TARE, ""));
    assertFalse(step.isComplete(lab));
    assertEquals(0, lab.getRecord().getWatchGlassMassG(), 1e-9);
  }

  @Test
  void taringAfterTheStepIsDoneKeepsItsMass() {
    weigh();                                               // done: the mass is written down
    scale.tare(lab.getBench());
    lab.record(new Action(ActionKind.USE, "scale-1", null, 0, Operation.TARE, ""));
    assertEquals(20.0, lab.getRecord().getWatchGlassMassG(), 1e-9);   // B6 still needs it
  }

  @Test
  void movingThingsAndUsingTheScaleBelongToTheStep() {
    assertTrue(step.expects(new Action(ActionKind.MOVE, "watch_glass-1", "scale-1", 0, null,
        "")));
    assertTrue(step.expects(new Action(ActionKind.USE, "vacuum_tap-1", null, 0,
        Operation.VACUUM_ON, "")));
    assertFalse(step.expects(new Action(ActionKind.MIX, "pipette-1", "test_tube-1", 5, null,
        "")));
  }

  @Test
  void a4RecordsTheStartMass() {
    WeighStep start = new WeighStep(RecordField.START, new Range(0.190, 0.210));
    Lab a4 = new Lab(List.of(start), new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    Scale a4Scale = new Scale("scale-1", new Vec2(0, 0));
    Vessel beaker = new Vessel("beaker-1", ItemType.BEAKER, new Vec2(0, 0), 100, 30);
    Vessel conical = new Vessel("conical_tube-1", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6);
    a4.getBench().addItem(a4Scale, new Vec2(0, 0));
    a4.getBench().addItem(beaker, new Vec2(0, 0));
    a4.getBench().addItem(conical, new Vec2(0, 0));
    beaker.hold("conical_tube-1");
    a4Scale.place("beaker-1");
    a4Scale.tare(a4.getBench());
    a4.getUnknown().addTo(conical.getMixture(), 0.200);    // the scoops
    a4.record(new Action(ActionKind.MOVE_LIQUID, "unknown_vial-1", "conical_tube-1", 0.200,
        null, ""));                                         // what TransferContents records
    assertTrue(start.isComplete(a4));
    assertEquals(0.200, a4.getRecord().getStartMassG(), 1e-9);
  }

  @Test
  void scoopingTheUnknownBelongsToTheStep() {
    assertTrue(step.expects(new Action(ActionKind.MOVE_LIQUID, "unknown_vial-1",
        "conical_tube-1", 0.2, null, "")));
  }
}
