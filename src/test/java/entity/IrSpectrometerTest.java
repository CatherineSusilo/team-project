package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests the IR spectrometer (B8): it shows the peaks of the drug in the sample. */
class IrSpectrometerTest {
  private final IrSpectrometer spectrometer =
      new IrSpectrometer("ir_spectrometer-1", new Vec2(0, 0));
  private final Mixture sample = new Mixture();

  @Test
  void aspirinShowsItsFourPeaks() {
    sample.add(Substances.ASPIRIN, 0.15);
    List<Peak> peaks = spectrometer.scan(sample);
    assertEquals(4, peaks.size());
    assertEquals(1750, peaks.get(1).getWavenumber(), 1e-9);
    assertEquals("C=O (ester)", peaks.get(1).getCorrectLabel());
  }

  @Test
  void mefenamicAcidShowsItsFourPeaks() {
    sample.add(Substances.MEFENAMIC_ACID, 0.15);
    List<Peak> peaks = spectrometer.scan(sample);
    assertEquals(4, peaks.size());
    assertEquals(3310, peaks.get(0).getWavenumber(), 1e-9);
    assertEquals("N-H (amine)", peaks.get(0).getCorrectLabel());
  }

  @Test
  void aSampleWithNoDrugShowsNoPeaks() {
    sample.add(Substances.WATER, 1);
    assertTrue(spectrometer.scan(sample).isEmpty());
  }

  @Test
  void noSampleShowsNoPeaks() {
    assertTrue(spectrometer.scan(null).isEmpty());
  }

  @Test
  void dissolvedDrugShowsNoPeaks() {
    sample.add(Substances.ETHER, 2);
    sample.add(Substances.ASPIRIN, 0.15);
    sample.mix(Mixture.FULL_MIX);                        // the aspirin dissolves in the ether
    assertTrue(spectrometer.scan(sample).isEmpty());
  }
}
