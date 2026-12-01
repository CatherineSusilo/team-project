package usecase.exportnotebook;

import java.io.UncheckedIOException;
import usecase.NotebookDocumentWriter;

/**
 * Saves a lab notebook as a PDF, exactly as the student sees it, including edits not saved yet.
 */
public class ExportNotebookInteractor implements ExportNotebookInputBoundary {
  private final NotebookDocumentWriter writer;
  private final ExportNotebookOutputBoundary presenter;

  /**
   * Creates the interactor.
   *
   * @param writer saves the notebook as a file
   * @param presenter shows the result
   */
  public ExportNotebookInteractor(NotebookDocumentWriter writer,
      ExportNotebookOutputBoundary presenter) {
    this.writer = writer;
    this.presenter = presenter;
  }

  @Override
  public void execute(ExportNotebookInputData in) {
    if (in.getHtml().isEmpty()) {
      presenter.prepareFailView("There's nothing in this notebook yet.");
      return;
    }
    try {
      writer.write(in.getModuleTitle(), in.getHtml(), in.getFilePath());
    } catch (UncheckedIOException e) {
      presenter.prepareFailView("Couldn't save the PDF. Please try again.");
      return;
    }
    presenter.prepareSuccessView(new ExportNotebookOutputData(in.getFilePath()));
  }
}
