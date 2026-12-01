package usecase.exportnotebook;

/**
 * Where the notebook PDF was saved.
 */
public final class ExportNotebookOutputData {
  private final String filePath;

  /**
   * Creates the output.
   *
   * @param filePath where the PDF was saved
   */
  public ExportNotebookOutputData(String filePath) {
    this.filePath = filePath;
  }

  public String getFilePath() {
    return filePath;
  }
}
