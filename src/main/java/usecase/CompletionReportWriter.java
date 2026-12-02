package usecase;

/**
 * Saves a completion report as a file the student can submit.
 */
public interface CompletionReportWriter {

  /**
   * Writes the report.
   *
   * @param report what to write
   * @param filePath where to write it
   * @throws java.io.UncheckedIOException if the file can't be written
   */
  void write(CompletionReport report, String filePath);
}
