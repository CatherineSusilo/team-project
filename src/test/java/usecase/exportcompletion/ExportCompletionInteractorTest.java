package usecase.exportcompletion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import data.InMemoryLabDataAccessObject;
import entity.ApiType;
import entity.Bench;
import entity.CheckStep;
import entity.Lab;
import entity.LabModule;
import entity.LabStep;
import entity.QuizQuestion;
import entity.UnknownSample;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import usecase.CompletionReport;
import usecase.CompletionReportWriter;

class ExportCompletionInteractorTest {
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-01T20:04:00Z"), ZoneId.of("America/Toronto"));

  private final InMemoryLabDataAccessObject dataAccess =
      new InMemoryLabDataAccessObject(List.of(labModule()));
  private CompletionReport report;
  private String writtenPath;
  private ExportCompletionOutputData output;
  private String error;

  @Test
  void completeModuleWritesTheReport() {
    dataAccess.saveLab(labWithDone(16));
    export("Pre-lab", "1001234567", "susiloca");
    assertEquals("/tmp/x.pdf", output.getFilePath());
    assertEquals("/tmp/x.pdf", writtenPath);
    assertEquals("Pre-lab", report.getModuleTitle());
    assertEquals("1001234567", report.getStudentNumber());
    assertEquals("susiloca", report.getUtorid());
    assertEquals(LocalDate.of(2026, 11, 30), report.getDueDate());
    assertEquals(LocalDateTime.of(2026, 12, 1, 15, 4), report.getExportedAt());
    assertEquals(100, report.getQuizProgress());
    assertEquals(List.of("Part A", "Part B", "IR Spectrum (optional)"), report.getPartTitles());
    assertEquals(List.of(100, 100, 0), report.getPartProgress());
    assertEquals('A', report.getBatch());
    assertEquals("", report.getPercentRecovery(), "nothing weighed in this lab");
    assertEquals("", report.getMeltingRange(), "nothing measured in this lab");
    assertNull(error);
  }

  @Test
  void surroundingSpacesAreStripped() {
    dataAccess.saveLab(labWithDone(16));
    export("Pre-lab", "  1001234567 ", " susiloca ");
    assertEquals("1001234567", report.getStudentNumber());
    assertEquals("susiloca", report.getUtorid());
  }

  @Test
  void shortStudentNumberIsAccepted() {
    dataAccess.saveLab(labWithDone(16));
    export("Pre-lab", "1234", "susiloca");
    assertEquals("1234", report.getStudentNumber());
  }

  @Test
  void badStudentNumberFails() {
    dataAccess.saveLab(labWithDone(16));
    for (String number : List.of("", "10012345678", "susiloca", "1001 234567")) {
      error = null;
      export("Pre-lab", number, "susiloca");
      assertEquals("Enter your student number (up to 10 digits).", error, number);
      assertNull(report, number);
    }
  }

  @Test
  void badUtoridFails() {
    dataAccess.saveLab(labWithDone(16));
    for (String utorid : List.of("", "susiloc", "susiloca1", "susi.loc")) {
      error = null;
      export("Pre-lab", "1001234567", utorid);
      assertEquals("Enter your UTORid (8 letters and numbers).", error, utorid);
      assertNull(report, utorid);
    }
  }

  @Test
  void incompleteModuleFailsAndWritesNothing() {
    dataAccess.saveLab(labWithDone(10));
    export("Pre-lab", "1001234567", "susiloca");
    assertEquals("Finish the module before exporting it.", error);
    assertNull(report);
    assertNull(output);
  }

  @Test
  void unknownModuleFails() {
    export("Pre-lab 9", "1001234567", "susiloca");
    assertEquals("There is no module called Pre-lab 9.", error);
    assertNull(report);
  }

  @Test
  void failedWriteReportsAnError() {
    dataAccess.saveLab(labWithDone(16));
    interactor((written, path) -> {
      throw new UncheckedIOException(new IOException("disk full"));
    }).execute(new ExportCompletionInputData("Pre-lab", "1001234567", "susiloca", "/tmp/x.pdf"));
    assertEquals("Couldn't save the PDF. Please try again.", error);
    assertNull(output);
  }

  private void export(String title, String number, String utorid) {
    interactor((written, path) -> {
      report = written;
      writtenPath = path;
    }).execute(new ExportCompletionInputData(title, number, utorid, "/tmp/x.pdf"));
  }

  private ExportCompletionInteractor interactor(CompletionReportWriter writer) {
    return new ExportCompletionInteractor(dataAccess, dataAccess, writer,
        new ExportCompletionOutputBoundary() {
          @Override
          public void prepareSuccessView(ExportCompletionOutputData out) {
            output = out;
          }

          @Override
          public void prepareFailView(String message) {
            error = message;
          }
        }, CLOCK);
  }

  /** A module laid out like Pre-lab 3, with its one quiz question answered correctly. */
  private static LabModule labModule() {
    LabModule module = new LabModule("Pre-lab", LocalDate.of(2026, 11, 30), "", List.of(),
        List.of("Part A", "Part B", "IR Spectrum (optional)"), null,
        List.of(new QuizQuestion("Pick A", QuizQuestion.Type.SINGLE, List.of("A", "B"),
            Set.of(0), "")),
        List.of(9, 7, 1), Set.of(2));
    module.setSavedAnswers(List.of(Set.of(0)));
    return module;
  }

  /** A 17-step lab whose steps are always done, moved on {@code done} times. */
  private static Lab labWithDone(int done) {
    List<LabStep> steps = new ArrayList<>();
    for (int i = 0; i < 17; i++) {
      steps.add(new CheckStep(i, "step " + i, "", "", List.of(), false, l -> true, a -> true));
    }
    Lab lab = new Lab(steps, new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    for (int i = 0; i < done; i++) {
      lab.advance();
    }
    return lab;
  }
}
