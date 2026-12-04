package usecase.removeitem;

/**
 * Which item the student wants to put away.
 */
public class RemoveItemInputData {

  private final String itemId;

  /**
   * Creates the data.
   *
   * @param itemId the item's id, e.g. "pipette-2"
   */
  public RemoveItemInputData(String itemId) {
    this.itemId = itemId;
  }

  public String getItemId() {
    return itemId;
  }
}
