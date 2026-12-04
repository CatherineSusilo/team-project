package usecase.removeitem;

/**
 * What the RemoveItem use case tells the presenter.
 */
public interface RemoveItemOutputBoundary {

  /**
   * Shows the lab without the item.
   *
   * @param out the new state
   */
  void prepareSuccessView(RemoveItemOutputData out);

  /**
   * Shows why the item can't be put away.
   *
   * @param error the reason
   */
  void prepareFailView(String error);
}
