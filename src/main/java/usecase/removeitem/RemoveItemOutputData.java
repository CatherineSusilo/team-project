package usecase.removeitem;

import usecase.LabStateData;

/**
 * The lab after an item was put away.
 */
public class RemoveItemOutputData {

  private final LabStateData state;

  /**
   * Creates the data.
   *
   * @param state how the lab looks now
   */
  public RemoveItemOutputData(LabStateData state) {
    this.state = state;
  }

  public LabStateData getState() {
    return state;
  }
}
