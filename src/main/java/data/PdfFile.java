package data;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds a PDF by hand (PDF 1.4, US Letter pages, the 14 built-in fonts), so the PDF writers
 * need no library. Page text is Windows-1252; a character it can't show prints as "?".
 */
final class PdfFile {
  static final Charset WIN_ANSI = Charset.forName("windows-1252");

  private PdfFile() {
  }

  /**
   * Wraps pages of drawing commands in a PDF: catalog, page tree, the fonts, then each page and
   * its contents.
   *
   * @param baseFonts built-in font names, used in page text as /F1, /F2, ... in this order
   * @param pages each page's drawing commands
   * @return the PDF's bytes
   */
  static byte[] build(List<String> baseFonts, List<String> pages) {
    int fonts = baseFonts.size();
    List<byte[]> objects = new ArrayList<>();
    objects.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
    StringBuilder kids = new StringBuilder();
    for (int p = 0; p < pages.size(); p++) {
      kids.append(p == 0 ? "" : " ").append(3 + fonts + 2 * p).append(" 0 R");
    }
    objects.add(ascii("<< /Type /Pages /Kids [" + kids + "] /Count " + pages.size() + " >>"));
    StringBuilder resources = new StringBuilder();
    for (int i = 0; i < fonts; i++) {
      String name = baseFonts.get(i);
      // Symbol has its own built-in encoding.
      objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /" + name
          + (name.equals("Symbol") ? "" : " /Encoding /WinAnsiEncoding") + " >>"));
      resources.append(" /F").append(i + 1).append(' ').append(3 + i).append(" 0 R");
    }
    for (int p = 0; p < pages.size(); p++) {
      objects.add(ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
          + "/Resources << /Font <<" + resources + " >> >> /Contents " + (4 + fonts + 2 * p)
          + " 0 R >>"));
      objects.add(stream(pages.get(p).getBytes(WIN_ANSI)));
    }

    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.writeBytes(ascii("%PDF-1.4\n"));
    // A comment of bytes over 127, so file transfer tools treat the PDF as binary.
    out.writeBytes(new byte[] {'%', (byte) 0xE2, (byte) 0xE3, (byte) 0xCF, (byte) 0xD3, '\n'});
    List<Integer> offsets = new ArrayList<>();
    for (int i = 0; i < objects.size(); i++) {
      offsets.add(out.size());
      out.writeBytes(ascii((i + 1) + " 0 obj\n"));
      out.writeBytes(objects.get(i));
      out.writeBytes(ascii("\nendobj\n"));
    }
    int xref = out.size();
    // Every xref row is exactly 20 bytes, including the space before the newline.
    StringBuilder tail = new StringBuilder("xref\n0 " + (objects.size() + 1)
        + "\n0000000000 65535 f \n");
    for (int offset : offsets) {
      tail.append(String.format(Locale.ROOT, "%010d 00000 n \n", offset));
    }
    tail.append("trailer << /Size ").append(objects.size() + 1).append(" /Root 1 0 R >>\n")
        .append("startxref\n").append(xref).append("\n%%EOF\n");
    out.writeBytes(ascii(tail.toString()));
    return out.toByteArray();
  }

  /**
   * Adds one piece of text to a page.
   *
   * @param out the page's drawing commands
   * @param font the font's resource name, e.g. "F1"
   * @param size the text size in points
   * @param x where the text starts, in points from the left
   * @param y the text's baseline, in points from the bottom
   * @param s the text
   */
  static void text(StringBuilder out, String font, double size, double x, double y, String s) {
    out.append("BT /").append(font).append(' ').append(num(size)).append(" Tf ")
        .append(num(x)).append(' ').append(num(y)).append(" Td (").append(escape(s))
        .append(") Tj ET\n");
  }

  /**
   * Writes a number the short way PDF reads it: "72", or "85.2", never "85.20000001".
   *
   * @param value the number
   * @return it rounded to 0.01
   */
  static String num(double value) {
    return BigDecimal.valueOf(Math.round(value * 100) / 100.0).stripTrailingZeros()
        .toPlainString();
  }

  /**
   * Escapes text for a PDF string: backslashes and parentheses end or change one.
   *
   * @param s the text
   * @return the escaped text
   */
  static String escape(String s) {
    return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
  }

  /**
   * Saves a PDF.
   *
   * @param filePath where to save it
   * @param pdf the PDF's bytes
   * @throws UncheckedIOException if the file can't be written, or the system rejects its name
   */
  static void write(String filePath, byte[] pdf) {
    try {
      Files.write(Path.of(filePath), pdf);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (InvalidPathException e) {
      // A name the system won't allow, like one with ":" on Windows.
      throw new UncheckedIOException(new IOException(e));
    }
  }

  private static byte[] stream(byte[] content) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.writeBytes(ascii("<< /Length " + content.length + " >> stream\n"));
    out.writeBytes(content);
    out.writeBytes(ascii("\nendstream"));
    return out.toByteArray();
  }

  private static byte[] ascii(String s) {
    return s.getBytes(StandardCharsets.US_ASCII);
  }
}
