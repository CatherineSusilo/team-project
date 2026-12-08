package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import adapter.controller.MoveItemController;
import adapter.controller.NavigateStepController;
import adapter.controller.SpawnItemController;
import adapter.presenter.MoveItemPresenter;
import adapter.presenter.NavigateStepPresenter;
import adapter.presenter.SpawnItemPresenter;
import adapter.viewmodel.LabViewModel;
import data.InMemoryLabDataAccessObject;
import entity.Bench;
import entity.CheckStep;
import entity.ItemFactory;
import entity.Lab;
import entity.LabStep;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import usecase.LabStateMapper;
import usecase.moveitem.MoveItemInteractor;
import usecase.navigatestep.NavigateStepInteractor;
import usecase.spawnitem.SpawnItemInteractor;

/** The module ends from the last step (B8): by Continue or by Skip IR. */
class LabViewEndTest {

  private final InMemoryLabDataAccessObject dataAccess = new InMemoryLabDataAccessObject();
  private final LabViewModel viewModel = new LabViewModel();
  private int exits;

  /** A lab of steps that are always done, standing on step {@code index}. */
  private LabView buildAt(int index) {
    List<LabStep> steps = new ArrayList<>();
    for (int i = 0; i < 17; i++) {
      steps.add(new CheckStep(i, "Step " + i, "do it", "hint", List.of(), false, lab -> true,
          action -> true));
    }
    Lab lab = new Lab(steps, new Bench(), dataAccess.getLab().getUnknown());
    for (int i = 0; i < index; i++) {
      lab.advance();
    }
    dataAccess.saveLab(lab);
    viewModel.setState(LabStateMapper.from(lab));
    LabView view = new LabView(viewModel,
        new NavigateStepController(
            new NavigateStepInteractor(dataAccess, new NavigateStepPresenter(viewModel))),
        new SpawnItemController(new SpawnItemInteractor(dataAccess,
            new SpawnItemPresenter(viewModel), new ItemFactory())),
        new MoveItemController(
            new MoveItemInteractor(dataAccess, new MoveItemPresenter(viewModel))));
    view.setOnExit(() -> exits++);
    return view;
  }

  private static void collect(Container root, List<Component> found) {
    for (Component child : root.getComponents()) {
      found.add(child);
      if (child instanceof Container) {
        collect((Container) child, found);
      }
    }
  }

  private static NavBar nav(Container root) {
    List<Component> all = new ArrayList<>();
    collect(root, all);
    return (NavBar) all.stream().filter(NavBar.class::isInstance).findFirst().orElseThrow();
  }

  private static AbstractButton button(Container root, String text) {
    List<Component> all = new ArrayList<>();
    collect(root, all);
    return (AbstractButton) all.stream()
        .filter(c -> c instanceof AbstractButton && text.equals(((AbstractButton) c).getText()))
        .findFirst().orElseThrow();
  }

  private static boolean hasText(Container root, String text) {
    List<Component> all = new ArrayList<>();
    collect(root, all);
    return all.stream().anyMatch(c -> c instanceof JLabel && text.equals(((JLabel) c).getText()));
  }

  private static void onEdt(Runnable action) throws Exception {
    SwingUtilities.invokeAndWait(action);
  }

  @Test
  void skipIrIsOnlyOnTheLastStep() throws Exception {
    onEdt(() -> {
      assertFalse(nav(buildAt(0)).getSkipButton().isVisible());
      assertTrue(nav(buildAt(16)).getSkipButton().isVisible());
    });
  }

  @Test
  void skipIrShowsTheEndScreenWithTheResult() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(16);
      nav(view).getSkipButton().doClick();

      assertTrue(view.isEndShowing());
      assertTrue(hasText(view, "Module Complete!"));
      assertTrue(hasText(view, "Your unknown was batch " + viewModel.getBatch() + "."));
      assertTrue(hasText(view, "Your guess didn't match."), "no guess was made");
    });
  }

  @Test
  void continueOnTheLastStepEndsTheModule() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(16);
      nav(view).getNextButton().doClick();

      assertTrue(view.isEndShowing());
      assertEquals(16, viewModel.getStepIndex(), "there's no step after the last");
    });
  }

  @Test
  void continueOnAnEarlierStepDoesNotEndTheModule() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(3);
      nav(view).getNextButton().doClick();

      assertFalse(view.isEndShowing());
      assertEquals(4, viewModel.getStepIndex());
    });
  }

  @Test
  void backToDashboardLeavesAndTheNextVisitStartsOnTheBench() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(16);
      nav(view).getSkipButton().doClick();

      button(view, "Back to dashboard").doClick();

      assertEquals(1, exits);
      assertFalse(view.isEndShowing());
    });
  }

  @Test
  void undoFromTheEndScreenGoesBackToTheBench() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(16);
      nav(view).getSkipButton().doClick();

      nav(view).getUndoButton().doClick();

      assertFalse(view.isEndShowing());
    });
  }
}
