package usecase.exportnotebook;

/**
 * The notebook to export, as the student sees it, and where to save it.
 */
public final class ExportNotebookInputData {
  private final String moduleTitle;
  private final String html;
  private final String filePath;

  /**
   * Creates the input.
   *
   * @param moduleTitle the module the notebook belongs to
   * @param html the notebook's contents as HTML, or empty if nothing is written
   * @param filePath where to save the PDF
   */
  public ExportNotebookInputData(String moduleTitle, String html, String filePath) {
    this.moduleTitle = moduleTitle;
    this.html = html;
    this.filePath = filePath;
  }

  public String getModuleTitle() {
    return moduleTitle;
  }

  public String getHtml() {
    return html;
  }

  public String getFilePath() {
    return filePath;
  }
}
