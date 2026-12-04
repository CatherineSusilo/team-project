package adapter.presenter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import adapter.viewmodel.LabViewModel;
import data.Lab3Definition;
import entity.ApiType;
import entity.UnknownSample;
import org.junit.jupiter.api.Test;
import usecase.LabStateMapper;
import usecase.removeitem.RemoveItemOutputData;

class RemoveItemPresenterTest {

  private final LabViewModel viewModel = new LabViewModel();
  private final RemoveItemPresenter presenter = new RemoveItemPresenter(viewModel);

  @Test
  void puttingSomethingAwayShowsTheBenchWithoutIt() {
    presenter.prepareSuccessView(new RemoveItemOutputData(LabStateMapper.from(
        Lab3Definition.create(new UnknownSample('A', ApiType.ASPIRIN)))));

    assertEquals(0, viewModel.getStepIndex());
  }

  @Test
  void aRefusalShowsWhy() {
    presenter.prepareFailView("Empty it first.");

    assertEquals("Empty it first.", viewModel.getMessage());
  }
}
