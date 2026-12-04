package usecase.removeitem;

/**
 * What the controller asks the RemoveItem use case to do.
 */
public interface RemoveItemInputBoundary {

  /**
   * Puts an item away, off the bench.
   *
   * @param in which item
   */
  void execute(RemoveItemInputData in);
}
