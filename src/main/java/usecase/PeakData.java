package usecase;

/**
 * One peak of the B8 IR spectrum, as the views need to see it: where it is and the label the
 * student gave it.
 */
public final class PeakData {

  private final double wavenumber;
  private final String chosenLabel;

  /**
   * Creates the data.
   *
   * @param wavenumber where the peak is, in cm⁻¹
   * @param chosenLabel the label the student gave it, or "" if none yet
   */
  public PeakData(double wavenumber, String chosenLabel) {
    this.wavenumber = wavenumber;
    this.chosenLabel = chosenLabel;
  }

  public double getWavenumber() {
    return wavenumber;
  }

  public String getChosenLabel() {
    return chosenLabel;
  }
}
