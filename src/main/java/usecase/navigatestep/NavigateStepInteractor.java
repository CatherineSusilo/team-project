package usecase.navigatestep;

import entity.Lab;
import entity.StepStatus;
import java.io.UncheckedIOException;
import usecase.LabDataAccessInterface;
import usecase.LabStateMapper;

/**
 * Moves the student between steps. Next only works once the step is complete; Prev always
 * works, except on the first step.
 */
public class NavigateStepInteractor implements NavigateStepInputBoundary {

  private final LabDataAccessInterface dataAccess;
  private final NavigateStepOutputBoundary presenter;

  /**
   * Creates the interactor.
   *
   * @param dataAccess where the lab is kept
   * @param presenter receives the result
   */
  public NavigateStepInteractor(LabDataAccessInterface dataAccess,
      NavigateStepOutputBoundary presenter) {
    this.dataAccess = dataAccess;
    this.presenter = presenter;
  }

  @Override
  public void execute(NavigateStepInputData in) {
    Lab lab = dataAccess.getLab();
    boolean saved;
    if (in.isForward()) {
      if (lab.status() != StepStatus.COMPLETE) {
        presenter.prepareFailView("Finish this step first.");
        return;
      }
      if (!lab.advance()) {
        presenter.prepareFailView("That was the last step.");
        return;
      }
      boolean labSaved = saved(() -> dataAccess.saveLab(lab));
      // The bench as the new step starts, so Prev can come back to exactly this.
      saved = saved(() -> dataAccess.markStepStart(lab.getCurrentIndex())) && labSaved;
    } else {
      int previous = lab.getCurrentIndex() - 1;
      if (previous < 0) {
        presenter.prepareFailView("You are already on the first step.");
        return;
      }
      // Rewinding also puts the bench back as it was when the previous step started.
      saved = saved(() -> {
        if (!dataAccess.rewindToStepStart(previous)) {
          lab.goBack();
          dataAccess.saveLab(lab);
        }
      });
    }
    presenter.prepareSuccessView(
        new NavigateStepOutputData(LabStateMapper.from(dataAccess.getLab())));
    if (!saved) {
      presenter.prepareFailView("Done, but your progress couldn't be saved.");
    }
  }

  // Runs one save. The change is already made in memory before the save file is written, so a
  // failed write is only reported, never redone. Returns false when the write failed.
  private static boolean saved(Runnable save) {
    try {
      save.run();
      return true;
    } catch (UncheckedIOException e) {
      return false;
    }
  }
}
