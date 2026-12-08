package adapter.viewmodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data.Lab3Definition;
import entity.ApiType;
import entity.Lab;
import entity.Peak;
import entity.UnknownSample;
import java.util.List;
import org.junit.jupiter.api.Test;
import usecase.LabStateMapper;

/** Tests that the lab view model keeps what the B8 spectrum panel and End screen need. */
class LabViewModelTest {

  @Test
  void startsWithNoPeaksChoicesOrDrug() {
    LabViewModel viewModel = new LabViewModel();

    assertTrue(viewModel.getPeaks().isEmpty());
    assertTrue(viewModel.getPeakLabelChoices().isEmpty());
    assertEquals("", viewModel.getApi());
  }

  @Test
  void keepsTheChoicesAndTheEndScreenFacts() {
    LabViewModel viewModel = new LabViewModel();

    viewModel.setState(LabStateMapper.from(
        Lab3Definition.create(new UnknownSample('B', ApiType.MEFENAMIC_ACID))));

    assertEquals(5, viewModel.getPeakLabelChoices().size());
    assertEquals('B', viewModel.getBatch());
    assertEquals("Mefenamic acid", viewModel.getApi());
  }

  @Test
  void keepsEachScannedPeakWithItsChosenLabel() {
    Lab lab = Lab3Definition.create(new UnknownSample('A', ApiType.ASPIRIN));
    lab.getRecord().setPeaks(List.of(new Peak(1750, "C=O (ester)"), new Peak(3000, "O-H")));
    lab.getRecord().setPeakLabel(1750, "C=O (ester)");
    LabViewModel viewModel = new LabViewModel();

    viewModel.setState(LabStateMapper.from(lab));

    assertEquals(2, viewModel.getPeaks().size());
    assertEquals(1750, viewModel.getPeaks().get(0).getWavenumber(), 1e-9);
    assertEquals("C=O (ester)", viewModel.getPeaks().get(0).getChosenLabel());
    assertEquals("", viewModel.getPeaks().get(1).getChosenLabel());
  }
}
