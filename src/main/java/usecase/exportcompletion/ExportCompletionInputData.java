package usecase.exportcompletion;

/**
 * Which module to export, who the student is and where to save the PDF.
 */
public final class ExportCompletionInputData {
  private final String moduleTitle;
  private final String studentNumber;
  private final String utorid;
  private final String filePath;

  /**
   * Creates the input.
   *
   * @param moduleTitle the module to export
   * @param studentNumber the student number as typed
   * @param utorid the UTORid as typed
   * @param filePath where to save the PDF
   */
  public ExportCompletionInputData(String moduleTitle, String studentNumber, String utorid,
      String filePath) {
    this.moduleTitle = moduleTitle;
    this.studentNumber = studentNumber;
    this.utorid = utorid;
    this.filePath = filePath;
  }

  public String getModuleTitle() {
    return moduleTitle;
  }

  public String getStudentNumber() {
    return studentNumber;
  }

  public String getUtorid() {
    return utorid;
  }

  public String getFilePath() {
    return filePath;
  }
}
