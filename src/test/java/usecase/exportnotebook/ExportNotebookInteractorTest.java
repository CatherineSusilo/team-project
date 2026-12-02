package usecase.exportnotebook;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import usecase.NotebookDocumentWriter;

class ExportNotebookInteractorTest {
  private List<String> written;
  private ExportNotebookOutputData output;
  private String error;

  @Test
  void writesTheNotebook() {
    interactor((title, html, path) -> written = List.of(title, html, path))
        .execute(new ExportNotebookInputData("Pre-lab", "<pre>hi</pre>", "/tmp/n.pdf"));
    assertEquals(List.of("Pre-lab", "<pre>hi</pre>", "/tmp/n.pdf"), written);
    assertEquals("/tmp/n.pdf", output.getFilePath());
    assertNull(error);
  }

  @Test
  void emptyNotebookFails() {
    interactor((title, html, path) -> written = List.of(title, html, path))
        .execute(new ExportNotebookInputData("Pre-lab", "", "/tmp/n.pdf"));
    assertEquals("There's nothing in this notebook yet.", error);
    assertNull(written);
    assertNull(output);
  }

  @Test
  void failedWriteReportsAnError() {
    interactor((title, html, path) -> {
      throw new UncheckedIOException(new IOException("disk full"));
    }).execute(new ExportNotebookInputData("Pre-lab", "<pre>hi</pre>", "/tmp/n.pdf"));
    assertEquals("Couldn't save the PDF. Please try again.", error);
    assertNull(output);
  }

  private ExportNotebookInteractor interactor(NotebookDocumentWriter writer) {
    return new ExportNotebookInteractor(writer, new ExportNotebookOutputBoundary() {
      @Override
      public void prepareSuccessView(ExportNotebookOutputData out) {
        output = out;
      }

      @Override
      public void prepareFailView(String message) {
        error = message;
      }
    });
  }
}
