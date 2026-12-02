package adapter.controller;

import usecase.exportnotebook.ExportNotebookInputBoundary;
import usecase.exportnotebook.ExportNotebookInputData;

/**
 * Passes a lab notebook on to be exported as a PDF.
 */
public class ExportNotebookController {
  private final ExportNotebookInputBoundary interactor;

  /**
   * Creates the controller.
   *
   * @param interactor exports the notebook
   */
  public ExportNotebookController(ExportNotebookInputBoundary interactor) {
    this.interactor = interactor;
  }

  /**
   * Exports the notebook.
   *
   * @param moduleTitle the module the notebook belongs to
   * @param html the notebook's contents as HTML, as the student sees it
   * @param filePath where to save the PDF
   */
  public void execute(String moduleTitle, String html, String filePath) {
    interactor.execute(new ExportNotebookInputData(moduleTitle, html, filePath));
  }
}
