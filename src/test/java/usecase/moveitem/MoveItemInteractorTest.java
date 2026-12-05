package usecase.moveitem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data.Lab3Definition;
import entity.ApiType;
import entity.ItemFactory;
import entity.ItemTemplates;
import entity.Lab;
import entity.Scale;
import entity.UnknownSample;
import entity.Vec2;
import entity.Vessel;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.junit.jupiter.api.Test;
import usecase.LabDataAccessInterface;
import usecase.LabStateData;

class MoveItemInteractorTest {

  private static final class FakeDataAccess implements LabDataAccessInterface {
    private final Lab lab = Lab3Definition.create(new UnknownSample('A', ApiType.ASPIRIN));
    private int saves;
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

  private static final class RecordingPresenter implements MoveItemOutputBoundary {
    private LabStateData state;
    private String error;

    @Override
    public void prepareSuccessView(MoveItemOutputData out) {
      state = out.getState();
    }

    @Override
    public void prepareFailView(String message) {
      error = message;
    }
  }

  @Test
  void movesAnItemToWhereItWasLetGoAndSaves() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    RecordingPresenter presenter = new RecordingPresenter();

    new MoveItemInteractor(dataAccess, presenter)
        .execute(new MoveItemInputData("unknown_vial-1", 400, 250));

    assertNull(presenter.error);
    assertEquals(400, dataAccess.getLab().getBench().getItem("unknown_vial-1")
        .getPosition().getX());
    assertEquals(250, presenter.state.getItems().get(0).getY());
    assertEquals(1, dataAccess.saves);
  }

  @Test
  void refusesAnItemThatIsNotOnTheBench() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    RecordingPresenter presenter = new RecordingPresenter();

    new MoveItemInteractor(dataAccess, presenter)
        .execute(new MoveItemInputData("ghost-1", 1, 1));

