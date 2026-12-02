package usecase.exportnotebook;

/**
 * Receives the result of exporting a notebook.
 */
public interface ExportNotebookOutputBoundary {

  /**
   * Reports that the PDF is saved.
   *
   * @param out where it was saved
   */
  void prepareSuccessView(ExportNotebookOutputData out);

  /**
   * Shows why the PDF wasn't saved.
   *
   * @param error what went wrong
   */
  void prepareFailView(String error);
}
