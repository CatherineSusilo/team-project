package usecase.exportcompletion;

import entity.Lab;
import entity.LabModule;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import usecase.CompletionReport;
import usecase.CompletionReportWriter;
import usecase.LabDataAccessInterface;
import usecase.LabStateMapper;
import usecase.ModuleDataAccessInterface;

/**
 * Saves a completed module's completion record as a PDF, with the student number and UTORid
 * the student typed. Neither is saved anywhere else.
 */
public class ExportCompletionInteractor implements ExportCompletionInputBoundary {
  private final ModuleDataAccessInterface moduleDataAccess;
  private final LabDataAccessInterface labDataAccess;
  private final CompletionReportWriter writer;
  private final ExportCompletionOutputBoundary presenter;
  private final Clock clock;

  /**
   * Creates the interactor.
   *
   * @param moduleDataAccess loads the modules
   * @param labDataAccess loads the lab, which says which steps are done
   * @param writer saves the report as a file
   * @param presenter shows the result
   * @param clock gives the export time
   */
  public ExportCompletionInteractor(ModuleDataAccessInterface moduleDataAccess,
      LabDataAccessInterface labDataAccess, CompletionReportWriter writer,
      ExportCompletionOutputBoundary presenter, Clock clock) {
    this.moduleDataAccess = moduleDataAccess;
    this.labDataAccess = labDataAccess;
    this.writer = writer;
    this.presenter = presenter;
    this.clock = clock;
  }

  @Override
  public void execute(ExportCompletionInputData in) {
    String studentNumber = in.getStudentNumber().strip();
    String utorid = in.getUtorid().strip();
    if (!studentNumber.matches("\\d{1,10}")) {
      presenter.prepareFailView("Enter your student number (up to 10 digits).");
      return;
    }
    if (!utorid.matches("[A-Za-z0-9]{8}")) {
      presenter.prepareFailView("Enter your UTORid (8 letters and numbers).");
      return;
    }
    Optional<LabModule> found = moduleDataAccess.getModule(in.getModuleTitle());
    if (found.isEmpty()) {
      presenter.prepareFailView("There is no module called " + in.getModuleTitle() + ".");
      return;
    }
    LabModule module = found.get();
    Lab lab = labDataAccess.getLab();
    // Check the lab as it is now, not the dashboard card, which may be out of date.
    module.setCompletedSteps(lab.getCompletedSteps());
    if (module.getProgress() < 100) {
      presenter.prepareFailView("Finish the module before exporting it.");
      return;
    }
    CompletionReport report = new CompletionReport(module.getTitle(), studentNumber, utorid,
        module.getDueDate(), LocalDateTime.now(clock), module.getQuizProgress(),
        module.getPartTitles(), module.getPartProgress(), lab.getUnknown().getBatch(),
        LabStateMapper.percentRecovery(lab.getRecord()),
        LabStateMapper.meltingRange(lab.getRecord().getMeltingRange()));
    try {
      writer.write(report, in.getFilePath());
    } catch (UncheckedIOException e) {
      presenter.prepareFailView("Couldn't save the PDF. Please try again.");
      return;
    }
    presenter.prepareSuccessView(new ExportCompletionOutputData(in.getFilePath()));
  }
}
