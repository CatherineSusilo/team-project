package data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PdfNotebookWriterTest {
  /** One drawn piece of text: font, size, rise, x, y and the text. */
  private static final Pattern PIECE = Pattern.compile(
      "BT /(F\\d) ([\\d.]+) Tf (-?[\\d.]+) Ts ([\\d.]+) ([\\d.]+) Td \\((.*?)\\) Tj ET");

  @TempDir
  Path dir;

  private final PdfNotebookWriter writer = new PdfNotebookWriter();

  @Test
  void writesTitleAndNotes() throws IOException {
    String text = write("<pre>hello</pre>");
    assertTrue(text.contains("(Pre-lab 3: Extraction Lab) Tj"));
    assertTrue(text.contains("(Lab notebook) Tj"));
    assertTrue(text.contains("(hello) Tj"));
    assertTrue(text.contains("/BaseFont /Courier "));
  }

  @Test
  void stylesUseTheMatchingCourier() throws IOException {
    String text = write("<pre><b>b</b> <i>i</i> <b><i>bi</i></b> plain</pre>");
    assertTrue(text.contains("/F4 11 Tf 0 Ts 72 "), "bold b is Courier-Bold");
    assertTrue(Pattern.compile("/F5 11 Tf 0 Ts [\\d.]+ [\\d.]+ Td \\(i\\)").matcher(text).find());
    assertTrue(Pattern.compile("/F6 11 Tf 0 Ts [\\d.]+ [\\d.]+ Td \\(bi\\)").matcher(text).find());
    assertTrue(Pattern.compile("/F3 11 Tf 0 Ts [\\d.]+ [\\d.]+ Td \\(plain\\)").matcher(text)
        .find());
  }

  @Test
  void underlineAndStrikeDrawLines() throws IOException {
    assertEquals(0, count(write("<pre>plain</pre>"), " l S"));
    assertEquals(2, count(write("<pre><u>u</u> <s>s</s></pre>"), " l S"));
  }

  @Test
  void equationsUseSubscriptsAndArrows() throws IOException {
    String text = write("<pre><img alt=\"\\mathrm{2H_{2} + O_{2} \\rightarrow 2H_{2}O}\">"
        + "</pre>");
    assertTrue(text.contains("/F3 8 Tf -3 Ts"), "subscripts are small and lowered");
    assertTrue(text.contains("(2H) Tj"));
    assertTrue(text.contains("(2) Tj"));
    assertTrue(Pattern.compile("/F7 11 Tf 0 Ts [\\d.]+ [\\d.]+ Td \\(\u00ae\\)").matcher(text)
        .find(), "the arrow is Symbol's arrowright");

    String charge = write("<pre><img alt=\"\\mathrm{Cu^{2+}}\"></pre>");
    assertTrue(charge.contains("/F3 8 Tf 4 Ts"), "charges are small and raised");
    assertTrue(charge.contains("(2+) Tj"));
  }

  @Test
  void degreesAndEscapedCharactersBecomeText() throws IOException {
    String text = write("<pre><img alt=\"\\mathrm{100^{\\circ}C, 5\\%}\"></pre>");
    assertTrue(text.contains("(100\u00b0C,) Tj"), text);
    assertTrue(text.contains("(5%) Tj"), text);
  }

  @Test
  void blankLinesAndSpacesAreKept() throws IOException {
    String text = write("<pre>a<br><br>  b</pre>");
    Matcher a = Pattern.compile("([\\d.]+) ([\\d.]+) Td \\(a\\)").matcher(text);
    Matcher b = Pattern.compile("([\\d.]+) ([\\d.]+) Td \\(b\\)").matcher(text);
    assertTrue(a.find() && b.find());
    assertEquals(30, Double.parseDouble(a.group(2)) - Double.parseDouble(b.group(2)), 0.01,
        "a blank line between them");
    assertEquals(72 + 2 * 6.6, Double.parseDouble(b.group(1)), 0.01, "two leading spaces");
  }

  @Test
  void longLinesWrapWithoutLosingWords() throws IOException {
    String text = write("<pre>" + "word ".repeat(60) + "a".repeat(100) + "</pre>");
    Matcher piece = PIECE.matcher(text);
    int words = 0;
    int as = 0;
    double lowest = 1000;
    while (piece.find()) {
      double size = Double.parseDouble(piece.group(2));
      double x = Double.parseDouble(piece.group(4));
      String s = piece.group(6);
      if (piece.group(1).equals("F3")) {
        assertTrue(x + s.length() * 0.6 * size <= 540.01, "inside the margin: " + s);
        words += s.equals("word") ? 1 : 0;
        as += s.replace("word", "").length();
        lowest = Math.min(lowest, Double.parseDouble(piece.group(5)));
      }
    }
    assertEquals(60, words);
    assertEquals(100, as, "the long word is split, not cut");
    assertTrue(lowest < 680 - 15 * 4, "it took several lines");
  }

  @Test
  void manyLinesMakeMorePages() throws IOException {
    String text = write("<pre>" + "line<br>".repeat(120) + "</pre>");
    assertTrue(text.contains("/Count 3 "), "41 + 44 + 35 lines");
    assertEquals(3, count(text, "/Contents "));
    assertEquals(120, count(text, "(line) Tj"));
  }

  @Test
  void xrefOffsetsPointAtEveryObject() throws IOException {
    String text = write("<pre>" + "line<br>".repeat(120) + "</pre>");
    Matcher start = Pattern.compile("startxref\n(\\d+)\n").matcher(text);
    assertTrue(start.find());
    int xref = Integer.parseInt(start.group(1));
    Matcher size = Pattern.compile("xref\n0 (\\d+)\n").matcher(text.substring(xref));
    assertTrue(size.find());
    int objects = Integer.parseInt(size.group(1)) - 1;
    assertEquals(2 + 7 + 2 * 3, objects, "catalog, pages, 7 fonts, 3 pages with contents");
    Matcher rows = Pattern.compile("(\\d{10}) 00000 n \n").matcher(text.substring(xref));
    for (int object = 1; object <= objects; object++) {
      assertTrue(rows.find(), "row " + object);
      assertTrue(text.startsWith(object + " 0 obj", Integer.parseInt(rows.group(1))),
          "object " + object);
    }
  }

  @Test
  void typedArrowsDeltaAndSubscriptsAreDrawnNotQuestionMarks() throws IOException {
    // Typed or pasted in the notes, and the ↑ the LaTeX-mode button inserts as is.
    String text = write("<pre>ΔH → H₂O, Cu²⁺<br><img alt=\"CO_2↑\"></pre>");
    assertTrue(!text.contains("(?") && !text.contains("?)"), "nothing prints as ?");
    assertTrue(Pattern.compile("/F7 11 Tf 0 Ts [\\d.]+ [\\d.]+ Td \\(D\\)").matcher(text).find(),
        "Δ is Symbol's Delta");
    assertTrue(Pattern.compile("/F7 11 Tf 0 Ts [\\d.]+ [\\d.]+ Td \\(\u00ae\\)").matcher(text)
        .find(), "→ is Symbol's arrowright");
    assertTrue(Pattern.compile("/F7 11 Tf 0 Ts [\\d.]+ [\\d.]+ Td \\(\u00ad\\)").matcher(text)
        .find(), "↑ is Symbol's arrowup");
    assertTrue(Pattern.compile("/F3 8 Tf -3 Ts [\\d.]+ [\\d.]+ Td \\(2\\)").matcher(text)
        .find(), "₂ is a lowered 2");
    assertTrue(Pattern.compile("/F3 8 Tf 4 Ts [\\d.]+ [\\d.]+ Td \\(2\\+\\)").matcher(text)
        .find(), "²⁺ is a raised 2+");
  }

  @Test
  void tabsGoToTheNextTabStop() throws IOException {
    // The notebook's tab stops are every 72 px, so every 72 pt here.
    String text = write("<pre>\tx<br>a\tb</pre>");
    Matcher x = Pattern.compile("([\\d.]+) [\\d.]+ Td \\(x\\)").matcher(text);
    Matcher b = Pattern.compile("([\\d.]+) [\\d.]+ Td \\(b\\)").matcher(text);
    assertTrue(x.find() && b.find());
    assertEquals(144, Double.parseDouble(x.group(1)), 0.01);
    assertEquals(144, Double.parseDouble(b.group(1)), 0.01);
  }

  @Test
  void aHugeWordDoesNotOverflowTheStack() throws Exception {
    Throwable[] failure = new Throwable[1];
    // A small stack, like a busy Swing thread, so splitting line by line must not recurse.
    Thread thread = new Thread(null, () -> {
      try {
        write("<pre>" + "a".repeat(200_000) + "</pre>");
      } catch (Throwable e) {
        failure[0] = e;
      }
    }, "small stack", 128 * 1024);
    thread.start();
    thread.join();
    assertEquals(null, failure[0]);
  }

  @Test
  void pathTheSystemRejectsThrowsUncheckedIo() {
    assertThrows(UncheckedIOException.class, () -> writer.write("Pre-lab",
        "<pre>hi</pre>", dir.resolve("out").toString() + "\0.pdf"));
  }

  /** Writes notes under the Pre-lab 3 title and reads them back one char per byte. */
  private String write(String html) throws IOException {
    Path file = dir.resolve("notes.pdf");
    writer.write("Pre-lab 3: Extraction Lab", html, file.toString());
    return new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
  }

  private static int count(String text, String part) {
    return text.split(Pattern.quote(part), -1).length - 1;
  }
}
