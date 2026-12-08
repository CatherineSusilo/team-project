package view;

import adapter.controller.GuessUnknownController;
import adapter.controller.MoveItemController;
import adapter.controller.NavigateStepController;
import adapter.controller.SpawnItemController;
import adapter.controller.TransferContentsController;
import adapter.controller.UseItemController;
import adapter.controller.WaitController;
import adapter.viewmodel.ItemState;
import adapter.viewmodel.LabViewModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

/**
 * The lab screen: the Lab Manual on the left with Exit and Continue under it, and the fume hood
 * in the middle with the equipment tray along its counter. The notebook sits beside it, added by
 * whoever shows this screen. It redraws everything from the view model.
 *
 * <p>Continue does not go straight to the next step: it first asks the step's checkpoint question
 * (if it has one), shown in place of the fume hood, and only moves on once it is answered
 * correctly.
 */
public class LabView extends JPanel implements PropertyChangeListener {

  private final LabViewModel viewModel;
  private final InstructionPanel instruction = new InstructionPanel();
  private final BenchPanel bench;
  private final DragDropManager manager;
  private WaitController wait;
  private final TimerBar timer = new TimerBar(minutes -> {
    if (waitController() != null) {
      waitController().execute(minutes);
    }
  });
  private final EquipmentPanel tray;
  private final NavBar nav;
  private final CheckpointView checkpoint;
  private final SpectrumPanel spectrum = new SpectrumPanel(this::labelPeak);
  private final EndOfModuleView endOfModule = new EndOfModuleView(() -> {
    leaveCheckpoint();
    this.onExit.run();
  });
  private final CardLayout cards = new CardLayout();
  private final JPanel middle = new JPanel(cards);
  private boolean checkpointShowing;
  private boolean endShowing;
  private Runnable onExit = () -> { };
  private Runnable onUndo = () -> { };
  private UseItemController useItem;

  /**
   * Builds the lab screen.
   *
   * @param viewModel what the screen shows
   * @param navigateStep moves between steps
   * @param spawnItem puts a tray item on the bench
   * @param moveItem moves an item on the bench
   */
  public LabView(LabViewModel viewModel, NavigateStepController navigateStep,
      SpawnItemController spawnItem, MoveItemController moveItem) {
    this(viewModel, navigateStep, spawnItem, moveItem, null);
  }

  /**
   * Builds the lab screen with checkpoint questions between steps.
   *
   * @param viewModel what the screen shows
   * @param navigateStep moves between steps
   * @param spawnItem puts a tray item on the bench
   * @param moveItem moves an item on the bench
   * @param checkpoint asks the question that follows a step, or null to move on without one
   */
  public LabView(LabViewModel viewModel, NavigateStepController navigateStep,
      SpawnItemController spawnItem, MoveItemController moveItem, CheckpointView checkpoint) {
    super(new BorderLayout());
    this.viewModel = viewModel;
    this.checkpoint = checkpoint;
    this.manager = new DragDropManager(spawnItem, moveItem);
    this.bench = new BenchPanel(manager);
    manager.attach(bench);
    manager.pauseClockWhileDropping(timer::pause, timer::resume);
    this.tray = new EquipmentPanel(manager);
    this.nav = new NavBar(() -> {
      leaveCheckpoint();
      navigateStep.execute(false);
    }, () -> next(navigateStep), () -> {
      leaveCheckpoint();
      onExit.run();
    });
    nav.getUndoButton().addActionListener(event -> {
      leaveCheckpoint();
      onUndo.run();
    });
    nav.getSkipButton().addActionListener(event -> skipIr());

    JPanel manual = new JPanel(new BorderLayout());
    manual.setBackground(new Color(0xFBFBFB));
    manual.setPreferredSize(new Dimension(320, 0));
    manual.add(instruction, BorderLayout.CENTER);
    JPanel bottom = new JPanel(new BorderLayout());
    bottom.add(timer, BorderLayout.NORTH);
    bottom.add(nav, BorderLayout.CENTER);
    manual.add(bottom, BorderLayout.SOUTH);

    JLabel reminder = new JLabel("Everything Is Done In The Fume Hood!");
    reminder.setFont(Theme.SANS_REGULAR.deriveFont(Theme.BODY_SIZE));
    reminder.setOpaque(true);
    reminder.setBackground(new Color(0xF2F2F2));
    reminder.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
    JPanel hood = new JPanel(new BorderLayout());
    hood.add(reminder, BorderLayout.NORTH);
    hood.add(bench, BorderLayout.CENTER);
    hood.add(tray, BorderLayout.SOUTH);

    middle.add(hood, "hood");
    middle.add(spectrum, "spectrum");
    middle.add(endOfModule, "end");
    if (checkpoint != null) {
      JScrollPane scroll = new JScrollPane(checkpoint);
      scroll.setBorder(BorderFactory.createEmptyBorder());
      middle.add(scroll, "checkpoint");
    }
    add(manual, BorderLayout.WEST);
    add(middle, BorderLayout.CENTER);
    viewModel.addPropertyChangeListener(this);
    redraw();
  }

  /**
   * Says what Exit Module does.
   *
   * @param action runs when the student clicks Exit Module
   */
  public void setOnExit(Runnable action) {
    this.onExit = action;
  }

  /**
   * Turns on the drug picker of the melting point app.
   *
   * @param controller records the student's guess
   */
  public void setGuessUnknown(GuessUnknownController controller) {
    manager.enableGuess(controller);
  }

