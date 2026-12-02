package usecase;

/**
 * Saves a lab notebook as a document the student can keep.
 */
public interface NotebookDocumentWriter {

  /**
   * Writes the notebook.
   *
   * @param moduleTitle the module the notebook belongs to, used as its title
   * @param notebookHtml the notes in the notebook's saved HTML form
   * @param filePath where to write it
   * @throws java.io.UncheckedIOException if the file can't be written
   */
  void write(String moduleTitle, String notebookHtml, String filePath);
}
