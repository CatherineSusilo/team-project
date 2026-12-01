package usecase.exportnotebook;

/**
 * Exports a lab notebook as a PDF.
 */
public interface ExportNotebookInputBoundary {

  /**
   * Exports the notebook.
   *
   * @param in the notebook and where to save it
   */
  void execute(ExportNotebookInputData in);
}
