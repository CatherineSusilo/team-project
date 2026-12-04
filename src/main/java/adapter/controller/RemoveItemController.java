package adapter.controller;

import usecase.removeitem.RemoveItemInputBoundary;
import usecase.removeitem.RemoveItemInputData;

/**
 * Passes the student's request to the RemoveItem use case.
 */
public class RemoveItemController {

  private final RemoveItemInputBoundary interactor;

  /**
   * Creates the controller.
   *
   * @param interactor the use case to call
   */
  public RemoveItemController(RemoveItemInputBoundary interactor) {
    this.interactor = interactor;
  }

  /**
   * Puts an item away, off the bench.
   *
   * @param itemId the item's id
   */
  public void execute(String itemId) {
    interactor.execute(new RemoveItemInputData(itemId));
  }
}
