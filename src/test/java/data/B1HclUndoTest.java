package data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import entity.AcidBaseRule;
import entity.ApiType;
import entity.ChemistryEngine;
import entity.ItemFactory;
import entity.ItemTemplates;
import entity.Lab;
import entity.LabItem;
import entity.Mixture;
import entity.StepStatus;
import entity.Substances;
import entity.UnknownSample;
import entity.Vec2;
import entity.Vessel;
import java.util.List;
import org.junit.jupiter.api.Test;
import usecase.transfercontents.TransferContentsInputData;
import usecase.transfercontents.TransferContentsInteractor;
import usecase.transfercontents.TransferContentsOutputBoundary;
import usecase.transfercontents.TransferContentsOutputData;
import usecase.transfercontents.TransferUnit;
import usecase.undo.UndoInputData;
import usecase.undo.UndoInteractor;
import usecase.undo.UndoOutputBoundary;
import usecase.undo.UndoOutputData;

/**
 * B1 with too many HCl drops, then Undo: the real Lab 3 lab, drops through TransferContents
 * and Undo through the same data access the app uses.
 */
class B1HclUndoTest {
  private static final int B1 = 9;

  private final InMemoryLabDataAccessObject dataAccess = new InMemoryLabDataAccessObject(
      List.of(PreLab3Quiz.module()), () -> new UnknownSample('A', ApiType.ASPIRIN));
  private String transferError;
  private String undoError;

  private final TransferContentsInteractor transfer = new TransferContentsInteractor(
      dataAccess, new TransferContentsOutputBoundary() {
        @Override
        public void prepareSuccessView(TransferContentsOutputData out) {
          transferError = null;
        }

        @Override
        public void prepareFailView(String error) {
          transferError = error;
        }
      }, new ChemistryEngine(List.of(new AcidBaseRule())));

  private final UndoInteractor undo = new UndoInteractor(dataAccess, new UndoOutputBoundary() {
    @Override
    public void prepareSuccessView(UndoOutputData out) {
      undoError = null;
    }

    @Override
    public void prepareFailView(String error) {
      undoError = error;
    }
  });

  /** A Lab 3 lab on B1 (A1-A9 done), with the basic aqueous layer in the test tube. */
  private void startAtB1() {
    String json = dataAccess.labJson.toJson(dataAccess.getLab())
        .replace("\"currentIndex\":0", "\"currentIndex\":" + B1)
        .replace("\"completedSteps\":[]", "\"completedSteps\":[0,1,2,3,4,5,6,7,8]");
    Lab lab = dataAccess.readLab(json);
    Vessel tube = (Vessel) put(lab, "test_tube");
    tube.setLabel("aqueous");
    new ChemistryEngine(List.of(new AcidBaseRule()))
        .addReagent(tube.getMixture(), Substances.NAOH, 0.5);
    tube.getMixture().add(Substances.WATER, 3);
    tube.getMixture().add(Substances.ASPIRIN, 0.150);
    tube.getMixture().mix(Mixture.FULL_MIX);
    put(lab, "hcl_bottle");
    dataAccess.saveLab(lab);
    dataAccess.markStepStart(B1);                     // what NavigateStep does on arriving
  }

  private static LabItem put(Lab lab, String templateId) {
    LabItem item = new ItemFactory().create(ItemTemplates.find(templateId).orElseThrow(),
        lab.getBench().nextId(templateId));
    lab.getBench().addItem(item, new Vec2(50, 50));
    return item;
  }

  private void drops(int count) {
    for (int i = 0; i < count; i++) {
      transfer.execute(new TransferContentsInputData("hcl_bottle-1", "test_tube-1", 1,
          TransferUnit.DROPS));
      assertNull(transferError, "drop " + (i + 1));
    }
  }

  private double hclMl() {
    Vessel tube = (Vessel) dataAccess.getLab().getBench().getItem("test_tube-1");
    return tube.getMixture().amountOf(Substances.HCL);       // what AmountRule measures
  }

  @Test
  void startsOnB1() {
    startAtB1();

    assertEquals(B1, dataAccess.getLab().getCurrentIndex());
  }

  @Test
  void tooManyDropsIsAMistake() {
    startAtB1();
    drops(25);

    assertEquals(StepStatus.MISTAKE, dataAccess.getLab().status());
  }

  @Test
  void undoingTheExtraDropsClearsTheMistake() {
    startAtB1();
    drops(25);

    for (int i = 0; i < 5; i++) {
      undo.execute(new UndoInputData());
      assertNull(undoError, "undo " + (i + 1));
    }

    assertNotEquals(StepStatus.MISTAKE, dataAccess.getLab().status(),
        dataAccess.getLab().message());
  }

  @Test
  void eachUndoTakesBackOneDrop() {
    startAtB1();
    drops(21);
    double before = hclMl();

    undo.execute(new UndoInputData());

    assertNull(undoError);
    assertEquals(before - 0.05, hclMl(), 1e-6);
  }
}