    assertEquals("That item isn't on the bench.", presenter.error);
    assertEquals(0, dataAccess.saves);
  }

  private static void put(Lab lab, String templateId, double x, double y) {
    String id = lab.getBench().nextId(templateId);
    lab.getBench().addItem(new ItemFactory().create(ItemTemplates.find(templateId).orElseThrow(),
        id), new Vec2(x, y));
  }

  private static void move(FakeDataAccess dataAccess, String id, double x, double y) {
    new MoveItemInteractor(dataAccess, new RecordingPresenter())
        .execute(new MoveItemInputData(id, x, y));
  }

  @Test
  void aTubeDroppedByTheBeakerGoesInItAndTheScaleAddsBothWeights() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    put(lab, "beaker", 500, 500);
    put(lab, "conical_tube", 100, 100);
    put(lab, "scale", 700, 500);
    Scale scale = (Scale) lab.getBench().getItem("scale-1");

    move(dataAccess, "beaker-1", 690, 500);
    assertEquals("30.000", scale.display(lab.getBench()));

    move(dataAccess, "conical_tube-1", 670, 500);
    assertEquals("36.000", scale.display(lab.getBench()));

    scale.tare(lab.getBench());
    assertEquals("0.000", scale.display(lab.getBench()));
  }

  @Test
  void movingAThingAwayTakesItOffTheScale() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    put(lab, "beaker", 500, 500);
    put(lab, "scale", 700, 500);
    Scale scale = (Scale) lab.getBench().getItem("scale-1");

    move(dataAccess, "beaker-1", 690, 500);
    assertEquals("beaker-1", scale.getPlacedId());

    move(dataAccess, "beaker-1", 100, 100);
    assertNull(scale.getPlacedId());
    assertEquals("0.000", scale.display(lab.getBench()));
  }

  @Test
  void movingATubeOutOfTheBeakerLetsGoOfIt() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    put(lab, "beaker", 500, 500);
    put(lab, "conical_tube", 100, 100);

    move(dataAccess, "conical_tube-1", 490, 500);
    assertEquals("conical_tube-1",
        ((Vessel) lab.getBench().getItem("beaker-1")).getHoldingId());

    move(dataAccess, "conical_tube-1", 100, 100);
    assertNull(((Vessel) lab.getBench().getItem("beaker-1")).getHoldingId());
    assertTrue(lab.getBench().getItem("conical_tube-1") != null);
  }

  @Test
  void aBeakerDroppedOnTopOfTheScaleGoesOnItAndSitsOnThePan() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    put(lab, "beaker", 100, 100);
    put(lab, "scale", 700, 500);
    Scale scale = (Scale) lab.getBench().getItem("scale-1");

    move(dataAccess, "beaker-1", 705, 410);   // dropped on top of the scale, not over its middle
    assertEquals("beaker-1", scale.getPlacedId());
    assertEquals(new Vec2(700, 420), lab.getBench().getItem("beaker-1").getPosition());
  }

  @Test
  void aTubeDroppedOnTheBeakerSitsInItAndMovesWithIt() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    put(lab, "beaker", 500, 500);
    put(lab, "conical_tube", 100, 100);
    put(lab, "scale", 700, 500);

    move(dataAccess, "conical_tube-1", 520, 470);
    assertEquals(new Vec2(500, 485), lab.getBench().getItem("conical_tube-1").getPosition());

    move(dataAccess, "beaker-1", 700, 430);    // the beaker onto the scale, with the tube in it
    assertEquals(new Vec2(700, 405), lab.getBench().getItem("conical_tube-1").getPosition());
    assertEquals("conical_tube-1",
        ((Vessel) lab.getBench().getItem("beaker-1")).getHoldingId());
    assertEquals("36.000",
        ((Scale) lab.getBench().getItem("scale-1")).display(lab.getBench()));
  }

  @Test
  void aBeakerDroppedFarFromTheScaleStaysWhereItWasLetGo() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    put(lab, "beaker", 100, 100);
    put(lab, "scale", 700, 500);

    move(dataAccess, "beaker-1", 300, 300);
    assertNull(((Scale) lab.getBench().getItem("scale-1")).getPlacedId());
    assertEquals(new Vec2(300, 300), lab.getBench().getItem("beaker-1").getPosition());
  }

  @Test
  void theFlaskSnapsIntoTheClampAndTheFunnelOntoTheFlaskAndTheStandCarriesBoth() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    put(lab, "clamp_stand", 500, 300);
    put(lab, "flask", 100, 100);
    put(lab, "funnel", 100, 400);

    move(dataAccess, "flask-1", 530, 320);
    assertEquals(new Vec2(523, 328), lab.getBench().getItem("flask-1").getPosition());
    move(dataAccess, "funnel-1", 530, 260);
    assertEquals(new Vec2(523, 245), lab.getBench().getItem("funnel-1").getPosition());

    move(dataAccess, "clamp_stand-1", 400, 300);
    assertEquals(new Vec2(423, 328), lab.getBench().getItem("flask-1").getPosition());
    assertEquals(new Vec2(423, 245), lab.getBench().getItem("funnel-1").getPosition());
  }

  @Test
  void aTubeInTheIceBathSitsInTheNearestPlace() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    put(lab, "ice_bath", 300, 300);
    put(lab, "test_tube", 100, 100);

    move(dataAccess, "test_tube-1", 350, 290);
    assertEquals(new Vec2(360, 281), lab.getBench().getItem("test_tube-1").getPosition());
  }

  @Test
  void somethingDroppedByTheScaleDoesNotPushOffWhatIsOnIt() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    put(lab, "watch_glass", 100, 100);
    put(lab, "funnel", 100, 300);
    put(lab, "scale", 500, 500);
    Scale scale = (Scale) lab.getBench().getItem("scale-1");

    move(dataAccess, "watch_glass-1", 500, 470);
    move(dataAccess, "funnel-1", 510, 440);
    assertEquals("watch_glass-1", scale.getPlacedId());
  }

  private static void spawn(Lab lab, String templateId, int x, int y) {
    String id = lab.getBench().nextId(templateId);
    lab.getBench().addItem(new ItemFactory().create(ItemTemplates.find(templateId)
        .orElseThrow(), id), new Vec2(x, y));
  }

  @Test
  void flaskByTheStandIsClampedAndFunnelByTheFlaskSitsOnIt() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    spawn(lab, "clamp_stand", 100, 100);
    spawn(lab, "flask", 400, 300);
    spawn(lab, "funnel", 500, 100);
    MoveItemInteractor mover = new MoveItemInteractor(dataAccess, new RecordingPresenter());

    mover.execute(new MoveItemInputData("flask-1", 110, 110));
    mover.execute(new MoveItemInputData("funnel-1", 120, 130));

    entity.FiltrationFlask flask =
        (entity.FiltrationFlask) lab.getBench().getItem("flask-1");
    assertTrue(flask.isClamped());
    assertEquals("funnel-1", flask.getFunnelId());
    assertTrue(flask.isAssembled());

    mover.execute(new MoveItemInputData("funnel-1", 500, 400));
    assertNull(flask.getFunnelId());
    mover.execute(new MoveItemInputData("flask-1", 400, 400));
    assertTrue(!flask.isClamped());
  }

  @Test
  void aTubeDroppedOnTheIceBathIsInItAndColdUntilItIsDraggedOut() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    Lab lab = dataAccess.getLab();
    spawn(lab, "ice_bath", 100, 100);
    spawn(lab, "test_tube", 400, 300);
    MoveItemInteractor mover = new MoveItemInteractor(dataAccess, new RecordingPresenter());

    mover.execute(new MoveItemInputData("test_tube-1", 110, 120));

    entity.IceBath bath = (entity.IceBath) lab.getBench().getItem("ice_bath-1");
    assertTrue(bath.isImmersed("test_tube-1"));
    assertTrue(((Vessel) lab.getBench().getItem("test_tube-1")).isCold());

    mover.execute(new MoveItemInputData("test_tube-1", 400, 400));
    assertTrue(!bath.isImmersed("test_tube-1"));
  }

  @Test
  void aFailedSaveStillShowsTheMoveWithAWarning() {
    FakeDataAccess dataAccess = new FakeDataAccess();
    dataAccess.failSaves = true;
    RecordingPresenter presenter = new RecordingPresenter();

    new MoveItemInteractor(dataAccess, presenter)
        .execute(new MoveItemInputData("unknown_vial-1", 400, 250));

    assertEquals(250, presenter.state.getItems().get(0).getY());
    assertEquals("Done, but your progress couldn't be saved.", presenter.error);
  }
}
