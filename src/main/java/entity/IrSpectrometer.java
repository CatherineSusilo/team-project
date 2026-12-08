package entity;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The IR spectrometer (B8). It scans a sample of the solid and shows the peaks of the drug in
 * it, which the student then labels.
 */
public class IrSpectrometer extends LabItem {
  private static final Map<ApiType, List<Peak>> PEAKS = Map.of(
      ApiType.ASPIRIN, List.of(
          new Peak(3000, "O-H (carboxylic acid)"),
          new Peak(1750, "C=O (ester)"),
          new Peak(1690, "C=O (carboxylic acid)"),
          new Peak(1605, "C=C (aromatic)")),
      ApiType.MEFENAMIC_ACID, List.of(
          new Peak(3310, "N-H (amine)"),
          new Peak(2900, "O-H (carboxylic acid)"),
          new Peak(1650, "C=O (carboxylic acid)"),
          new Peak(1575, "C=C (aromatic)")));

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
   * The labels a student can give a peak: every bond either drug shows, in
   * alphabetical order with none repeated, none telling which drug it is.
   *
   * @return the labels, e.g. "C=O (ester)"
   */
  public static List<String> labelChoices() {
    Set<String> labels = new TreeSet<>();
    for (List<Peak> peaks : PEAKS.values()) {
      for (Peak peak : peaks) {
        labels.add(peak.getCorrectLabel());
      }
    }
    return List.copyOf(labels);
  }

  /**
   * Scans the sample.
   *
   * @param sample what was loaded, e.g. the solid on the watch glass from B6
   * @return the peaks of the drug in it, highest wavenumber first, or none if there's no
   *     sample or no solid drug in it (a solution has no solid to load, like B7)
   */
  public List<Peak> scan(Mixture sample) {
    if (sample == null) {
      return List.of();
    }
    for (Map.Entry<ApiType, List<Peak>> drug : PEAKS.entrySet()) {
      if (sample.solidAmountOf(UnknownSample.drugOf(drug.getKey())) > 0) {
        return drug.getValue();
      }
    }
    return List.of();
  }
}
