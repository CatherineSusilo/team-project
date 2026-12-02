package entity;

/**
 * One peak in an IR spectrum (B8): where it is and what it shows, e.g. 1750 cm⁻¹ is the ester
 * C=O in aspirin.
 */
public final class Peak {
  private final double wavenumber;
  private final String correctLabel;

  /**
   * Creates the peak.
   *
   * @param wavenumber where it is, in cm⁻¹
   * @param correctLabel the bond it shows, e.g. "C=O (ester)"
   */
  public Peak(double wavenumber, String correctLabel) {
    this.wavenumber = wavenumber;
    this.correctLabel = correctLabel;
  }

  public double getWavenumber() {
    return wavenumber;
  }

  public String getCorrectLabel() {
    return correctLabel;
  }
}
