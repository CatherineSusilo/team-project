package usecase;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * What the completion PDF shows: who exported it, how much of the module is done and the lab's
 * results.
 */
public final class CompletionReport {
  private final String moduleTitle;
  private final String studentNumber;
  private final String utorid;
  private final LocalDate dueDate;
  private final LocalDateTime exportedAt;
  private final int quizProgress;
  private final List<String> partTitles;
  private final List<Integer> partProgress;
  private final char batch;
  private final String percentRecovery;
  private final String meltingRange;

  /**
   * Creates the report.
   *
   * @param moduleTitle the module's name
   * @param studentNumber the student number the student typed
   * @param utorid the UTORid the student typed
   * @param dueDate the module's deadline
   * @param exportedAt when the PDF was made
   * @param quizProgress the percent of the pre-procedure quiz answered correctly
   * @param partTitles the lab parts, in order, e.g. "Part A"
   * @param partProgress the percent done of each part, in the same order
   * @param batch the unknown sample's batch letter
   * @param percentRecovery e.g. "75.0%", or "" if it wasn't measured
   * @param meltingRange e.g. "135-136 °C", or "" if it wasn't measured
   */
  public CompletionReport(String moduleTitle, String studentNumber, String utorid,
      LocalDate dueDate, LocalDateTime exportedAt, int quizProgress, List<String> partTitles,
      List<Integer> partProgress, char batch, String percentRecovery, String meltingRange) {
    this.moduleTitle = moduleTitle;
    this.studentNumber = studentNumber;
    this.utorid = utorid;
    this.dueDate = dueDate;
    this.exportedAt = exportedAt;
    this.quizProgress = quizProgress;
    this.partTitles = List.copyOf(partTitles);
    this.partProgress = List.copyOf(partProgress);
    this.batch = batch;
    this.percentRecovery = percentRecovery;
    this.meltingRange = meltingRange;
  }

  public String getModuleTitle() {
    return moduleTitle;
  }

  public String getStudentNumber() {
    return studentNumber;
  }

  public String getUtorid() {
    return utorid;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public LocalDateTime getExportedAt() {
    return exportedAt;
  }

  public int getQuizProgress() {
    return quizProgress;
  }

  public List<String> getPartTitles() {
    return partTitles;
  }

  public List<Integer> getPartProgress() {
    return partProgress;
  }

  public char getBatch() {
    return batch;
  }

  public String getPercentRecovery() {
    return percentRecovery;
  }

  public String getMeltingRange() {
    return meltingRange;
  }
}
