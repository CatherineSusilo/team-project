package usecase;

import entity.StepStatus;
import java.util.List;

/**
 * Everything a view needs to draw the lab after any action, so every update shows the same
 * full picture.
 */
public final class LabStateData {

  private final int stepIndex;
  private final int stepCount;
  private final List<String> stepTitles;
  private final String title;
  private final String instruction;
  private final StepStatus status;
  private final String message;
  private final boolean nextLocked;
  private final boolean prevLocked;
  private final List<String> trayTemplates;
  private final List<ItemData> items;
  private final double waitMinutes;     // > 0 while the step is waiting (timer bar shows)
  private final int stirGoal;           // B1: the stirs the step asks for (5), else 0
  private final String meltingRange;    // e.g. "135-136 °C", "" until B7 measures it
  private final String percentRecovery; // e.g. "75.0%", "" until B6 weighs the product
  private final String recoveryWarning; // shown with the recovery when it's over 100%, or ""
  private final List<PeakData> peaks;   // B8: each peak and its chosen label, empty until scanned
  private final List<String> peakLabelChoices;  // B8: the labels the peak drop-downs offer
  private final char batch;             // the unknown's batch letter, shown on the End screen
  private final String api;             // the drug in the unknown, named on the End screen
  private final boolean guessCorrect;   // whether the student's guess of the drug was right

  /**
   * Creates the data.
   *
   * @param stepIndex the current step, from 0
   * @param stepCount how many steps the lab has
   * @param stepTitles every step's name, in order
   * @param title the step's name
   * @param instruction what the student is asked to do
   * @param status where the student stands on the step
   * @param message a mistake's hint, or the step's hint
   * @param nextLocked true if Next can't be used yet
   * @param prevLocked true if there is no step to go back to
   * @param trayTemplates the template ids the tray offers now
   * @param items what is on the bench
   * @param waitMinutes how long the timer bar counts down, or 0 if there is nothing to wait for
   * @param stirGoal how many stirs the step asks for, e.g. 5 in B1, or 0 if it doesn't stir
   * @param meltingRange the measured melting range, e.g. "135-136 °C", or "" until B7
   * @param percentRecovery how much of the unknown was recovered, e.g. "75.0%", or "" until B6
   * @param recoveryWarning a warning to show with the recovery, e.g. when it's over 100%, or ""
   * @param peaks the B8 IR peaks with the label the student gave each, or empty until scanned
   * @param peakLabelChoices the labels a peak can be given, e.g. "C=O (ester)"
   * @param batch the unknown's batch letter, or a space if the lab has no unknown
   * @param api the name of the drug in the unknown, or "" if the lab has no unknown
   * @param guessCorrect true if the student's guess of the drug was right
   */
  public LabStateData(int stepIndex, int stepCount, List<String> stepTitles, String title,
      String instruction, StepStatus status, String message, boolean nextLocked,
      boolean prevLocked, List<String> trayTemplates, List<ItemData> items,
      double waitMinutes, int stirGoal, String meltingRange, String percentRecovery,
      String recoveryWarning, List<PeakData> peaks, List<String> peakLabelChoices,
      char batch, String api, boolean guessCorrect) {
    this.stepIndex = stepIndex;
    this.stepCount = stepCount;
    this.stepTitles = List.copyOf(stepTitles);
    this.title = title;
    this.instruction = instruction;
    this.status = status;
    this.message = message;
    this.nextLocked = nextLocked;
    this.prevLocked = prevLocked;
    this.trayTemplates = List.copyOf(trayTemplates);
    this.items = List.copyOf(items);
    this.waitMinutes = waitMinutes;
    this.stirGoal = stirGoal;
    this.meltingRange = meltingRange;
    this.percentRecovery = percentRecovery;
    this.recoveryWarning = recoveryWarning;
    this.peaks = List.copyOf(peaks);
    this.peakLabelChoices = List.copyOf(peakLabelChoices);
    this.batch = batch;
    this.api = api;
    this.guessCorrect = guessCorrect;
  }

  public int getStepIndex() {
    return stepIndex;
  }

  public int getStepCount() {
    return stepCount;
  }

  public List<String> getStepTitles() {
    return stepTitles;
  }

  public String getTitle() {
    return title;
  }

  public String getInstruction() {
    return instruction;
  }

  public StepStatus getStatus() {
    return status;
  }

  public String getMessage() {
    return message;
  }

  public boolean isNextLocked() {
    return nextLocked;
  }

  public boolean isPrevLocked() {
    return prevLocked;
  }

  public List<String> getTrayTemplates() {
    return trayTemplates;
  }

  public List<ItemData> getItems() {
    return items;
  }

  public double getWaitMinutes() {
    return waitMinutes;
  }

  public int getStirGoal() {
    return stirGoal;
  }

  public String getMeltingRange() {
    return meltingRange;
  }

  public String getPercentRecovery() {
    return percentRecovery;
  }

  public String getRecoveryWarning() {
    return recoveryWarning;
  }

  public List<PeakData> getPeaks() {
    return peaks;
  }

  public List<String> getPeakLabelChoices() {
    return peakLabelChoices;
  }

  public char getBatch() {
    return batch;
  }

  public String getApi() {
    return api;
  }

  public boolean isGuessCorrect() {
    return guessCorrect;
  }
}
