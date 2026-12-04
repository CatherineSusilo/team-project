package usecase.removeitem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data.InMemoryLabDataAccessObject;
import data.Lab3Definition;
import entity.ApiType;
import entity.Bench;
import entity.BuchnerFunnel;
import entity.ClampStand;
import entity.FiltrationFlask;
import entity.IceBath;
import entity.IrSpectrometer;
import entity.ItemTemplates;
import entity.ItemType;
import entity.Lab;
import entity.LabItem;
import entity.MeltingPointApp;
import entity.PasteurPipette;
import entity.Scale;
import entity.StepStatus;
import entity.StockBottle;
import entity.Substances;
import entity.TemplateItem;
import entity.UnknownSample;
import entity.VacuumTap;
import entity.Vec2;
import entity.Vessel;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.BiPredicate;
import org.junit.jupiter.api.Test;
import usecase.LabDataAccessInterface;
import usecase.LabStateData;

class RemoveItemInteractorTest {

  private static final Vec2 HERE = new Vec2(100, 100);

  private static final class FakeDataAccess implements LabDataAccessInterface {
    private final Lab lab = Lab3Definition.create(new UnknownSample('A', ApiType.ASPIRIN));
    private int saves;
    private int snapshots;
    private boolean failSaves;

    @Override
    public Lab getLab() {
      return lab;
    }

    @Override
    public void saveLab(Lab saved) {
      saves++;
      if (failSaves) {
        throw new UncheckedIOException(new IOException("disk full"));
      }
    }

    @Override
    public void pushSnapshot() {
      snapshots++;
    }

    @Override
    public boolean popSnapshot() {
      return false;
    }

    @Override
    public void markStepStart(int index) {
    }

    @Override
    public boolean rewindToStepStart(int index) {
      return false;
    }
  }

  private static final class RecordingPresenter implements RemoveItemOutputBoundary {
    private LabStateData state;
    private String error;

    @Override
    public void prepareSuccessView(RemoveItemOutputData out) {
      state = out.getState();
    }

    @Override
    public void prepareFailView(String message) {
      error = message;
    }
  }

  private final FakeDataAccess dataAccess = new FakeDataAccess();
  private final RecordingPresenter presenter = new RecordingPresenter();
  private final Bench bench = dataAccess.getLab().getBench();
  // nothing is needed later unless a test says so (Lab3DefinitionStillNeededTest covers Lab 3's)
  private BiPredicate<Lab, LabItem> stillNeeded = (lab, item) -> false;

  private <T extends LabItem> T put(T item) {
    bench.addItem(item, HERE);
    return item;
  }

  private void putAway(String id) {
    new RemoveItemInteractor(dataAccess, presenter, stillNeeded)
        .execute(new RemoveItemInputData(id));
  }

  private boolean onBench(String id) {
    return bench.getItem(id) != null;
  }

  @Test
  void anEmptyUsedPipetteIsPutAwayAndSaved() {
    PasteurPipette pipette = put(new PasteurPipette("pipette-9", HERE));
    pipette.getMixture().add(Substances.ETHER, 1);
    pipette.getMixture().drawFromBottom(1);               // used, then emptied

    putAway("pipette-9");

    assertNull(presenter.error);
    assertFalse(onBench("pipette-9"));
    assertNotNull(presenter.state);
    assertTrue(presenter.state.getItems().stream().noneMatch(i -> i.getId().equals("pipette-9")));
    assertEquals(1, dataAccess.saves);
  }

  @Test
  void somethingALaterStepNeedsStays() {
    put(new Vessel("test_tube-9", ItemType.TEST_TUBE, HERE, 15, 8));   // empty, but needed
    stillNeeded = (lab, item) -> item.getId().equals("test_tube-9");

    putAway("test_tube-9");

    assertEquals("You'll still need that.", presenter.error);
    assertTrue(onBench("test_tube-9"));
    assertEquals(0, dataAccess.snapshots);
  }

  @Test
  void aSnapshotIsTakenFirstSoUndoCanBringItBack() {
    put(new PasteurPipette("pipette-9", HERE));

    putAway("pipette-9");

    assertEquals(1, dataAccess.snapshots);
  }

  @Test
  void undoReallyBringsItBack() {
    InMemoryLabDataAccessObject real = new InMemoryLabDataAccessObject();
    real.getLab().getBench().addItem(new PasteurPipette("pipette-9", HERE), HERE);

    new RemoveItemInteractor(real, presenter, stillNeeded)
        .execute(new RemoveItemInputData("pipette-9"));
    assertNull(real.getLab().getBench().getItem("pipette-9"));
    assertTrue(real.popSnapshot());                       // what Undo does

    assertNotNull(real.getLab().getBench().getItem("pipette-9"));
  }

  @Test
  void anythingStillHoldingSomethingMustBeEmptiedFirst() {
    Vessel tube = put(new Vessel("test_tube-9", ItemType.TEST_TUBE, HERE, 15, 8));
    tube.getMixture().add(Substances.WATER, 2);
    PasteurPipette pipette = put(new PasteurPipette("pipette-9", HERE));
    pipette.getMixture().add(Substances.ETHER, 0.5);

    putAway("test_tube-9");
    assertEquals("Empty it first.", presenter.error);
    putAway("pipette-9");
    assertEquals("Empty it first.", presenter.error);

    assertTrue(onBench("test_tube-9"));
    assertTrue(onBench("pipette-9"));
    assertEquals(0, dataAccess.snapshots);              // nothing changed, so nothing to undo
    assertEquals(0, dataAccess.saves);
  }

