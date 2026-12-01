package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import adapter.controller.AnswerCheckpointController;
import adapter.controller.MoveItemController;
import adapter.controller.NavigateStepController;
import adapter.controller.ShowCheckpointController;
import adapter.controller.SpawnItemController;
import adapter.presenter.AnswerCheckpointPresenter;
import adapter.presenter.MoveItemPresenter;
import adapter.presenter.NavigateStepPresenter;
import adapter.presenter.ShowCheckpointPresenter;
import adapter.presenter.SpawnItemPresenter;
import adapter.viewmodel.CheckpointViewModel;
import adapter.viewmodel.LabViewModel;
import data.InMemoryLabDataAccessObject;
import data.RandomChoiceOrderer;
import entity.Bench;
import entity.CheckStep;
import entity.ItemFactory;
import entity.Lab;
import entity.LabStep;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import usecase.LabStateMapper;
import usecase.answercheckpoint.AnswerCheckpointInteractor;
import usecase.moveitem.MoveItemInteractor;
import usecase.navigatestep.NavigateStepInteractor;
import usecase.showcheckpoint.ShowCheckpointInteractor;
import usecase.spawnitem.SpawnItemInteractor;

/** Continue asks the checkpoint question for the step just finished before moving on. */
class LabViewCheckpointTest {

  private final InMemoryLabDataAccessObject dataAccess = new InMemoryLabDataAccessObject();
  private final LabViewModel viewModel = new LabViewModel();
  private final CheckpointViewModel checkpointViewModel = new CheckpointViewModel();
  private final CheckpointView checkpointView = new CheckpointView(checkpointViewModel,
      new ShowCheckpointController(new ShowCheckpointInteractor(dataAccess,
          new ShowCheckpointPresenter(checkpointViewModel),
          new RandomChoiceOrderer(new Random()))),
      new AnswerCheckpointController(new AnswerCheckpointInteractor(dataAccess,
          new AnswerCheckpointPresenter(checkpointViewModel))));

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
    return new LabView(viewModel,
        new NavigateStepController(
            new NavigateStepInteractor(dataAccess, new NavigateStepPresenter(viewModel))),
        new SpawnItemController(new SpawnItemInteractor(dataAccess,
            new SpawnItemPresenter(viewModel), new ItemFactory())),
        new MoveItemController(
            new MoveItemInteractor(dataAccess, new MoveItemPresenter(viewModel))),
        checkpointView);
  }

  private static NavBar nav(Container root) {
    for (Component child : root.getComponents()) {
      if (child instanceof NavBar) {
        return (NavBar) child;
      }
      if (child instanceof Container) {
        NavBar found = nav((Container) child);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  private static void onEdt(Runnable action) throws Exception {
    SwingUtilities.invokeAndWait(action);
  }

  @Test
  void aStepWithNoCheckpointMovesStraightOn() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(0);
      nav(view).getNextButton().doClick();
      assertEquals(1, viewModel.getStepIndex());
      assertFalse(view.isCheckpointShowing());
    });
  }

  @Test
  void aStepWithACheckpointAsksItAndOnlyMovesOnAfterTheRightAnswer() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(3);
      nav(view).getNextButton().doClick();
      assertTrue(view.isCheckpointShowing(), "A4 has a checkpoint question");
      assertEquals(3, viewModel.getStepIndex(), "not moved on yet");

      List<AbstractButton> found = new ArrayList<>();
      collect(checkpointView, found);
      AbstractButton right = found.stream()
          .filter(button -> !button.getText().startsWith("Check")
              && !button.getText().startsWith("I understand"))
          .toList().get(checkpointViewModel.shownPositionOf(0));
      right.setSelected(true);
      find(found, "Check Answer").doClick();
      find(found, "I understand, continue →").doClick();

      assertFalse(view.isCheckpointShowing());
      assertEquals(4, viewModel.getStepIndex(), "moved on once the answer was right");
    });
  }

  @Test
  void pressingContinueTwiceDoesNotRestartTheQuestion() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(3);
      nav(view).getNextButton().doClick();
      nav(view).getNextButton().doClick();
      assertTrue(view.isCheckpointShowing());
      assertEquals(3, viewModel.getStepIndex());
    });
  }

  @Test
  void goingBackLeavesTheQuestion() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(3);
      nav(view).getNextButton().doClick();
      nav(view).getPrevButton().doClick();
      assertFalse(view.isCheckpointShowing());
      assertEquals(2, viewModel.getStepIndex());
    });
  }

  @Test
  void exitingTheModuleLeavesTheQuestion() throws Exception {
    onEdt(() -> {
      LabView view = buildAt(3);
      int[] exits = {0};
      view.setOnExit(() -> exits[0]++);
      nav(view).getNextButton().doClick();
      assertTrue(view.isCheckpointShowing());
      nav(view).getExitButton().doClick();
      assertFalse(view.isCheckpointShowing());
      assertEquals(1, exits[0]);
    });
  }

  private static AbstractButton find(List<AbstractButton> buttons, String text) {
    return buttons.stream().filter(button -> button.getText().equals(text)).findFirst()
        .orElseThrow(() -> new AssertionError("No button " + text));
  }

  private static void collect(Container container, List<AbstractButton> found) {
    for (Component child : container.getComponents()) {
      if (child instanceof AbstractButton) {
        found.add((AbstractButton) child);
      }
      if (child instanceof Container) {
        collect((Container) child, found);
      }
    }
  }
}
