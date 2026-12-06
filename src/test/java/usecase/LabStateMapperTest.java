package usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import data.Lab3Definition;
import entity.Action;
import entity.ActionKind;
import entity.ApiType;
import entity.Bench;
import entity.ItemFactory;
import entity.ItemTemplates;
import entity.Lab;
import entity.LabItem;
import entity.LabStep;
import entity.Peak;
import entity.Range;
import entity.Scale;
import entity.StockBottle;
import entity.Substances;
import entity.UnknownSample;
import entity.Vec2;
import entity.Vessel;
import java.util.List;
import org.junit.jupiter.api.Test;

class LabStateMapperTest {

  private static Lab lab() {
    return Lab3Definition.create(new UnknownSample('A', ApiType.ASPIRIN));
  }

  private static <T> T put(Lab lab, String templateId) {
    String id = lab.getBench().nextId(templateId);
    LabItem item = new ItemFactory().create(
        ItemTemplates.find(templateId).orElseThrow(), id);
    lab.getBench().addItem(item, new Vec2(50, 50));
    @SuppressWarnings("unchecked")
    T typed = (T) item;
    return typed;
  }

  private static ItemData find(LabStateData state, String id) {
    return state.getItems().stream().filter(item -> item.getId().equals(id)).findFirst()
        .orElseThrow();
  }

  @Test
  void listsEveryStepTitleSoTheManualCanShowThemAll() {
    LabStateData state = LabStateMapper.from(lab());

    assertEquals(17, state.getStepTitles().size());
    assertTrue(state.getStepTitles().get(0).startsWith("A1"));
  }

  @Test
  void aVesselsLabelShowsOnItsItem() {
    Lab lab = lab();
    Vessel tube = put(lab, "conical_tube");
    tube.setLabel("A");

    assertEquals("A", find(LabStateMapper.from(lab), "conical_tube-1").getLabel());
  }

  @Test
  void aTubeSaysHowManyDropsOfEachReagentAreInIt() {
    Lab lab = lab();
    Vessel tube = put(lab, "test_tube");
    tube.getMixture().add(Substances.HCL, 15 * StockBottle.DROP_ML);   // 15 drops, then Done
    tube.getMixture().add(Substances.HCL, 8 * StockBottle.DROP_ML);    // 8 more

    ItemData shown = find(LabStateMapper.from(lab), "test_tube-1");

    assertEquals(23, shown.dropsOf("HCl"));
    assertEquals(0, shown.dropsOf("NaOH"));
  }

  @Test
  void aDropperBottleSaysWhatItHolds() {
    Lab lab = lab();
    put(lab, "hcl_bottle");

    assertEquals("HCl", find(LabStateMapper.from(lab), "hcl_bottle-1").getSubstance());
  }

  @Test
  void aPouredVesselReportsItsLayersCoverAndColdness() {
    Lab lab = lab();
    Vessel tube = put(lab, "conical_tube");
    tube.getMixture().add(Substances.WATER, 2);
    tube.cover();
    tube.makeCold();

    ItemData item = find(LabStateMapper.from(lab), "conical_tube-1");

    assertEquals(1, item.getLayerPhases().size());
    assertEquals(2, item.getLayerVolumes().get(0), 0.0001);
    assertFalse(item.hasSolid());
    assertTrue(item.isCovered());
    assertTrue(item.isCold());
  }

  @Test
  void aScaleReportsItsDisplay() {
    Lab lab = lab();
    Vessel beaker = put(lab, "beaker");
    Scale scale = put(lab, "scale");
    scale.place(beaker.getId());

    assertEquals("30.000", find(LabStateMapper.from(lab), "scale-1").getDisplay());
  }

  @Test
  void meltingRangeIsBlankUntilMeasured() {
    assertEquals("", LabStateMapper.from(lab()).getMeltingRange());
  }

  @Test
  void showsTheMeasuredMeltingRange() {
    Lab lab = lab();
    lab.getRecord().setMeltingRange(new Range(125, 132));
    assertEquals("125-132 °C", LabStateMapper.from(lab).getMeltingRange());
  }

  @Test
  void percentRecoveryIsBlankBeforeB6() {
    assertEquals("", LabStateMapper.from(lab()).getPercentRecovery());
  }

  @Test
  void percentRecoveryIsBlankWhenOnlyTheEmptyGlassIsWeighed() {
    Lab lab = lab();
    lab.getRecord().setStartMassG(0.200);                        // A4
    lab.getRecord().setWatchGlassMassG(20.000);                  // B5
    lab.getRecord().setFinalMassG(20.000);                       // the empty glass again
    assertEquals("", LabStateMapper.from(lab).getPercentRecovery());
  }

  @Test
  void showsThePercentRecoveryOnceTheProductIsWeighed() {
    Lab lab = lab();
    lab.getRecord().setStartMassG(0.200);
    lab.getRecord().setWatchGlassMassG(20.000);
    lab.getRecord().setFinalMassG(20.150);                       // 0.150 g of solid
    assertEquals("75.0%", LabStateMapper.from(lab).getPercentRecovery());
  }

  @Test
  void noRecoveryWarningAtOrUnderOneHundredPercent() {
    Lab lab = lab();
    lab.getRecord().setStartMassG(0.200);
    lab.getRecord().setWatchGlassMassG(20.000);
    lab.getRecord().setFinalMassG(20.200);                       // exactly 100%
    assertEquals("100.0%", LabStateMapper.from(lab).getPercentRecovery());
    assertEquals("", LabStateMapper.from(lab).getRecoveryWarning());
  }

