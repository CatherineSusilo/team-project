package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import adapter.controller.MoveItemController;
import adapter.controller.SpawnItemController;
import adapter.controller.TransferContentsController;
import adapter.controller.UseItemController;
import adapter.presenter.TransferContentsPresenter;
import adapter.viewmodel.LabViewModel;
import data.Lab3Definition;
import entity.AcidBaseRule;
import entity.ApiType;
import entity.Bench;
import entity.BuchnerFunnel;
import entity.ChemistryEngine;
import entity.ClampStand;
import entity.FiltrationFlask;
import entity.ItemTemplates;
import entity.ItemType;
import entity.Lab;
import entity.PasteurPipette;
import entity.StockBottle;
import entity.Substances;
import entity.TemplateItem;
import entity.UnknownSample;
import entity.Vec2;
import entity.Vessel;
import java.awt.Point;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import usecase.LabDataAccessInterface;
import usecase.transfercontents.TransferContentsInteractor;

/** Dropping a bottle on a tube asks the student how much and pours it, with no real dialogs. */
class DragDropTransferTest {

  private final Lab lab = new Lab(Lab3Definition.steps(), new Bench(),
      new UnknownSample('A', ApiType.ASPIRIN));
  private final LabViewModel viewModel = new LabViewModel();
  private final DragDropManager manager = new DragDropManager(
      new SpawnItemController(null), new MoveItemController(null));
  private final BenchPanel bench = new BenchPanel(manager);
  private int dropsAsked;
  private int dropClicks;
  private int takeBacks;          // how many times the fake presses Take one back
  private int dropsTakenBack;
  private int undos;
  private boolean clockPaused;
  private int counterOpenedAt;
  private String dropping;
  private boolean pausedWhileCounting;
  private double drawAvailable = -1;            // what the draw prompt was told the source has
  private double drawInitial = -1;

  private final TransferPrompts prompts = new TransferPrompts() {
    @Override
    public OptionalDouble amount(String title, String unit, double initial, double max) {
      return OptionalDouble.of(initial);
    }

    @Override
    public OptionalDouble draw(String title, double initial, double holds, double available) {
      drawAvailable = available;
      drawInitial = initial;
      return OptionalDouble.of(initial);
    }

    @Override
    public PipetteChoice pipette(String title, boolean canDispense, boolean canDraw,
        boolean canPump, double holds, double available, int pumps, double drawStart) {
      return null;
    }

    @Override
    public void drops(String title, String what, int goal, int alreadyIn,
        BooleanSupplier addDrop, BooleanSupplier removeDrop) {
      dropsAsked++;
      counterOpenedAt = alreadyIn;
      dropping = what;
      pausedWhileCounting = clockPaused;
      for (int i = 0; i < 3; i++) {
        if (addDrop.getAsBoolean()) {
          dropClicks++;
        }
      }
      for (int i = 0; i < takeBacks; i++) {
        if (removeDrop.getAsBoolean()) {
          dropsTakenBack++;
        }
      }
    }

    @Override
    public String text(String title, String message) {
      return "water";
    }

    @Override
    public String choice(String title, String message, java.util.List<String> options) {
      return options.get(0);
    }

    @Override
    public void notice(String message) {
    }
  };

