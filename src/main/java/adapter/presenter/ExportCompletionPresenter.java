package adapter.presenter;

import adapter.viewmodel.DashboardViewModel;
import usecase.exportcompletion.ExportCompletionOutputBoundary;
import usecase.exportcompletion.ExportCompletionOutputData;

/**
 * Tells the export dialog whether the completion PDF was saved. The module cards and the banner
 * above them stay as they are.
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
    viewModel.setExportError("");
  }

  @Override
  public void prepareFailView(String error) {
    viewModel.setExportError(error);
  }
}
