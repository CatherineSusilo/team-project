package usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompletionReportTest {

  @Test
  void keepsItsOwnCopyOfTheParts() {
    List<String> titles = new ArrayList<>(List.of("Part A"));
    List<Integer> progress = new ArrayList<>(List.of(100));
    CompletionReport report = new CompletionReport("Pre-lab", "1001234567", "susiloca",
        LocalDate.of(2026, 11, 30), LocalDateTime.of(2026, 12, 1, 15, 4), 100, titles, progress,
        'A', "", "");
    titles.add("Part B");
    progress.set(0, 0);
    assertEquals(List.of("Part A"), report.getPartTitles());
    assertEquals(List.of(100), report.getPartProgress());
  }
}
