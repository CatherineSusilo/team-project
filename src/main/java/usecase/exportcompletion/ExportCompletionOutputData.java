package usecase.exportcompletion;

/**
 * Where the completion PDF was saved.
 */
public final class ExportCompletionOutputData {
  private final String filePath;

  /**
   * Creates the output.
   *
   * @param filePath where the PDF was saved
   */
  public ExportCompletionOutputData(String filePath) {
    this.filePath = filePath;
  }

  public String getFilePath() {
    return filePath;
  }
}