  @Test
  void warnsWhenTheRecoveryIsOverOneHundredPercent() {
    Lab lab = lab();
    lab.getRecord().setStartMassG(0.200);
    lab.getRecord().setWatchGlassMassG(20.000);
    lab.getRecord().setFinalMassG(20.210);                       // a wet solid weighs too much
    assertEquals("105.0%", LabStateMapper.from(lab).getPercentRecovery());
    assertEquals("Over 100%: is the solid fully dry?",
        LabStateMapper.from(lab).getRecoveryWarning());
  }

  @Test
  void noRecoveryWarningBeforeTheProductIsWeighed() {
    assertEquals("", LabStateMapper.from(lab()).getRecoveryWarning());
  }

  @Test
  void noPeaksBeforeTheScan() {
    assertTrue(LabStateMapper.from(lab()).getPeaks().isEmpty());
  }

  @Test
  void showsEachPeakWithTheLabelChosenSoFar() {
    Lab lab = lab();
    lab.getRecord().setPeaks(List.of(new Peak(1750, "C=O (ester)"),
        new Peak(1605, "C=C (aromatic)")));
    lab.getRecord().setPeakLabel(1750, "C=O (ester)");

    List<PeakData> peaks = LabStateMapper.from(lab).getPeaks();

    assertEquals(2, peaks.size());
    assertEquals(1750, peaks.get(0).getWavenumber(), 1e-9);
    assertEquals("C=O (ester)", peaks.get(0).getChosenLabel());
    assertEquals("", peaks.get(1).getChosenLabel());                // not labelled yet
  }

  @Test
  void a1ShowsTheStudentsOwnBatchLetter() {
    LabStateData state = LabStateMapper.from(
        Lab3Definition.create(new UnknownSample('B', ApiType.ASPIRIN)));

    assertEquals("Record your batch letter, B, in your notebook.", state.getInstruction());
    assertEquals("Write your batch letter, B, in your notebook, then press Next.",
        state.getMessage());
  }

  @Test
  void a2ShowsTheStudentsOwnBatchLetter() {
    Lab lab = Lab3Definition.create(new UnknownSample('B', ApiType.ASPIRIN));
    lab.advance();                                    // A1 is done as soon as it's shown

    LabStateData state = LabStateMapper.from(lab);

    assertEquals("Label the conical tube \"B\" and the test tube \"aqueous\".",
        state.getInstruction());
    assertFalse(state.getMessage().contains(UnknownSample.BATCH), state.getMessage());
  }

  @Test
  void aMistakeThatRepeatsTheHintShowsTheLetterToo() {
    Lab lab = Lab3Definition.create(new UnknownSample('B', ApiType.ASPIRIN));
    lab.advance();
    // a pour isn't part of A2, so OrderRule repeats A2's hint as the mistake
    lab.record(new Action(ActionKind.MOVE_LIQUID, "x", "y", 1, null, ""));

    String message = LabStateMapper.from(lab).getMessage();

    assertTrue(message.contains("conical tube \"B\""), message);
  }

  @Test
  void aLabWithNoUnknownStillShowsItsSteps() {
    // a save with no "unknown" field loads with a null unknown
    LabStateData state = LabStateMapper.from(Lab3Definition.create(null));

    assertEquals("Record your batch letter, A or B, in your notebook.", state.getInstruction());
    assertEquals("Write your batch letter, A or B, in your notebook, then press Next.",
        state.getMessage());
  }

  @Test
  void aTubeSaysHowManyTimesItWasStirred() {
    Lab lab = lab();
    Vessel tube = put(lab, "test_tube");
    tube.stir();
    tube.stir();

    assertEquals(2, find(LabStateMapper.from(lab), "test_tube-1").getStirs());
  }

  @Test
  void b1SaysHowManyStirsItAsksFor() {
    // the goal comes from B1 itself (Lab3Definition.B1_STIRS), not from its wording
    LabStep b1 = Lab3Definition.steps().stream()
        .filter(step -> step.getTitle().startsWith("B1")).findFirst().orElseThrow();
    Lab onB1 = new Lab(List.of(b1), new Bench(), new UnknownSample('A', ApiType.ASPIRIN));

    assertEquals(Lab3Definition.B1_STIRS, LabStateMapper.from(onB1).getStirGoal());
    assertEquals(0, LabStateMapper.from(lab()).getStirGoal());          // A1 doesn't stir
  }

  @Test
  void offersEveryPeakLabelOnceSoTheDropDownDoesNotGiveTheDrugAway() {
    List<String> choices = LabStateMapper.from(lab()).getPeakLabelChoices();

    assertEquals(List.of("C=C (aromatic)", "C=O (carboxylic acid)", "C=O (ester)", "N-H (amine)",
        "O-H (carboxylic acid)"), choices);
  }

  @Test
  void carriesTheBatchTheDrugAndTheGuessForTheEndScreen() {
    Lab lab = lab();
    lab.getRecord().setGuessCorrect(true);

    LabStateData state = LabStateMapper.from(lab);

    assertEquals('A', state.getBatch());
    assertEquals("Aspirin", state.getApi());
    assertTrue(state.isGuessCorrect());
  }

  @Test
  void aLabWithNoUnknownHasNoBatchOrDrugToShow() {
    LabStateData state = LabStateMapper.from(Lab3Definition.create(null));

    assertEquals(' ', state.getBatch());
    assertEquals("", state.getApi());
    assertFalse(state.isGuessCorrect());
  }
}
