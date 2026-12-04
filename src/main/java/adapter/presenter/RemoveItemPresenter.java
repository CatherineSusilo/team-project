package adapter.presenter;

import adapter.viewmodel.LabViewModel;
import usecase.removeitem.RemoveItemOutputBoundary;
import usecase.removeitem.RemoveItemOutputData;

/**
 * Writes the result of the RemoveItem use case to the shared lab view model.
 */
public class RemoveItemPresenter implements RemoveItemOutputBoundary {

  private final LabViewModel viewModel;

  /**
   * Creates the presenter.
   *
   * @param viewModel the lab screen's view model
   */
  public RemoveItemPresenter(LabViewModel viewModel) {
    this.viewModel = viewModel;
  }

  @Override
  public void prepareSuccessView(RemoveItemOutputData out) {
    viewModel.setState(out.getState());
    viewModel.firePropertyChanged();
  }

  @Override
  public void prepareFailView(String error) {
    viewModel.setMessage(error);
    viewModel.firePropertyChanged();
  }
}
