package data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import usecase.NotebookDocumentWriter;

/**
 * Saves a lab notebook as a PDF: the module title, then the notes with their bold, italic,
 * underline and strikethrough, wrapped to the page and onto more pages as needed.
 *
 * <p>The notes are in Courier, where every character is 0.6 em wide, so wrapping needs no font
 * metrics. Equations get small lowered subscripts, small raised charges and arrows from the
 * Symbol font (which has no equilibrium harpoons, so ⇌ is drawn as ⇔).
 *
 * <p>It reads the notebook's saved form: everything inside {@code <pre>}, styles as
 * {@code <b> <i> <u> <s>}, line breaks as {@code <br>} and each equation as
 * {@code <img alt="LaTeX">}.
 */
public class PdfNotebookWriter implements NotebookDocumentWriter {
  private static final List<String> FONTS = List.of("Helvetica-Bold", "Helvetica", "Courier",
      "Courier-Bold", "Courier-Oblique", "Courier-BoldOblique", "Symbol");
  private static final String SYMBOL = "F7";
  private static final double SIZE = 11;
  private static final double SMALL = 8;     // sub- and superscripts
  private static final double LEADING = 15;
  private static final double LEFT = 72;
  private static final double RIGHT = 540;
  private static final double TOP = 720;
  private static final double BOTTOM = 72;
  private static final double TAB = 72;      // the notebook's tab stops are every 72 px
  private static final int NORMAL = 0;
  private static final int SUB = -3;         // text rise in points
  private static final int SUP = 4;
  private static final Pattern TOKENS = Pattern.compile("<(/?)(\\w+)([^>]*)>|[^<]+");
  private static final Pattern ALT = Pattern.compile("alt=\"([^\"]*)\"");
  private static final Pattern PIECES = Pattern.compile("\\s+|\\S+");
  private static final List<String> STYLE_TAGS = List.of("b", "i", "u", "s");
  /** LaTeX arrows and Δ, as the Symbol font's character codes. */
  private static final Map<String, Character> SYMBOLS = Map.of("rightarrow", '®',
      "leftarrow", '¬', "uparrow", '­', "downarrow", '¯',
      "rightleftharpoons", 'Û', "Delta", 'D');
  /** The same symbols typed or pasted as characters (⇔ and ⇌ share Symbol's ⇔). */
  private static final Map<Character, Character> TYPED_SYMBOLS = Map.of(
      '→', SYMBOLS.get("rightarrow"), '←', SYMBOLS.get("leftarrow"),
      '↑', SYMBOLS.get("uparrow"), '↓', SYMBOLS.get("downarrow"),
      '⇌', SYMBOLS.get("rightleftharpoons"), '⇔', SYMBOLS.get("rightleftharpoons"),
      'Δ', SYMBOLS.get("Delta"));
  private static final String SUBSCRIPTS = "₀₁₂₃₄₅₆₇₈₉₊₋";
  private static final String SUPERSCRIPTS = "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻";
  private static final String SCRIPT_TEXT = "0123456789+-";
  /** Those characters' widths in the Symbol font, in thousandths of the text size. */
  private static final Map<Character, Integer> SYMBOL_WIDTHS = Map.of('®', 987,
      '¬', 987, '­', 603, '¯', 603, 'Û', 1042, 'D', 612);

  @Override
  public void write(String moduleTitle, String notebookHtml, String filePath) {
    PdfFile.write(filePath, PdfFile.build(FONTS, new Layout(moduleTitle).pages(
        lines(notebookHtml))));
  }

  /** A stretch of text drawn one way. */
  private static final class Run {
    private final String text;
    private final boolean[] style;   // bold, italic, underline, strike
    private final int rise;
    private final boolean symbol;

    private Run(String text, boolean[] style, int rise, boolean symbol) {
      this.text = text;
      this.style = style.clone();
      this.rise = rise;
      this.symbol = symbol;
    }

    private Run with(String other) {
      return new Run(other, style, rise, symbol);
    }

    private double size() {
      return rise == NORMAL ? SIZE : SMALL;
    }

    private double width() {
      if (!symbol) {
        return text.length() * 0.6 * size();
      }
      double width = 0;
      for (char c : text.toCharArray()) {
        width += SYMBOL_WIDTHS.get(c) * size() / 1000;
      }
      return width;
    }

    // Courier, Courier-Bold, Courier-Oblique, Courier-BoldOblique are F3 to F6.
    private String font() {
      return symbol ? SYMBOL : "F" + (3 + (style[0] ? 1 : 0) + (style[1] ? 2 : 0));
    }

    private boolean isSpace() {
      return !symbol && text.isBlank();
    }
  }

