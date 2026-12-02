package usecase.exportcompletion;

/**
 * Exports a completed module as a PDF the student can submit.
 */
public interface ExportCompletionInputBoundary {

  /**
   * Exports the module.
   *
   * @param in the module, the student and where to save the PDF
   */
  void execute(ExportCompletionInputData in);
}
