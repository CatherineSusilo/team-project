package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import adapter.viewmodel.PeakState;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests the B8 spectrum panel: a drop-down per peak that waits for the scan to finish. */
class SpectrumPanelTest {

  private static final List<String> CHOICES = List.of("C=O (ester)", "O-H (carboxylic acid)");
  private final List<String> labelled = new ArrayList<>();
  private final SpectrumPanel panel = new SpectrumPanel(
      (wavenumber, label) -> labelled.add(String.format("%.0f=%s", wavenumber, label)));

  private static List<PeakState> peaks(String first, String second) {
    return List.of(new PeakState(3000, first), new PeakState(1750, second));
  }

  @Test
  void hasNoDropDownsBeforeTheScan() {
    panel.showPeaks(List.of(), CHOICES);

    assertTrue(panel.getBoxes().isEmpty());
    assertFalse(panel.isScanning());
  }

  @Test
  void aNewScanDrawsFirstAndOnlyThenLetsTheStudentLabel() {
    panel.showPeaks(peaks("", ""), CHOICES);

    assertTrue(panel.isScanning());
    assertFalse(panel.getBoxes().get(0).isEnabled());

    panel.finishScan();

    assertFalse(panel.isScanning());
    assertTrue(panel.getBoxes().get(0).isEnabled());
    assertEquals(3, panel.getBoxes().get(0).getItemCount());   // "Choose a bond..." + 2
  }

  @Test
  void pickingABondSendsThatPeakAndLabel() {
    panel.showPeaks(peaks("", ""), CHOICES);
    panel.finishScan();

    panel.getBoxes().get(1).setSelectedItem("C=O (ester)");

    assertEquals(List.of("1750=C=O (ester)"), labelled);
  }

  @Test
  void aLabelledPeakShowsItsLabelAndIsLocked() {
    panel.showPeaks(peaks("", ""), CHOICES);
    panel.finishScan();

    panel.showPeaks(peaks("", "C=O (ester)"), CHOICES);

    assertEquals("C=O (ester)", panel.getBoxes().get(1).getSelectedItem());
    assertFalse(panel.getBoxes().get(1).isEnabled());
    assertTrue(panel.getBoxes().get(0).isEnabled());
    assertTrue(labelled.isEmpty());
  }

  @Test
  void undoingTheScanClearsItAndTheNextScanDrawsAgain() {
    panel.showPeaks(peaks("", ""), CHOICES);
    panel.finishScan();
    panel.showPeaks(List.of(), CHOICES);

    assertTrue(panel.getBoxes().isEmpty());

    panel.showPeaks(peaks("", ""), CHOICES);

    assertTrue(panel.isScanning());
  }
}