  // The notes as lines of runs, one line per <br>.
  private static List<List<Run>> lines(String html) {
    List<List<Run>> lines = new ArrayList<>();
    List<Run> line = new ArrayList<>();
    lines.add(line);
    boolean[] style = new boolean[4];
    Matcher token = TOKENS.matcher(html);
    while (token.find()) {
      String tag = token.group(2);
      if (tag == null) {
        line.addAll(typed(unescape(token.group()), style));
      } else if (tag.equals("br")) {
        line = new ArrayList<>();
        lines.add(line);
      } else if (tag.equals("img")) {
        Matcher alt = ALT.matcher(token.group(3));
        if (alt.find()) {
          line.addAll(equationRuns(unescape(alt.group(1))));
        }
      } else if (STYLE_TAGS.contains(tag)) {
        style[STYLE_TAGS.indexOf(tag)] = token.group(1).isEmpty();
      }
    }
    return lines;
  }

  /**
   * Splits text into runs Courier and Symbol can draw: typed arrows and Δ become Symbol runs,
   * and subscript or superscript digits and signs (H₂O, Cu²⁺) become small lowered or raised
   * runs. Without this they'd print as "?".
   */
  private static List<Run> typed(String text, boolean[] style) {
    List<Run> runs = new ArrayList<>();
    int start = 0;
    int i = 0;
    while (i < text.length()) {
      char c = text.charAt(i);
      int rise = SUBSCRIPTS.indexOf(c) >= 0 ? SUB : SUPERSCRIPTS.indexOf(c) >= 0 ? SUP : NORMAL;
      if (rise == NORMAL && !TYPED_SYMBOLS.containsKey(c)) {
        i++;
        continue;
      }
      if (i > start) {
        runs.add(new Run(text.substring(start, i), style, NORMAL, false));
      }
      if (rise == NORMAL) {
        runs.add(new Run(String.valueOf(TYPED_SYMBOLS.get(c)), style, NORMAL, true));
        i++;
      } else {
        String scripts = rise == SUB ? SUBSCRIPTS : SUPERSCRIPTS;
        StringBuilder script = new StringBuilder();
        while (i < text.length() && scripts.indexOf(text.charAt(i)) >= 0) {
          script.append(SCRIPT_TEXT.charAt(scripts.indexOf(text.charAt(i))));
          i++;
        }
        runs.add(new Run(script.toString(), style, rise, false));
      }
      start = i;
    }
    if (start < text.length()) {
      runs.add(new Run(text.substring(start), style, NORMAL, false));
    }
    return runs;
  }

  private static String unescape(String html) {
    return html.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        .replace("&amp;", "&");
  }

  /**
   * Turns an equation's LaTeX into runs. Handles what the equation box writes: subscripts,
   * charges, arrows, degrees, dots and escaped characters. Any other LaTeX prints as typed.
   */
  private static List<Run> equationRuns(String latex) {
    String s = latex.strip();
    if (s.startsWith("\\mathrm{") && s.endsWith("}")) {
      s = s.substring("\\mathrm{".length(), s.length() - 1);
    }
    boolean[] plainStyle = new boolean[4];
    List<Run> runs = new ArrayList<>();
    StringBuilder plain = new StringBuilder();
    int i = 0;
    while (i < s.length()) {
      char c = s.charAt(i);
      if ((c == '_' || c == '^') && i + 1 < s.length()) {
        int end;
        String arg;
        if (s.charAt(i + 1) == '{') {
          int close = s.indexOf('}', i + 2);
          end = close < 0 ? s.length() : close + 1;
          arg = s.substring(i + 2, close < 0 ? s.length() : close);
        } else {
          end = i + 2;
          arg = s.substring(i + 1, end);
        }
        if (c == '^' && arg.equals("\\circ")) {
          plain.append('°');
        } else {
          flush(plain, runs);
          runs.add(new Run(arg, plainStyle, c == '_' ? SUB : SUP, false));
        }
        i = end;
      } else if (c == '\\' && i + 1 < s.length()) {
        int end = i + 1;
        while (end < s.length() && Character.isLetter(s.charAt(end))) {
          end++;
        }
        String name = s.substring(i + 1, end);
        if (name.isEmpty()) {
          // An escaped character, like \%.
          plain.append(s.charAt(i + 1));
          end = i + 2;
        } else if (SYMBOLS.containsKey(name)) {
          flush(plain, runs);
          runs.add(new Run(String.valueOf(SYMBOLS.get(name)), plainStyle, NORMAL, true));
        } else if (name.equals("cdot")) {
          plain.append('·');
        } else {
          plain.append('\\').append(name);
        }
        i = end;
      } else {
        if (c != '{' && c != '}') {
          plain.append(c);
        }
        i++;
      }
    }
    flush(plain, runs);
    return runs;
  }

