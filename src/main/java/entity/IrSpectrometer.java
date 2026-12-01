package entity;

import java.util.List;

/**
 * The IR spectrometer (B8). It scans a sample of the solid and shows the peaks of the drug in
 * it, which the student then labels.
 */
public class IrSpectrometer extends LabItem {
  private static final List<Peak> ASPIRIN_PEAKS = List.of(
      new Peak(3000, "O-H (carboxylic acid)"),
      new Peak(1750, "C=O (ester)"),
      new Peak(1690, "C=O (carboxylic acid)"),
      new Peak(1605, "C=C (aromatic)"));
  private static final List<Peak> MEFENAMIC_ACID_PEAKS = List.of(
      new Peak(3310, "N-H (amine)"),
      new Peak(2900, "O-H (carboxylic acid)"),
      new Peak(1650, "C=O (carboxylic acid)"),
      new Peak(1575, "C=C (aromatic)"));

  /**
   * Creates the spectrometer.
   *
   * @param id a unique id, e.g. "ir_spectrometer-1"
   * @param position where it sits on the bench
   */
  public IrSpectrometer(String id, Vec2 position) {
    super(id, ItemType.IR_SPECTROMETER, position);
  }

  /**
   * Scans the sample.
   *
   * @param sample what was loaded, e.g. the solid on the watch glass from B6
   * @return the peaks of the drug in it, highest wavenumber first, or none if there's no
   *     sample or no drug in it
   */
  public List<Peak> scan(Mixture sample) {
    if (sample == null) {
      return List.of();
    }
    for (ApiType api : ApiType.values()) {
      if (sample.amountOf(UnknownSample.drugOf(api)) > 0) {
        return api == ApiType.ASPIRIN ? ASPIRIN_PEAKS : MEFENAMIC_ACID_PEAKS;
      }
    }
    return List.of();
  }
}
