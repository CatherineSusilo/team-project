package adapter.controller;

import usecase.exportcompletion.ExportCompletionInputBoundary;
import usecase.exportcompletion.ExportCompletionInputData;

/**
 * Passes a completed module on to be exported as a PDF.
 */
public class ExportCompletionController {
  private final ExportCompletionInputBoundary interactor;

  /**
   * Creates the controller.
   *
   * @param interactor exports the module
   */
  public ExportCompletionController(ExportCompletionInputBoundary interactor) {
    this.interactor = interactor;
  }

  /**
   * Exports the module.
   *
   * @param moduleTitle the module to export
   * @param studentNumber the student number as typed
   * @param utorid the UTORid as typed
   * @param filePath where to save the PDF
   */
  public void execute(String moduleTitle, String studentNumber, String utorid,
      String filePath) {
    interactor.execute(new ExportCompletionInputData(moduleTitle, studentNumber, utorid,
        filePath));
  }
}
