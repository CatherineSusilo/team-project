package data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import usecase.CompletionReport;

class PdfCompletionReportWriterTest {
  @TempDir
  Path dir;

  private final PdfCompletionReportWriter writer = new PdfCompletionReportWriter();

  @Test
  void writesAOnePagePdf() throws IOException {
    String text = write(report("Pre-lab 3: Extraction Lab", List.of(100, 100, 0), "75.0%",
        "135-136 °C"));
    assertTrue(text.startsWith("%PDF-1.4"));
    assertTrue(text.stripTrailing().endsWith("%%EOF"));
    assertTrue(text.contains("/BaseFont /Helvetica-Bold"));
    for (String s : List.of("(Pre-lab 3: Extraction Lab) Tj", "(Student number:) Tj",
        "(1001234567) Tj", "(UTORid:) Tj", "(susiloca) Tj", "(Due date:) Tj",
        "(Nov 30, 2026) Tj", "(Exported on:) Tj", "(Dec 1, 2026 at 3:04 PM) Tj",
        "(Progress) Tj", "(Results) Tj", "(Pre-Procedure Quiz) Tj", "(Part B) Tj",
        "(Complete) Tj", "(IR Spectrum \\(optional\\)) Tj", "(Not done) Tj",
        "(Unknown sample batch) Tj", "(A) Tj", "(Percent recovery) Tj", "(75.0%) Tj",
        "(Melting point range) Tj", "(135-136 °C) Tj")) {
      assertTrue(text.contains(s), s);
    }
  }

  @Test
  void partlyDonePartsShowTheirPercent() throws IOException {
    String text = write(report("Pre-lab", List.of(100, 42, 0), "75.0%", "135-136 °C"));
    assertTrue(text.contains("(42% done) Tj"));
  }

  @Test
  void emptyResultsPrintNotRecorded() throws IOException {
    String text = write(report("Pre-lab", List.of(100, 100, 0), "", ""));
    assertTrue(text.contains("(Percent recovery) Tj"));
    assertEquals(2, count(text, "(Not recorded) Tj"), "recovery and melting range");
  }

  @Test
  void xrefOffsetsPointAtTheirObjects() throws IOException {
    String text = write(report("Pre-lab", List.of(100, 100, 0), "75.0%", "135-136 °C"));
    Matcher start = Pattern.compile("startxref\n(\\d+)\n").matcher(text);
    assertTrue(start.find());
    int xref = Integer.parseInt(start.group(1));
    assertTrue(text.startsWith("xref\n0 7\n", xref));
    Matcher rows = Pattern.compile("(\\d{10}) 00000 n \n").matcher(text.substring(xref));
    for (int object = 1; object <= 6; object++) {
      assertTrue(rows.find(), "row " + object);
      assertTrue(text.startsWith(object + " 0 obj", Integer.parseInt(rows.group(1))),
          "object " + object);
    }
  }

  @Test
  void streamLengthMatchesItsBytes() throws IOException {
    String text = write(report("Pre-lab", List.of(100, 100, 0), "75.0%", "135-136 °C"));
    Matcher length = Pattern.compile("/Length (\\d+) >> stream\n").matcher(text);
    assertTrue(length.find());
    assertEquals(Integer.parseInt(length.group(1)), text.indexOf("\nendstream") - length.end());
  }

  @Test
  void parenthesesAndBackslashesAreEscaped() throws IOException {
    String text = write(report("a(b)c\\d", List.of(100, 100, 0), "", ""));
    assertTrue(text.contains("(a\\(b\\)c\\\\d) Tj"));
  }

  @Test
  void charactersHelveticaCannotShowBecomeQuestionMarks() throws IOException {
    String text = write(report("C₆H₅COOH", List.of(100, 100, 0), "", ""));
    assertTrue(text.contains("(C?H?COOH) Tj"));
  }

  @Test
  void unwritablePathThrowsUncheckedIo() {
    CompletionReport report = report("Pre-lab", List.of(100, 100, 0), "", "");
    assertThrows(UncheckedIOException.class, () -> writer.write(report, dir.toString()));
  }

  @Test
  void pathTheSystemRejectsThrowsUncheckedIo() {
    // Like "Pre-lab 3: Extraction Lab.pdf" on Windows; a NUL is rejected on every system.
    CompletionReport report = report("Pre-lab", List.of(100, 100, 0), "", "");
    assertThrows(UncheckedIOException.class,
        () -> writer.write(report, dir.resolve("out").toString() + "\0.pdf"));
  }

  @Test
  void secondLineMarksTheFileAsBinary() throws IOException {
    String text = write(report("Pre-lab", List.of(100, 100, 0), "", ""));
    assertTrue(text.startsWith("%PDF-1.4\n%âãÏÓ\n"));
  }

  /** Writes the report and reads it back one char per byte, so offsets match. */
  private String write(CompletionReport report) throws IOException {
    Path file = dir.resolve("out.pdf");
    writer.write(report, file.toString());
    return new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
  }

  private static CompletionReport report(String title, List<Integer> parts, String recovery,
      String range) {
    return new CompletionReport(title, "1001234567", "susiloca", LocalDate.of(2026, 11, 30),
        LocalDateTime.of(2026, 12, 1, 15, 4), 100,
        List.of("Part A", "Part B", "IR Spectrum (optional)"), parts, 'A', recovery, range);
  }

  private static int count(String text, String part) {
    return text.split(Pattern.quote(part), -1).length - 1;
  }
}