  // Ends a stretch of plain equation text, with runs of spaces as one.
  private static void flush(StringBuilder plain, List<Run> runs) {
    if (plain.length() > 0) {
      runs.addAll(typed(plain.toString().replaceAll(" +", " "), new boolean[4]));
      plain.setLength(0);
    }
  }

  /** Places runs on pages, left to right and top to bottom. */
  private static final class Layout {
    private final List<String> pages = new ArrayList<>();
    private StringBuilder page = new StringBuilder();
    private double penX = LEFT;
    private double penY = TOP - 40;

    private Layout(String title) {
      PdfFile.text(page, "F1", 18, LEFT, TOP, title);
      page.append("0.35 g\n");
      PdfFile.text(page, "F2", 11, LEFT, TOP - 18, "Lab notebook");
      page.append("0 g\n");
    }

    private List<String> pages(List<List<Run>> lines) {
      for (List<Run> line : lines) {
        for (List<Run> word : words(line)) {
          double width = 0;
          for (Run run : word) {
            width += widthAt(run);
          }
          if (penX + width > RIGHT + 0.01 && penX > LEFT) {
            newLine();
            if (word.get(0).isSpace()) {
              continue;   // a wrapped line doesn't start with the space it wrapped at
            }
          }
          for (Run run : word) {
            place(run);
          }
        }
        newLine();
      }
      pages.add(page.toString());
      return pages;
    }

    // Splits a line into words and spaces; a word keeps its subscripts and arrows together.
    private static List<List<Run>> words(List<Run> line) {
      List<List<Run>> words = new ArrayList<>();
      List<Run> word = new ArrayList<>();
      for (Run run : line) {
        List<Run> pieces = new ArrayList<>();
        if (run.symbol || run.rise != NORMAL) {
          pieces.add(run);
        } else {
          Matcher piece = PIECES.matcher(run.text);
          while (piece.find()) {
            pieces.add(run.with(piece.group()));
          }
        }
        for (Run piece : pieces) {
          if (piece.isSpace()) {
            if (!word.isEmpty()) {
              words.add(word);
              word = new ArrayList<>();
            }
            words.add(List.of(piece));
          } else {
            word.add(piece);
          }
        }
      }
      if (!word.isEmpty()) {
        words.add(word);
      }
      return words;
    }

    // How wide a run is where the pen is now: a tab reaches the next tab stop.
    private double widthAt(Run run) {
      if (!run.isSpace()) {
        return run.width();
      }
      double at = penX;
      for (char c : run.text.toCharArray()) {
        at = c == '\t' ? LEFT + (Math.floor((at - LEFT) / TAB + 0.001) + 1) * TAB
            : at + 0.6 * run.size();
      }
      return at - penX;
    }

    // Draws a run, splitting one that doesn't fit (only a word longer than a line gets here)
    // line by line in a loop, so even a huge word can't overflow the stack.
    private void place(Run run) {
      if (run.isSpace()) {
        if (widthAt(run) > RIGHT - penX + 0.01) {
          newLine();   // spaces past the end of a line aren't drawn
        } else {
          draw(run, widthAt(run));
        }
        return;
      }
      if (run.symbol) {
        draw(run, run.width());
        return;
      }
      int from = 0;
      while (true) {
        int fits = (int) ((RIGHT - penX + 0.01) / (0.6 * run.size()));
        if (run.text.length() - from <= fits) {
          Run rest = from == 0 ? run : run.with(run.text.substring(from));
          draw(rest, rest.width());
          return;
        }
        if (fits > 0) {
          Run part = run.with(run.text.substring(from, from + fits));
          draw(part, part.width());
          from += fits;
        }
        newLine();
      }
    }

    private void draw(Run run, double width) {
      if (penY < BOTTOM) {
        pages.add(page.toString());
        page = new StringBuilder();
        penY = TOP;
      }
      if (!run.isSpace()) {
        page.append("BT /").append(run.font()).append(' ').append(PdfFile.num(run.size()))
            .append(" Tf ").append(run.rise).append(" Ts ").append(PdfFile.num(penX)).append(' ')
            .append(PdfFile.num(penY)).append(" Td (").append(PdfFile.escape(run.text))
            .append(") Tj ET\n");
      }
      if (run.style[2]) {
        line(penX, penX + width, penY - 2);
      }
      if (run.style[3]) {
        line(penX, penX + width, penY + 3.5);
      }
      penX += width;
    }

    private void line(double from, double to, double at) {
      page.append("0.5 w ").append(PdfFile.num(from)).append(' ').append(PdfFile.num(at))
          .append(" m ").append(PdfFile.num(to)).append(' ').append(PdfFile.num(at))
          .append(" l S\n");
    }

    private void newLine() {
      penX = LEFT;
      penY -= LEADING;
    }
  }
}
