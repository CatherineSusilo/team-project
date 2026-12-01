package adapter.presenter;

import adapter.viewmodel.DashboardViewModel;
import usecase.exportcompletion.ExportCompletionOutputBoundary;
import usecase.exportcompletion.ExportCompletionOutputData;

/**
 * Tells the dashboard whether the completion PDF was saved. The module cards stay as they are.
 */
public class ExportCompletionPresenter implements ExportCompletionOutputBoundary {
  private final DashboardViewModel viewModel;

  /**
   * Creates the presenter.
   *
   * @param viewModel the dashboard's view model
   */
  public ExportCompletionPresenter(DashboardViewModel viewModel) {
    this.viewModel = viewModel;
  }

  @Override
  public void prepareSuccessView(ExportCompletionOutputData out) {
    viewModel.setState(viewModel.getModules(), "");
    viewModel.firePropertyChanged();
  }

  @Override
  public void prepareFailView(String error) {
    viewModel.setState(viewModel.getModules(), error);
    viewModel.firePropertyChanged();
  }
}
