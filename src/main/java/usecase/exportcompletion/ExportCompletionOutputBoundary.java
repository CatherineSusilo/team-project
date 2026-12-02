package usecase.exportcompletion;

/**
 * Receives the result of exporting a module.
 */
public interface ExportCompletionOutputBoundary {

  /**
   * Reports that the PDF is saved.
   *
   * @param out where it was saved
   */
  void prepareSuccessView(ExportCompletionOutputData out);

  /**
   * Shows why the PDF wasn't saved.
   *
   * @param error what went wrong
   */
  void prepareFailView(String error);
}