  /**
   * Turns on the wait bar.
   *
   * @param controller lets lab time pass
   */
  public void setWait(WaitController controller) {
    this.wait = controller;
    redraw();
  }

  private WaitController waitController() {
    return wait;
  }

  /**
   * Turns on the right-click actions on the bench.
   *
   * @param controller carries out an action on one item
   */
  public void setUseItem(UseItemController controller) {
    this.useItem = controller;
    manager.enableUse(controller, new SwingTransferPrompts(() -> this));
  }

  /**
   * Turns on pouring on the bench.
   *
   * @param controller moves contents between items
   */
  public void setTransferContents(TransferContentsController controller) {
    manager.enableTransfers(controller, viewModel::getItems, viewModel::getInstruction,
        viewModel::getTitle, new SwingTransferPrompts(() -> this));
  }

  /**
   * Says what Undo does. The drop counter uses it too, to take back the last drop.
   *
   * @param action runs when the student clicks Undo
   */
  public void setOnUndo(Runnable action) {
    this.onUndo = action;
    manager.enableUndo(action);
  }

  /**
   * Continue: asks the checkpoint question for the step just finished, then moves on. A step with
   * no checkpoint moves on at once. Ignored while a question is already showing.
   */
  private void next(NavigateStepController navigateStep) {
    if (checkpoint == null) {
      moveOn(navigateStep);
      return;
    }
    if (checkpointShowing) {
      return;
    }
    // Show the question first: a step with no checkpoint runs the callback straight away, which
    // flips back to the fume hood before the student sees anything.
    showMiddle(true);
    checkpoint.open(viewModel.getStepIndex(), () -> {
      showMiddle(false);
      moveOn(navigateStep);
    });
  }

  // The last step (B8) has no step after it: moving on from it ends the module.
  private void moveOn(NavigateStepController navigateStep) {
    if (viewModel.getStepIndex() == viewModel.getStepCount() - 1) {
      showEnd();
    } else {
      navigateStep.execute(true);
    }
  }

  // Skip IR: B8 is optional, so skipping it ends the module the same way finishing it does.
  private void skipIr() {
    if (useItem != null) {
      useItem.execute("", "SKIP", "");
    }
    showEnd();
  }

  private void showEnd() {
    endShowing = true;
    endOfModule.show(viewModel.getBatch(), viewModel.getApi(), viewModel.isGuessCorrect());
    cards.show(middle, "end");
  }

  /** Puts the fume hood back if a checkpoint or the end screen is showing (Previous, Undo). */
  private void leaveCheckpoint() {
    if (checkpointShowing || endShowing) {
      endShowing = false;
      showMiddle(false);
    }
  }

  private void showMiddle(boolean showCheckpoint) {
    checkpointShowing = showCheckpoint;
    cards.show(middle, showCheckpoint ? "checkpoint" : benchCard());
  }

  // B8: once the sample is scanned its spectrum takes the place of the fume hood.
  private String benchCard() {
    boolean lastStep = viewModel.getStepIndex() == viewModel.getStepCount() - 1;
    return lastStep && !viewModel.getPeaks().isEmpty() ? "spectrum" : "hood";
  }

  // The student picked a bond for a peak; the spectrometer judges it.
  private void labelPeak(double wavenumber, String label) {
    if (useItem == null) {
      return;
    }
    for (ItemState item : viewModel.getItems()) {
      if ("IR_SPECTROMETER".equals(item.getType())) {
        useItem.execute(item.getId(), "LABEL_PEAK", String.format("%.0f", wavenumber), label);
        return;
      }
    }
  }

  /**
   * Whether a checkpoint question is on screen instead of the fume hood.
   *
   * @return true while the student is answering a checkpoint
   */
  boolean isCheckpointShowing() {
    return checkpointShowing;
  }

  /** Whether the End-of-Module screen is on screen instead of the fume hood. */
  boolean isEndShowing() {
    return endShowing;
  }

  @Override
  public void propertyChange(PropertyChangeEvent event) {
    if (SwingUtilities.isEventDispatchThread()) {
      redraw();
    } else {
      SwingUtilities.invokeLater(this::redraw);
    }
  }

  // The last step has no step after it, so the lab keeps Next locked; but once it is done,
  // Continue ends the module.
  private boolean nextLocked() {
    boolean lastStep = viewModel.getStepIndex() == viewModel.getStepCount() - 1;
    return viewModel.isNextLocked() && !(lastStep && "COMPLETE".equals(viewModel.getStatus()));
  }

  private void redraw() {
    instruction.showStep(viewModel.getStepIndex(), viewModel.getStepTitles(),
        viewModel.getInstruction(), viewModel.getMessage(), viewModel.getStatus(),
        viewModel.getPercentRecovery());
    bench.showStirGoal(viewModel.getStirGoal());
    bench.showItems(viewModel.getItems());
    bench.showMeltingRange(viewModel.getMeltingRange());
    tray.showTray(viewModel.getTrayTemplates());
    spectrum.showPeaks(viewModel.getPeaks(), viewModel.getPeakLabelChoices());
    if (!checkpointShowing && !endShowing) {
      cards.show(middle, benchCard());
    }
    if (wait != null && viewModel.getWaitMinutes() > 0) {
      timer.start(viewModel.getWaitMinutes());
    } else {
      timer.stop();
    }
    nav.showLocks(viewModel.isPrevLocked(), nextLocked(), viewModel.getStepIndex(),
        viewModel.getStepCount());
  }
}