  @Test
  void justPowderCountsAsSomethingInIt() {
    Vessel glass = put(new Vessel("watch_glass-9", ItemType.WATCH_GLASS, HERE, 10, 20));
    glass.getMixture().add(Substances.ASPIRIN, 0.150);

    putAway("watch_glass-9");

    assertEquals("Empty it first.", presenter.error);
    assertTrue(onBench("watch_glass-9"));
  }

  @Test
  void theFumeHoodsOwnEquipmentStays() {
    put(new Scale("scale-9", HERE));
    put(new VacuumTap("vacuum_tap-9", HERE));
    put(new MeltingPointApp("melting_point_app-9", HERE));
    put(new IrSpectrometer("ir_spectrometer-9", HERE));

    for (String id : new String[] {"scale-9", "vacuum_tap-9", "melting_point_app-9",
        "ir_spectrometer-9"}) {
      presenter.error = null;
      putAway(id);
      assertEquals("That stays in the fume hood.", presenter.error, id);
      assertTrue(onBench(id), id);
    }
  }

  @Test
  void theReagentBottlesAndTheUnknownStay() {
    put(new StockBottle("hcl_bottle-9", ItemType.DROPPER, HERE, Substances.HCL));
    put(new StockBottle("ether_bottle-9", ItemType.SOLVENT_BOTTLE, HERE, Substances.ETHER));
    put(new TemplateItem("unknown_vial-9", ItemTemplates.find("unknown_vial").orElseThrow(),
        HERE));

    for (String id : new String[] {"hcl_bottle-9", "ether_bottle-9", "unknown_vial-9"}) {
      presenter.error = null;
      putAway(id);
      assertEquals("That stays in the fume hood.", presenter.error, id);
      assertTrue(onBench(id), id);
    }
  }

  @Test
  void theFiltrationSetupHasToBeTakenApartFirst() {
    ClampStand stand = put(new ClampStand("clamp_stand-9", HERE));
    FiltrationFlask flask = put(new FiltrationFlask("filtration_flask-9", HERE, 250, 150));
    put(new BuchnerFunnel("buchner_funnel-9", HERE, 10, 60));
    stand.clamp(flask);
    flask.placeFunnel("buchner_funnel-9");

    for (String id : new String[] {"clamp_stand-9", "filtration_flask-9", "buchner_funnel-9"}) {
      presenter.error = null;
      putAway(id);
      assertEquals("That's part of the filtration setup. Take it apart first.", presenter.error,
          id);
      assertTrue(onBench(id), id);
    }
  }

  @Test
  void aLooseEmptyFlaskOrStandCanGo() {
    put(new ClampStand("clamp_stand-9", HERE));
    put(new FiltrationFlask("filtration_flask-9", HERE, 250, 150));

    putAway("clamp_stand-9");
    putAway("filtration_flask-9");

    assertNull(presenter.error);
    assertFalse(onBench("clamp_stand-9"));
    assertFalse(onBench("filtration_flask-9"));
  }

  @Test
  void anEmptyTubeInTheIceBathIsTakenOutOfItToo() {
    IceBath bath = put(new IceBath("ice_bath-9", HERE));
    Vessel tube = put(new Vessel("test_tube-9", ItemType.TEST_TUBE, HERE, 15, 8));
    bath.immerse(tube);

    putAway("test_tube-9");

    assertFalse(onBench("test_tube-9"));
    assertFalse(bath.isImmersed("test_tube-9"));          // no leftover id in the bath
  }

  @Test
  void theScaleAndBeakerLetGoOfIt() {
    // A4: the empty tube sits in a beaker on the scale; putting them away mustn't leave the
    // scale weighing a missing item or the beaker holding one
    Scale scale = put(new Scale("scale-9", HERE));
    Vessel beaker = put(new Vessel("beaker-9", ItemType.BEAKER, HERE, 50, 25));
    put(new Vessel("conical_tube-9", ItemType.CONICAL_TUBE, HERE, 15, 6));
    beaker.hold("conical_tube-9");
    scale.place("beaker-9");

    putAway("conical_tube-9");
    assertNull(beaker.getHoldingId());
    putAway("beaker-9");
    assertNull(scale.getPlacedId());
  }

  @Test
  void somethingNotOnTheBenchIsTurnedDown() {
    putAway("pipette-404");

    assertEquals("That isn't on the bench.", presenter.error);
    assertEquals(0, dataAccess.snapshots);
  }

  @Test
  void puttingAwayIsNotALabActionSoItSetsNoMistake() {
    put(new PasteurPipette("pipette-9", HERE));

    putAway("pipette-9");

    assertFalse(dataAccess.getLab().status() == StepStatus.MISTAKE);
  }

  @Test
  void aFailedSaveStillPutsItAwayButSaysSo() {
    put(new PasteurPipette("pipette-9", HERE));
    dataAccess.failSaves = true;

    putAway("pipette-9");

    assertFalse(onBench("pipette-9"));
    assertEquals("Done, but your progress couldn't be saved.", presenter.error);
  }
}