  DragDropTransferTest() {
    lab.getBench().addItem(new Vessel("conical-1", ItemType.CONICAL_TUBE, new Vec2(200, 200),
        15, 0), new Vec2(200, 200));
    lab.getBench().addItem(new StockBottle("naoh-1", ItemType.DROPPER, new Vec2(50, 50),
        Substances.NAOH), new Vec2(50, 50));
    LabDataAccessInterface access = new LabDataAccessInterface() {
      @Override
      public Lab getLab() {
        return lab;
      }

      @Override
      public void saveLab(Lab saved) {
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
    };
    TransferContentsController controller = new TransferContentsController(
        new TransferContentsInteractor(access, new TransferContentsPresenter(viewModel),
            new ChemistryEngine(List.of(new AcidBaseRule()))));
    viewModel.setState(usecase.LabStateMapper.from(lab));
    bench.showItems(viewModel.getItems());
    manager.attach(bench);
    manager.enableTransfers(controller, viewModel::getItems, viewModel::getInstruction,
        viewModel::getTitle, prompts);
  }

  /** A test tube and the stir rod on the bench, with a UseItem like the real one: an empty tube
   * is refused, and a stir only counts if it brings the drug out ({@code counts}). */
  private Vessel stirSetUp(double waterMl, boolean counts) {
    Vessel tube = new Vessel("test_tube-1", ItemType.TEST_TUBE, new Vec2(400, 300), 15, 8);
    tube.getMixture().add(Substances.WATER, waterMl);
    lab.getBench().addItem(tube, new Vec2(400, 300));
    lab.getBench().addItem(new TemplateItem("stir_rod-1",
        ItemTemplates.find("stir_rod").orElseThrow(), new Vec2(600, 300)), new Vec2(600, 300));
    viewModel.setState(usecase.LabStateMapper.from(lab));
    bench.showItems(viewModel.getItems());
    manager.enableUse(new UseItemController(in -> {
      if (tube.getMixture().totalVolume() == 0) {
        viewModel.setMessage("There's nothing to stir yet.");        // refused, nothing changes
        return;
      }
      if (counts) {
        tube.stir();
      }
      viewModel.setState(usecase.LabStateMapper.from(lab));         // went through
    }), prompts);
    return tube;
  }

  @Test
  void aStirThatCountedMakesTheTubeWobble() {
    stirSetUp(3, true);

    manager.itemMoved("stir_rod-1", 400, 300);       // the stir rod dropped on the tube

    assertTrue(bench.isWobbling("test_tube-1"));
  }

  @Test
  void aStirThatDidNotCountDoesNotWobble() {
    // before the HCl: it mixed, but the count didn't go up (the lab's message says why)
    stirSetUp(3, false);

    manager.itemMoved("stir_rod-1", 400, 300);

    assertFalse(bench.isWobbling("test_tube-1"));
  }

  @Test
  void aRefusedStirDoesNotWobble() {
    stirSetUp(0, true);

    manager.itemMoved("stir_rod-1", 400, 300);

    assertFalse(bench.isWobbling("test_tube-1"));
  }

  @Test
  void droppingTheDropperOnTheTubeCountsEachDropThatWentIn() {
    manager.itemMoved("naoh-1", 200, 200);
    assertEquals(1, dropsAsked);
    assertEquals(3, dropClicks);
    assertTrue(viewModel.getItems().stream().anyMatch(i -> i.getId().equals("conical-1")
        && !i.getLayerVolumes().isEmpty()));
  }

  @Test
  void droppingTheFunnelOnTheWatchGlassScrapesTheSolidOff() {
    ClampStand stand = new ClampStand("stand-1", new Vec2(600, 100));
    FiltrationFlask flask = new FiltrationFlask("flask-1", new Vec2(600, 100), 250, 150);
    BuchnerFunnel funnel = new BuchnerFunnel("funnel-1", new Vec2(600, 100), 10, 60);
    Vessel glass = new Vessel("glass-1", ItemType.WATCH_GLASS, new Vec2(400, 400), 10, 20);
    lab.getBench().addItem(stand, new Vec2(600, 100));
    lab.getBench().addItem(flask, new Vec2(600, 100));
    lab.getBench().addItem(funnel, new Vec2(600, 100));
    lab.getBench().addItem(glass, new Vec2(400, 400));
    stand.clamp(flask);
    flask.placeFunnel("funnel-1");
    funnel.getMixture().add(Substances.ASPIRIN, 0.150);
    funnel.advance(BuchnerFunnel.DRY_MINUTES, flask, true);   // B5: dried under vacuum
    lab.getRecord().setWatchGlassMassG(20.0);                 // B5: empty glass weighed
    viewModel.setState(usecase.LabStateMapper.from(lab));
    bench.showItems(viewModel.getItems());

    manager.itemMoved("funnel-1", 400, 400);   // a plain move would hit the null MoveItem
    assertEquals(0.150, glass.getMixture().amountOf(Substances.ASPIRIN), 1e-9);
    assertTrue(funnel.getMixture().getLayers().isEmpty());
  }

  @Test
  void takingADropBackRunsUndo() {
    // Undo shows the restored lab, so the view model's items change
    manager.enableUndo(() -> {
      undos++;
      viewModel.setState(usecase.LabStateMapper.from(lab));
    });
    takeBacks = 1;

    manager.itemMoved("naoh-1", 200, 200);

    assertEquals(1, undos);
    assertEquals(1, dropsTakenBack);
  }

  @Test
  void theWaitBarIsHeldStillOnlyWhileTheDropCounterIsOpen() {
    manager.pauseClockWhileDropping(() -> clockPaused = true, () -> clockPaused = false);

    manager.itemMoved("naoh-1", 200, 200);

    assertTrue(pausedWhileCounting);
    assertFalse(clockPaused);
  }

  @Test
  void theCounterStartsFromTheDropsAlreadyInTheTube() {
    ((Vessel) lab.getBench().getItem("conical-1")).getMixture()
        .add(Substances.NAOH, 15 * StockBottle.DROP_ML);           // 15 drops, then Done
    viewModel.setState(usecase.LabStateMapper.from(lab));
    bench.showItems(viewModel.getItems());

    manager.itemMoved("naoh-1", 200, 200);                         // opened again

    assertEquals(15, counterOpenedAt);                             // 8 more will read 23
    assertEquals("NaOH", dropping);                                // the bottle has no label
  }

  @Test
  void drawingFromACylinderIsToldHowMuchItHolds() {
    Vessel cylinder = new Vessel("cyl-1", ItemType.GRADUATED_CYLINDER, new Vec2(400, 400), 10,
        0);
    cylinder.getMixture().add(Substances.WATER, 0.3);
    lab.getBench().addItem(cylinder, new Vec2(400, 400));
    lab.getBench().addItem(new PasteurPipette("pip-1", new Vec2(600, 400)),
        new Vec2(600, 400));
    viewModel.setState(usecase.LabStateMapper.from(lab));
    bench.showItems(viewModel.getItems());

    manager.itemMoved("cyl-1", 600, 400);           // the cylinder dropped on the pipette

    assertEquals(0.3, drawAvailable, 1e-9);         // so typing 1.5 can be turned down
    assertEquals(0.3, drawInitial, 1e-9);           // and it starts at no more than that
    assertEquals(0, cylinder.getMixture().totalVolume(), 1e-9);   // all 0.3 mL drawn up
  }

  @Test
  void aTakeBackThatUndoesNothingIsNotCounted() {
    takeBacks = 1;                                  // no Undo wired up, so nothing changes

    manager.itemMoved("naoh-1", 200, 200);

    assertEquals(3, dropClicks);
    assertEquals(0, dropsTakenBack);
  }
}
