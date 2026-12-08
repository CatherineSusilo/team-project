package adapter.viewmodel;

/**
 * One peak of the B8 IR spectrum, as the spectrum panel draws it. The views never import the use
 * case layer, so this has the same fields as the use case's peak data.
 */
public final class PeakState {

  private final double wavenumber;
  private final String chosenLabel;

  /**
   * Creates the state.
   *
   * @param wavenumber where the peak is, in cm⁻¹
   * @param chosenLabel the label the student gave it, or "" if none yet
   */
  public PeakState(double wavenumber, String chosenLabel) {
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
