package adapter.presenter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import adapter.viewmodel.DashboardViewModel;
import adapter.viewmodel.ModuleState;
import java.util.List;
import org.junit.jupiter.api.Test;
import usecase.exportnotebook.ExportNotebookOutputData;

class ExportNotebookPresenterTest {
  private final DashboardViewModel viewModel = new DashboardViewModel();
  private final ExportNotebookPresenter presenter = new ExportNotebookPresenter(viewModel);
  private final List<ModuleState> modules = List.of(new ModuleState("Pre-lab", "", "Complete",
      true, "", List.of(), List.of(), List.of(), List.of(), ""));
  private int fired;

  ExportNotebookPresenterTest() {
    viewModel.setState(modules, "old");
    viewModel.addPropertyChangeListener(event -> fired++);
  }

  @Test
  void successClearsTheMessageAndKeepsTheCards() {
    presenter.prepareSuccessView(new ExportNotebookOutputData("/tmp/x.pdf"));
    assertEquals("", viewModel.getMessage());
    assertEquals(modules, viewModel.getModules());
    assertEquals(1, fired);
  }

  @Test
  void failShowsTheError() {
    presenter.prepareFailView("Couldn't save the PDF. Please try again.");
    assertEquals("Couldn't save the PDF. Please try again.", viewModel.getMessage());
    assertEquals(modules, viewModel.getModules());
    assertEquals(1, fired);
  }
}
