package adapter.presenter;

import adapter.viewmodel.DashboardViewModel;
import usecase.exportnotebook.ExportNotebookOutputBoundary;
import usecase.exportnotebook.ExportNotebookOutputData;

/**
 * Tells the dashboard whether the notebook PDF was saved. The module cards stay as they are.
 */
public class ExportNotebookPresenter implements ExportNotebookOutputBoundary {
  private final DashboardViewModel viewModel;

  /**
   * Creates the presenter.
   *
   * @param viewModel the dashboard's view model
   */
  public ExportNotebookPresenter(DashboardViewModel viewModel) {
    this.viewModel = viewModel;
  }

  @Override
  public void prepareSuccessView(ExportNotebookOutputData out) {
    viewModel.setState(viewModel.getModules(), "");
    viewModel.firePropertyChanged();
  }

  @Override
  public void prepareFailView(String error) {
    viewModel.setState(viewModel.getModules(), error);
    viewModel.firePropertyChanged();
  }
}
