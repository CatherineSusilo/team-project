package data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import entity.AcidBaseRule;
import entity.Action;
import entity.ActionKind;
import entity.AmountRule;
import entity.ApiType;
import entity.Bench;
import entity.BuchnerFunnel;
import entity.CheckStep;
import entity.ChemistryEngine;
import entity.ClampStand;
import entity.FiltrationFlask;
import entity.IceBath;
import entity.ItemFactory;
import entity.ItemTemplates;
import entity.ItemType;
import entity.Lab;
import entity.LabItem;
import entity.LabStep;
import entity.Mixture;
import entity.MultiPartStep;
import entity.Operation;
import entity.PasteurPipette;
import entity.Peak;
import entity.Range;
import entity.Scale;
import entity.StepStatus;
import entity.StirStep;
import entity.StockBottle;
import entity.Substances;
import entity.UnknownSample;
import entity.VacuumTap;
import entity.Vec2;
import entity.Vessel;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class Lab3DefinitionTest {

  @Test
  void hasSeventeenStepsNumberedInOrderAndOnlyTheIrStepIsOptional() {
    List<LabStep> steps = Lab3Definition.steps();

    assertEquals(17, steps.size());
    for (int i = 0; i < steps.size(); i++) {
      assertEquals(i, steps.get(i).getId());
      assertEquals(i == 16, steps.get(i).isOptional());
    }
  }

  @Test
  void startsOnTheFirstStepWithTheUnknownVialOnTheBench() {
    Lab lab = Lab3Definition.create(new UnknownSample('A', ApiType.ASPIRIN));

    assertEquals(0, lab.getCurrentIndex());
    assertEquals(1, lab.getBench().countOf("unknown_vial"));
    assertTrue(lab.currentStep().getTitle().startsWith("A1"));
  }

  @Test
  void everyTrayTemplateExists() {
    for (LabStep step : Lab3Definition.steps()) {
      for (String templateId : step.getTrayTemplates()) {
        assertTrue(ItemTemplates.find(templateId).isPresent(), templateId);
      }
    }
  }

  @Test
  void theSecondStepNeedsBothTubes() {
    Lab lab = Lab3Definition.create(new UnknownSample('A', ApiType.ASPIRIN));
    assertTrue(lab.advance());
    assertEquals(StepStatus.INCOMPLETE, lab.status());

    ((Vessel) take(lab, "conical_tube")).setLabel("A");
    assertEquals(StepStatus.INCOMPLETE, lab.status());           // the test tube is missing
    ((Vessel) take(lab, "test_tube")).setLabel("aqueous");

    assertEquals(StepStatus.COMPLETE, lab.status());
    assertFalse(lab.currentStep().getTrayTemplates().isEmpty());
  }

  // ----- A1-A4 -----

  private static final int A1 = 0;
  private static final int A2 = 1;
  private static final int A3 = 2;
  private static final int A4 = 3;

  /** A lab on just this step, with an empty bench. */
  private static Lab at(int step) {
    return new Lab(List.of(Lab3Definition.steps().get(step)), new Bench(),
        new UnknownSample('A', ApiType.ASPIRIN));
  }

  @Test
  void a1IsAPromptThatIsDoneStraightAway() {
    assertEquals(StepStatus.COMPLETE, at(A1).status());           // nothing to check
  }

  @Test
  void a2NeedsBothLabels() {
    Lab lab = at(A2);
    Vessel conical = (Vessel) take(lab, "conical_tube");
    Vessel testTube = (Vessel) take(lab, "test_tube");
    conical.setLabel("a");                                       // batch A, any case
    assertEquals(StepStatus.INCOMPLETE, lab.status());
    testTube.setLabel("Aqueous");
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void a2WrongBatchLetterIsNotDone() {
    Lab lab = at(A2);
    ((Vessel) take(lab, "conical_tube")).setLabel("B");
    ((Vessel) take(lab, "test_tube")).setLabel("aqueous");
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  /** A3's two cylinders, labelled, with water and ether poured in. */
  private static Vessel[] cylinders(Lab lab, double waterMl, double etherMl) {
    Vessel water = (Vessel) take(lab, "cylinder");
    Vessel ether = (Vessel) take(lab, "cylinder");
    water.setLabel("water");
    ether.setLabel("ether");
    water.getMixture().add(Substances.WATER, waterMl);
    ether.getMixture().add(Substances.ETHER, etherMl);
    return new Vessel[] {water, ether};
  }

  @Test
  void a3IsDoneWithLabelsAboutSixMlEachAndTheEtherCovered() {
    Lab lab = at(A3);
    Vessel[] both = cylinders(lab, 6, 6);
    assertEquals(StepStatus.INCOMPLETE, lab.status());           // ether not covered yet
    both[1].cover();
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void a3TooLittleWaterIsNotDone() {
    Lab lab = at(A3);
    cylinders(lab, 3, 6)[1].cover();
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void a3TooMuchEtherInTheEtherCylinderIsFlagged() {
    Lab lab = at(A3);
    Vessel[] both = cylinders(lab, 6, 8);                       // 8 mL of ether
    Action pour = new Action(ActionKind.MOVE_LIQUID, "pipette-1", both[1].getId(), 2, null, "");
    assertEquals("That's too much: 8.0 mL, and the most is 7.0 mL. Undo and add less.",
        new AmountRule().check(lab, pour));
  }

  @Test
  void a3AboutSixMlOfEtherIsNotFlagged() {
    Lab lab = at(A3);
    Vessel[] both = cylinders(lab, 6, 6);
    Action pour = new Action(ActionKind.MOVE_LIQUID, "pipette-1", both[1].getId(), 2, null, "");
    assertNull(new AmountRule().check(lab, pour));
  }

  @Test
  void a3FillingFromTheBottleBelongsToA3() {
    LabStep a3 = Lab3Definition.steps().get(A3);
    assertTrue(a3.expects(new Action(ActionKind.ADD, "water_bottle-1", "cylinder-1", 6, null,
        "")));
    assertTrue(a3.expects(new Action(ActionKind.USE, "cylinder-2", null, 0, Operation.COVER,
        "")));
  }

  /** A spatula scoop of the unknown into the tube (what TransferContents does and records). */
  private static void scoop(Lab lab, Vessel conical, double grams) {
    lab.getUnknown().addTo(conical.getMixture(), grams);
    lab.record(new Action(ActionKind.MOVE_LIQUID, "unknown_vial-1", conical.getId(), grams,
        null, ""));
  }

  @Test
  void a4IsDoneAtAbout0200GramsOnTheTaredScale() {
    Lab lab = at(A4);
    Scale scale = (Scale) take(lab, "scale");
    Vessel beaker = (Vessel) take(lab, "beaker");
    Vessel conical = (Vessel) take(lab, "conical_tube");
    beaker.hold(conical.getId());
    scale.place(beaker.getId());
    scale.tare(lab.getBench());
    scoop(lab, conical, 0.150);
    assertEquals(StepStatus.INCOMPLETE, lab.status());           // not enough yet
    scoop(lab, conical, 0.050);
    assertEquals(StepStatus.COMPLETE, lab.status());
    assertEquals(0.200, lab.getRecord().getStartMassG(), 1e-9);
  }

  @Test
  void a4ScoopingMoreAfterItIsDoneIsFlagged() {
    Lab lab = at(A4);
    take(lab, "unknown_vial");                                   // unknown_vial-1
    Scale scale = (Scale) take(lab, "scale");
    Vessel beaker = (Vessel) take(lab, "beaker");
    Vessel conical = (Vessel) take(lab, "conical_tube");
    beaker.hold(conical.getId());
    scale.place(beaker.getId());
    scale.tare(lab.getBench());
    scoop(lab, conical, 0.200);
    assertEquals(StepStatus.COMPLETE, lab.status());
    lab.getUnknown().addTo(conical.getMixture(), 0.100);         // one scoop too many
    Action more = new Action(ActionKind.MOVE_LIQUID, "unknown_vial-1", conical.getId(), 0.100,
        null, "");
    assertEquals("Too much: 0.300 g", new AmountRule().check(lab, more));   // so it's undone
  }

  @Test
  void a4ScoopingTheRightAmountIsNotFlagged() {
    Lab lab = at(A4);
    take(lab, "unknown_vial");
    Vessel conical = (Vessel) take(lab, "conical_tube");
    lab.getUnknown().addTo(conical.getMixture(), 0.200);
    assertNull(new AmountRule().check(lab, new Action(ActionKind.MOVE_LIQUID,
        "unknown_vial-1", conical.getId(), 0.200, null, "")));
  }

  @Test
  void a4DoesNotMeasureLiquidAgainstTheUnknownsGrams() {
    Lab lab = at(A4);
    Vessel conical = (Vessel) take(lab, "conical_tube");
    conical.getMixture().add(Substances.WATER, 2);               // 2 mL isn't 2 g of unknown
    assertNull(new AmountRule().check(lab, new Action(ActionKind.MOVE_LIQUID, "pipette-1",
        conical.getId(), 2, null, "")));
  }

  @Test
  void a4WithoutTaringIsNotDone() {
    Lab lab = at(A4);
    Scale scale = (Scale) take(lab, "scale");
    Vessel beaker = (Vessel) take(lab, "beaker");
    Vessel conical = (Vessel) take(lab, "conical_tube");
    beaker.hold(conical.getId());
    scale.place(beaker.getId());
    scoop(lab, conical, 0.200);                                  // reads 36.200 g
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  // ----- A5-A7: dissolve, NaOH, mix -----

  private static final int A5 = 4;
  private static final int A6 = 5;
  private static final int A7 = 6;

  /** The conical tube after A4: the unknown in it, nothing else yet. */
  private static Vessel conicalWithUnknown(Lab lab) {
    Vessel conical = (Vessel) take(lab, "conical_tube");
    lab.getUnknown().addTo(conical.getMixture(), 0.200);
    return conical;
  }

  @Test
  void a5IsDoneWithAboutFourMlEtherTwoMlWaterAndFifteenMixes() {
    Lab lab = at(A5);
    Vessel conical = conicalWithUnknown(lab);
    conical.getMixture().add(Substances.ETHER, 4);
    conical.getMixture().add(Substances.WATER, 2);
    assertEquals(StepStatus.INCOMPLETE, lab.status());           // not mixed yet
    conical.getMixture().mix(15);
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void a5MixingBeforeTheWaterDoesNotCount() {
    Lab lab = at(A5);
    Vessel conical = conicalWithUnknown(lab);
    conical.getMixture().add(Substances.ETHER, 4);
    conical.getMixture().mix(15);
    conical.getMixture().add(Substances.WATER, 2);                // adding resets the mix
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void a5TooLittleEtherIsNotDone() {
    Lab lab = at(A5);
    Vessel conical = conicalWithUnknown(lab);
    conical.getMixture().add(Substances.ETHER, 2);
    conical.getMixture().add(Substances.WATER, 2);
    conical.getMixture().mix(15);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void a5TooMuchWaterIsFlagged() {
    Lab lab = at(A5);
    Vessel conical = conicalWithUnknown(lab);
    conical.getMixture().add(Substances.ETHER, 4);
    conical.getMixture().add(Substances.WATER, 5);              // the most is 2.5 mL
    Action pour = new Action(ActionKind.MOVE_LIQUID, "pipette-1", conical.getId(), 2, null,
        "");
    assertEquals("That's too much: 5.0 mL, and the most is 2.5 mL. Undo and add less.",
        new AmountRule().check(lab, pour));
  }

  @Test
  void a5ExpectsPouringAndMixing() {
    LabStep a5 = Lab3Definition.steps().get(A5);
    assertTrue(a5.expects(new Action(ActionKind.MOVE_LIQUID, "pipette-1", "conical_tube-1", 2,
        null, "")));
    assertTrue(a5.expects(new Action(ActionKind.MIX, "pipette-2", "conical_tube-1", 15, null,
        "")));
    assertTrue(a5.getTitle().startsWith("A5"));
  }

  @Test
  void a6IsDoneAfterTenDropsOfNaoh() {
    Lab lab = at(A6);
    Vessel conical = conicalWithUnknown(lab);
    conical.getMixture().add(Substances.NAOH, 9 * StockBottle.DROP_ML);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
    conical.getMixture().add(Substances.NAOH, StockBottle.DROP_ML);
    assertEquals(StepStatus.COMPLETE, lab.status());
    assertTrue(lab.currentStep().getTitle().startsWith("A6"));
  }

  @Test
  void a6AnEleventhDropOfNaohIsFlagged() {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(A6)), List.of(new AmountRule()),
        new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    Vessel conical = conicalWithUnknown(lab);
    conical.getMixture().add(Substances.NAOH, 11 * StockBottle.DROP_ML);
    lab.record(new Action(ActionKind.ADD, "naoh_bottle-1", conical.getId(),
        StockBottle.DROP_ML, null, ""));
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("That's more than 10 drops. Press Undo once for each extra drop.",
        lab.message());
  }

  @Test
  void a6LimitsTheNaohToTenDrops() {
    LabStep a6 = Lab3Definition.steps().get(A6);
    MultiPartStep parts = (MultiPartStep) a6;
    assertEquals(0.5, parts.getParts().get(0).amountRange().getHi(), 1e-9);  // AmountRule
    assertEquals(Substances.NAOH, parts.getParts().get(0).amountSubstance());
  }

  @Test
  void a7IsDoneAfterThirtyMixesOnceTheNaohIsIn() {
    Lab lab = at(A7);
    Vessel conical = conicalWithUnknown(lab);
    conical.getMixture().add(Substances.ETHER, 4);
    conical.getMixture().add(Substances.WATER, 2);
    conical.getMixture().mix(15);                                 // A5
    conical.getMixture().add(Substances.NAOH, 10 * StockBottle.DROP_ML);   // A6 resets the mix
    assertEquals(StepStatus.INCOMPLETE, lab.status());
    conical.getMixture().mix(Mixture.FULL_MIX);
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void a7TwentyNineMixesIsNotDone() {
    Lab lab = at(A7);
    Vessel conical = conicalWithUnknown(lab);
    conical.getMixture().add(Substances.WATER, 2);
    conical.getMixture().mix(29);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  // ----- A8: settle, then move the water layer -----

  private static final int A8 = 7;

  /** A8's bench: the conical tube just mixed in A7 (cloudy) and the empty test tube. */
  private static Lab atA8(Vessel conical, Vessel testTube) {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(A8)), new Bench(),
        new UnknownSample('A', ApiType.ASPIRIN));
    lab.getBench().addItem(conical, new Vec2(0, 0));
    lab.getBench().addItem(testTube, new Vec2(0, 0));
    conical.getMixture().add(Substances.WATER, 2);
    conical.getMixture().add(Substances.ETHER, 4);
    conical.getMixture().mix(Mixture.FULL_MIX);
    return lab;
  }

  @Test
  void a8WaitsForTheLayersThenNeedsTheWaterMoved() {
    Vessel conical = new Vessel("conical", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6);
    Vessel testTube = new Vessel("testTube", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);
    Lab lab = atA8(conical, testTube);
    assertEquals(1, lab.currentStep().waitMinutes(lab));   // the timer bar shows

    lab.advanceTime(1);                                     // the Wait use case
    assertEquals(0, lab.currentStep().waitMinutes(lab));
    assertEquals(StepStatus.INCOMPLETE, lab.status());     // settled, water not moved yet

    testTube.getMixture().pour(conical.getMixture().drawFromBottom(1.8));
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void a8TakingEtherIntoTheTestTubeIsNotDone() {
    Vessel conical = new Vessel("conical", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6);
    Vessel testTube = new Vessel("testTube", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);
    Lab lab = atA8(conical, testTube);
    lab.advanceTime(1);
    testTube.getMixture().pour(conical.getMixture().drawFromBottom(2));     // all the water
    testTube.getMixture().pour(conical.getMixture().drawFromBottom(0.5));   // then ether
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void a8ExpectsPouring() {
    LabStep a8 = Lab3Definition.steps().get(A8);
    assertTrue(a8.expects(new Action(ActionKind.MOVE_LIQUID, "conical", "pipette", 2, null,
        "")));
    assertTrue(a8.getTitle().startsWith("A8"));
  }

  // ----- A9: the second wash -----

  private static final int A9 = 8;

  /**
   * A9's bench after A8: 2 mL of water was moved to the test tube except 0.2 mL, and the ether
   * is left in the conical tube.
   */
  private static Lab atA9(Vessel conical, Vessel testTube) {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(A9)), new Bench(),
        new UnknownSample('A', ApiType.ASPIRIN));
    lab.getBench().addItem(conical, new Vec2(0, 0));
    lab.getBench().addItem(testTube, new Vec2(0, 0));
    conical.getMixture().add(Substances.WATER, 0.2);
    conical.getMixture().add(Substances.ETHER, 4);
    testTube.getMixture().add(Substances.WATER, 1.8);
    return lab;
  }

  /** Adds the wash water, mixes it and lets it settle. */
  private static void washAndSettle(Lab lab, Vessel conical, double waterMl) {
    conical.getMixture().add(Substances.WATER, waterMl);
    conical.getMixture().mix(Mixture.FULL_MIX);
    lab.advanceTime(Mixture.SETTLE_MINUTES);
  }

  @Test
  void a9IsNotDoneStraightAfterA8() {
    Vessel conical = new Vessel("conical", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6);
    Vessel testTube = new Vessel("testTube", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);
    Lab lab = atA9(conical, testTube);
    assertEquals(StepStatus.INCOMPLETE, lab.status());           // the wash is not in yet
  }

  @Test
  void a9IsDoneOnceTheWashWaterIsMovedToTheTestTube() {
    Vessel conical = new Vessel("conical", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6);
    Vessel testTube = new Vessel("testTube", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);
    Lab lab = atA9(conical, testTube);
    conical.getMixture().add(Substances.WATER, 2);
    conical.getMixture().mix(Mixture.FULL_MIX);
    assertEquals(1, lab.currentStep().waitMinutes(lab));         // the timer bar shows
    lab.advanceTime(Mixture.SETTLE_MINUTES);
    assertEquals(StepStatus.INCOMPLETE, lab.status());           // settled, water not moved

    testTube.getMixture().pour(conical.getMixture().drawFromBottom(2));
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void a9TooSmallAWashIsNotDone() {
    Vessel conical = new Vessel("conical", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6);
    Vessel testTube = new Vessel("testTube", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);
    Lab lab = atA9(conical, testTube);
    washAndSettle(lab, conical, 0.4);                            // 2.4 mL in both tubes
    testTube.getMixture().pour(conical.getMixture().drawFromBottom(0.6));
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void a9WithoutMixingIsNotDone() {
    Vessel conical = new Vessel("conical", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6);
    Vessel testTube = new Vessel("testTube", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);
    Lab lab = atA9(conical, testTube);
    conical.getMixture().add(Substances.WATER, 2);                // the A7 mix no longer counts
    testTube.getMixture().pour(conical.getMixture().drawFromBottom(2));
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void a9TakingEtherIntoTheTestTubeIsNotDone() {
    Vessel conical = new Vessel("conical", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6);
    Vessel testTube = new Vessel("testTube", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);
    Lab lab = atA9(conical, testTube);
    washAndSettle(lab, conical, 2);
    testTube.getMixture().pour(conical.getMixture().drawFromBottom(2.2));   // all the water
    testTube.getMixture().pour(conical.getMixture().drawFromBottom(0.5));   // then ether
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void a9ExpectsPouringAndMixing() {
    LabStep a9 = Lab3Definition.steps().get(A9);
    assertTrue(a9.expects(new Action(ActionKind.MOVE_LIQUID, "pipette-1", "conical_tube-1", 2,
        null, "")));
    assertTrue(a9.expects(new Action(ActionKind.MIX, "pipette-1", "conical_tube-1", 30, null,
        "")));
    assertTrue(a9.getTitle().startsWith("A9"));
  }

  // ----- A8 and A9 feedback, with every mistake rule -----

  /**
   * A8 or A9 with every rule: the conical tube with its water and ether layers (settled or
   * not), the test tube labelled "aqueous" in A2, and a pipette.
   */
  private static Lab separatingWithRules(int stepIndex, boolean settled) {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(stepIndex)), Lab3Definition.rules(),
        new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    Vessel conical = new Vessel("conical_tube-1", ItemType.CONICAL_TUBE, new Vec2(0, 0), 15, 6);
    conical.getMixture().add(Substances.WATER, 2);
    conical.getMixture().add(Substances.ETHER, 4);
    conical.getMixture().mix(Mixture.FULL_MIX);
    if (settled) {
      conical.getMixture().advance(Mixture.SETTLE_MINUTES);
    }
    lab.getBench().addItem(conical, new Vec2(0, 0));
    Vessel testTube = testTube();
    testTube.setLabel("aqueous");
    lab.getBench().addItem(testTube, new Vec2(0, 0));
    lab.getBench().addItem(new PasteurPipette("pipette-1", new Vec2(0, 0)), new Vec2(0, 0));
    return lab;
  }

  /** Draws from the bottom of the conical tube into the pipette (what TransferContents does). */
  private static void draw(Lab lab, double ml) {
    Vessel pipette = (Vessel) lab.getBench().getItem("pipette-1");
    pipette.getMixture().pour(((Vessel) lab.getBench().getItem("conical_tube-1")).getMixture()
        .drawFromBottom(ml));
    lab.record(new Action(ActionKind.MOVE_LIQUID, "conical_tube-1", "pipette-1", ml, null, ""));
  }

  /** Empties the pipette into the test tube. */
  private static void dispenseIntoTestTube(Lab lab) {
    Vessel pipette = (Vessel) lab.getBench().getItem("pipette-1");
    double ml = pipette.getMixture().totalVolume();
    ((Vessel) lab.getBench().getItem("test_tube-1")).getMixture()
        .pour(pipette.getMixture().drawFromBottom(ml));
    lab.record(new Action(ActionKind.MOVE_LIQUID, "pipette-1", "test_tube-1", ml, null, ""));
  }

  @Test
  void a8MovingOnlyTheWaterLayerIsNotAMistake() {
    Lab lab = separatingWithRules(A8, true);
    draw(lab, 1.8);                                               // the bottom layer is water
    dispenseIntoTestTube(lab);
    assertTrue(lab.status() != StepStatus.MISTAKE);
  }

  @Test
  void a8EtherInTheAqueousTubeIsFlagged() {
    Lab lab = separatingWithRules(A8, true);
    draw(lab, 2.0);                                               // all of the water layer
    dispenseIntoTestTube(lab);
    assertTrue(lab.status() != StepStatus.MISTAKE);               // fine so far
    draw(lab, 0.5);                                               // past the water: ether
    dispenseIntoTestTube(lab);
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("Ether got into the aqueous test tube. Undo and move only the water layer.",
        lab.message());
  }

  @Test
  void a8DrawingBeforeTheLayersSettleIsFlagged() {
    Lab lab = separatingWithRules(A8, false);                     // just mixed in A7
    draw(lab, 1.0);
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("Wait for the layers to separate.", lab.message());
  }

  @Test
  void a9EtherInTheAqueousTubeIsFlagged() {
    Lab lab = separatingWithRules(A9, true);
    draw(lab, 2.0);
    dispenseIntoTestTube(lab);
    draw(lab, 0.5);                                               // past the water: ether
    dispenseIntoTestTube(lab);
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("Ether got into the aqueous test tube. Undo and move only the water layer.",
        lab.message());
  }

  @Test
  void a9DrawingBeforeTheLayersSettleIsFlagged() {
    Lab lab = separatingWithRules(A9, false);                     // just mixed for the wash
    draw(lab, 1.0);
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("Wait for the layers to separate.", lab.message());
  }

  // ----- B1: 20 drops of HCl, then stir 5 times -----

  private static final int B1 = 9;

  /** B1's bench: the test tube with the basic water layers from A8/A9 (the drug dissolved). */
  private static Lab atB1(Vessel testTube) {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B1)), new Bench(),
        new UnknownSample('A', ApiType.ASPIRIN));
    lab.getBench().addItem(testTube, new Vec2(0, 0));
    new ChemistryEngine(List.of(new AcidBaseRule()))
        .addReagent(testTube.getMixture(), Substances.NAOH, 0.5);
    testTube.getMixture().add(Substances.WATER, 3);
    testTube.getMixture().add(Substances.ASPIRIN, 0.150);
    testTube.getMixture().mix(Mixture.FULL_MIX);
    return lab;
  }

  /** 20 drops of HCl into the test tube (what TransferContents does). */
  private static void addHcl(Vessel testTube) {
    new ChemistryEngine(List.of(new AcidBaseRule()))
        .addReagent(testTube.getMixture(), Substances.HCL, 20 * StockBottle.DROP_ML);
  }

  /** The stir rod on the test tube (what UseItem STIR does): it mixes, and only counts the
   * stir if it brings the drug out. */
  private static void stir(Vessel testTube, int times) {
    for (int i = 0; i < times; i++) {
      testTube.getMixture().mix(Mixture.FULL_MIX);
      if (StirStep.bringsDrugOut(testTube)) {
        testTube.stir();
      }
    }
  }

  private static Vessel testTube() {
    return new Vessel("test_tube-1", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8);
  }

  @Test
  void b1IsDoneAfterTwentyDropsAndFiveStirs() {
    Vessel testTube = testTube();
    Lab lab = atB1(testTube);
    addHcl(testTube);
    stir(testTube, 5);
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void b1IsNotDoneWithoutStirring() {
    Vessel testTube = testTube();
    Lab lab = atB1(testTube);
    addHcl(testTube);
    stir(testTube, 4);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b1IsNotDoneWithoutTheHcl() {
    Vessel testTube = testTube();
    Lab lab = atB1(testTube);
    stir(testTube, 5);                                           // no solid without the acid
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b1StirringBeforeTheHclDoesNotCount() {
    Vessel testTube = testTube();
    Lab lab = atB1(testTube);
    stir(testTube, 5);
    addHcl(testTube);                                            // the drug is still dissolved
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b1LimitsTheHclToTwentyDrops() {
    LabStep b1 = Lab3Definition.steps().get(B1);
    MultiPartStep parts = (MultiPartStep) b1;
    assertEquals(1.0, parts.getParts().get(0).amountRange().getHi(), 1e-9);   // 20 drops
    assertTrue(b1.expects(new Action(ActionKind.ADD, "hcl_bottle-1", "test_tube-1", 1, null,
        "")));
    assertTrue(b1.expects(new Action(ActionKind.USE, "test_tube-1", null, 0, Operation.STIR,
        "")));
  }

  @Test
  void b1ATwentyFirstDropOfHclIsFlagged() {
    Vessel testTube = testTube();
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B1)), List.of(new AmountRule()),
        new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    lab.getBench().addItem(testTube, new Vec2(0, 0));
    testTube.getMixture().add(Substances.HCL, 21 * StockBottle.DROP_ML);
    lab.record(new Action(ActionKind.ADD, "hcl_bottle-1", testTube.getId(),
        StockBottle.DROP_ML, null, ""));
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("That's more than 20 drops. Press Undo once for each extra drop.",
        lab.message());
  }

  @Test
  void b1StirringWithAUsedMixingPipetteAsksForTheStirRod() {
    Vessel testTube = testTube();
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B1)), Lab3Definition.rules(),
        new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    lab.getBench().addItem(testTube, new Vec2(0, 0));
    PasteurPipette pipette = new PasteurPipette("pipette-1", new Vec2(0, 0));
    pipette.markMixing("conical_tube-1");          // it mixed the conical tube in A5-A9
    lab.getBench().addItem(pipette, new Vec2(0, 0));
    lab.record(new Action(ActionKind.MIX, pipette.getId(), testTube.getId(), 5, null, ""));
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("Use the glass stir rod.", lab.message());   // not "Use a new pipette to mix."
  }

  // ----- B2: the ice bath and the filtration setup -----

  private static final int B2 = 10;

  /** Takes an item from the tray, like dragging it onto the bench. */
  private static LabItem take(Lab lab, String templateId) {
    Bench bench = lab.getBench();
    LabItem item = new ItemFactory().create(ItemTemplates.find(templateId).orElseThrow(),
        bench.nextId(templateId));
    bench.addItem(item, new Vec2(0, 0));
    return item;
  }

  /**
   * A lab on B2 with its items on the bench, nothing done yet: the test tube and two cylinders
   * from Task A, the ice bath, clamp stand, flask and funnel.
   */
  private static Lab atB2() {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B2)), new Bench(),
        new UnknownSample('A', ApiType.ASPIRIN));
    for (String templateId : List.of("test_tube", "cylinder", "cylinder", "ice_bath",
        "clamp_stand", "flask", "funnel")) {
      take(lab, templateId);
    }
    return lab;
  }

  private static IceBath bath(Lab lab) {
    return (IceBath) lab.getBench().getItem("ice_bath-1");
  }

  /** The test tube in the ice bath, then the timer bar's 10 minutes. */
  private static void coolTheTestTube(Lab lab) {
    bath(lab).immerse((Vessel) lab.getBench().getItem("test_tube-1"));
    lab.advanceTime(10);
  }

  /** Both cylinders into the ice bath (the time-saving tip). */
  private static void coolTheCylinders(Lab lab) {
    bath(lab).immerse((Vessel) lab.getBench().getItem("cylinder-1"));
    bath(lab).immerse((Vessel) lab.getBench().getItem("cylinder-2"));
  }

  /** Clamps the flask, puts the funnel on it and adds the paper (MoveItem's drops + UseItem). */
  private static void setUpTheFiltration(Lab lab) {
    ClampStand stand = (ClampStand) lab.getBench().getItem("clamp_stand-1");
    FiltrationFlask flask = (FiltrationFlask) lab.getBench().getItem("flask-1");
    stand.clamp(flask);
    flask.placeFunnel("funnel-1");
    ((BuchnerFunnel) lab.getBench().getItem("funnel-1")).addPaper();
  }

  @Test
  void b2IsNotDoneWithTheItemsJustOnTheBench() {
    assertEquals(StepStatus.INCOMPLETE, atB2().status());
  }

  @Test
  void b2IsDoneOnceAllThreePartsAreDone() {
    Lab lab = atB2();
    coolTheTestTube(lab);
    coolTheCylinders(lab);
    setUpTheFiltration(lab);
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void b2PartsCanBeDoneInAnyOrder() {
    Lab lab = atB2();
    setUpTheFiltration(lab);
    coolTheCylinders(lab);
    coolTheTestTube(lab);
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void b2IsNotDoneWithoutTheTenMinutes() {
    Lab lab = atB2();
    bath(lab).immerse((Vessel) lab.getBench().getItem("test_tube-1"));   // no wait yet
    coolTheCylinders(lab);
    setUpTheFiltration(lab);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b2IsNotDoneWithOnlyOneCylinderCooled() {
    Lab lab = atB2();
    coolTheTestTube(lab);
    bath(lab).immerse((Vessel) lab.getBench().getItem("cylinder-1"));
    setUpTheFiltration(lab);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b2IsNotDoneWithoutFilterPaper() {
    Lab lab = atB2();
    coolTheTestTube(lab);
    coolTheCylinders(lab);
    ClampStand stand = (ClampStand) lab.getBench().getItem("clamp_stand-1");
    FiltrationFlask flask = (FiltrationFlask) lab.getBench().getItem("flask-1");
    stand.clamp(flask);
    flask.placeFunnel("funnel-1");                               // no paper
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void pouringOntoTheFunnelBeforeThePaperIsInIsFlagged() {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B2)), Lab3Definition.rules(),
        new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    for (String templateId : List.of("test_tube", "clamp_stand", "flask", "funnel")) {
      take(lab, templateId);
    }
    ClampStand stand = (ClampStand) lab.getBench().getItem("clamp_stand-1");
    FiltrationFlask flask = (FiltrationFlask) lab.getBench().getItem("flask-1");
    stand.clamp(flask);
    flask.placeFunnel("funnel-1");                               // no paper yet
    lab.record(new Action(ActionKind.MOVE_LIQUID, "test_tube-1", "funnel-1", 3, null, ""));
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("There's no filter paper, so the solid went through. Undo and add the paper "
        + "first.", lab.message());                              // not B2's general hint
  }

  @Test
  void b2StaysDoneIfTheTubeIsLiftedOutAfterTheWait() {
    Lab lab = atB2();
    coolTheTestTube(lab);
    bath(lab).release("test_tube-1");                            // dragged out of the bath
    coolTheCylinders(lab);
    setUpTheFiltration(lab);
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void theTimerBarShowsOnceTheTestTubeIsInTheBath() {
    Lab lab = atB2();
    assertEquals(0, lab.currentStep().waitMinutes(lab));
    bath(lab).immerse((Vessel) lab.getBench().getItem("test_tube-1"));
    assertEquals(10, lab.currentStep().waitMinutes(lab));
    lab.advanceTime(10);                                         // the Wait use case
    assertEquals(0, lab.currentStep().waitMinutes(lab));
  }

  @Test
  void addingThePaperAndMovingThingsBelongToB2() {
    LabStep b2 = Lab3Definition.steps().get(B2);
    assertTrue(b2.expects(new Action(ActionKind.USE, "funnel-1", null, 0, Operation.ADD_PAPER,
        "")));
    assertTrue(b2.expects(new Action(ActionKind.MOVE, "test_tube-1", "ice_bath-1", 0, null,
        "")));
    assertFalse(b2.expects(new Action(ActionKind.MIX, "pipette-1", "test_tube-1", 5, null,
        "")));
  }

  // ----- B7: melting point, then the guess -----

  private static final int B7 = 15;
  private final LabStep b7 = Lab3Definition.steps().get(B7);

  private static Lab b7Lab() {
    return Lab3Definition.create(new UnknownSample('A', ApiType.ASPIRIN));
  }

  @Test
  void b7IsNotDoneBeforeMeasuring() {
    Lab lab = b7Lab();
    lab.getRecord().setGuessCorrect(true);
    assertFalse(b7.isComplete(lab));
  }

  @Test
  void b7IsNotDoneWithoutTheRightGuess() {
    Lab lab = b7Lab();
    lab.getRecord().setMeltingRange(new Range(135, 136));
    assertFalse(b7.isComplete(lab));
  }

  @Test
  void b7IsDoneOnceMeasuredAndGuessed() {
    Lab lab = b7Lab();
    lab.getRecord().setMeltingRange(new Range(135, 136));
    lab.getRecord().setGuessCorrect(true);
    assertTrue(b7.isComplete(lab));
    assertEquals(0, b7.waitMinutes(lab));                  // no heating wait
  }

  @Test
  void startingTheAppBelongsToB7() {
    assertTrue(b7.expects(new Action(ActionKind.USE, "melting_point_app-1", null, 0,
        Operation.START, "")));
    assertTrue(b7.expects(Action.spawn("melting_point_app-1")));
    assertTrue(b7.expects(Action.move("melting_point_app-1", null)));
    assertFalse(b7.expects(new Action(ActionKind.USE, "tap-1", null, 0, Operation.VACUUM_ON,
        "")));
  }

  // ----- B8 (optional): IR scan, then every peak labelled -----

  private static final int B8 = 16;
  private final LabStep b8 = Lab3Definition.steps().get(B8);

  /** A lab whose sample was scanned: two of aspirin's peaks, none labelled yet. */
  private static Lab scannedLab() {
    Lab lab = Lab3Definition.create(new UnknownSample('A', ApiType.ASPIRIN));
    lab.getRecord().setPeaks(List.of(new Peak(1750, "C=O (ester)"),
        new Peak(1605, "C=C (aromatic)")));
    return lab;
  }

  @Test
  void b8IsNotDoneBeforeTheScan() {
    assertFalse(b8.isComplete(b7Lab()));
  }

  @Test
  void b8IsNotDoneWithAPeakLeftToLabel() {
    Lab lab = scannedLab();
    lab.getRecord().setPeakLabel(1750, "C=O (ester)");
    assertFalse(b8.isComplete(lab));
  }

  @Test
  void b8IsDoneOnceEveryPeakIsLabelled() {
    Lab lab = scannedLab();
    lab.getRecord().setPeakLabel(1750, "C=O (ester)");
    lab.getRecord().setPeakLabel(1605, "C=C (aromatic)");
    assertTrue(b8.isComplete(lab));
    assertTrue(b8.isOptional());                           // Skip IR
  }

  @Test
  void scanningAndLabellingBelongToB8() {
    assertTrue(b8.expects(new Action(ActionKind.USE, "ir_spectrometer-1", "watch_glass-1", 0,
        Operation.SCAN, "")));
    assertTrue(b8.expects(new Action(ActionKind.USE, "ir_spectrometer-1", "1750", 0,
        Operation.LABEL_PEAK, "C=O (ester)")));
    assertTrue(b8.expects(Action.spawn("ir_spectrometer-1")));
    assertFalse(b8.expects(new Action(ActionKind.ADD, "pipette-1", "watch_glass-1", 1, null,
        "")));
    assertFalse(b8.expects(new Action(ActionKind.USE, "tap-1", null, 0, Operation.VACUUM_ON,
        "")));                                              // other uses are out of order
  }

  // ----- B4: 2-3 drops of cold ether onto the solid -----

  private static final int B4 = 12;

  /** B4's bench: the flask with B3's filtrate, and both cylinders cold from B2. */
  private static Lab atB4(Vessel flask) {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B4)), new Bench(),
        new UnknownSample('A', ApiType.ASPIRIN));
    lab.getBench().addItem(flask, new Vec2(0, 0));
    flask.getMixture().add(Substances.WATER, 5);                  // B3's filtrate and rinses
    for (String id : List.of("cylinder-1", "cylinder-2")) {
      Vessel cylinder = new Vessel(id, ItemType.GRADUATED_CYLINDER, new Vec2(0, 0), 10, 25);
      cylinder.makeCold();                                        // B2: in the ice bath
      lab.getBench().addItem(cylinder, new Vec2(0, 0));
    }
    return lab;
  }

  private static Vessel flask() {
    return new FiltrationFlask("flask-1", new Vec2(0, 0), 250, 150);
  }

  /** Drops of ether through the funnel (what TransferContents does with the pipette). */
  private static void etherDrops(Vessel flask, int drops) {
    flask.getMixture().add(Substances.ETHER, drops * StockBottle.DROP_ML);
  }

  @Test
  void b4IsNotDoneWithoutEther() {
    assertEquals(StepStatus.INCOMPLETE, atB4(flask()).status());
  }

  @Test
  void b4IsDoneWithTwoOrThreeDrops() {
    Vessel flask = flask();
    Lab lab = atB4(flask);
    etherDrops(flask, 2);
    assertEquals(StepStatus.COMPLETE, lab.status());
    etherDrops(flask, 1);                                         // 3 drops
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void b4IsNotDoneWithOneDropOrFour() {
    Vessel flask = flask();
    Lab lab = atB4(flask);
    etherDrops(flask, 1);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
    etherDrops(flask, 3);                                         // 4 drops: too many
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b4NeedsTheEtherCold() {
    Vessel flask = flask();
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B4)), new Bench(),
        new UnknownSample('A', ApiType.ASPIRIN));
    lab.getBench().addItem(flask, new Vec2(0, 0));                // no cold cylinders
    etherDrops(flask, 3);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  /**
   * B4 with every mistake rule: the cold ether cylinder, a new pipette, and the funnel seated
   * on the flask that holds B3's filtrate.
   */
  private static Lab atB4WithRules(Vessel flask) {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B4)), Lab3Definition.rules(),
        new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    lab.getBench().addItem(flask, new Vec2(0, 0));
    flask.getMixture().add(Substances.WATER, 5);
    Vessel ether = new Vessel("cylinder-2", ItemType.GRADUATED_CYLINDER, new Vec2(0, 0), 10, 25);
    ether.getMixture().add(Substances.ETHER, 5);
    ether.makeCold();
    lab.getBench().addItem(ether, new Vec2(0, 0));
    Vessel water = new Vessel("cylinder-1", ItemType.GRADUATED_CYLINDER, new Vec2(0, 0), 10, 25);
    water.makeCold();                                             // both went in the bath in B2
    lab.getBench().addItem(water, new Vec2(0, 0));
    BuchnerFunnel funnel = new BuchnerFunnel("funnel-1", new Vec2(0, 0), 50, 30);
    funnel.addPaper();                                            // B2 put the paper in
    lab.getBench().addItem(funnel, new Vec2(0, 0));
    ((FiltrationFlask) flask).placeFunnel("funnel-1");
    lab.getBench().addItem(new PasteurPipette("pipette-1", new Vec2(0, 0)), new Vec2(0, 0));
    return lab;
  }

  /** Draws ether from the cold cylinder into the pipette (what TransferContents does). */
  private static void drawEther(Lab lab, double ml) {
    Vessel pipette = (Vessel) lab.getBench().getItem("pipette-1");
    pipette.getMixture().pour(
        ((Vessel) lab.getBench().getItem("cylinder-2")).getMixture().drawFromBottom(ml));
    lab.record(new Action(ActionKind.MOVE_LIQUID, "cylinder-2", "pipette-1", ml, null, ""));
  }

  /** One drop from the pipette onto the funnel: it runs through into the flask. */
  private static void dropOnFunnel(Lab lab, Vessel flask) {
    Vessel pipette = (Vessel) lab.getBench().getItem("pipette-1");
    flask.getMixture().pour(pipette.getMixture().drawFromBottom(StockBottle.DROP_ML));
    lab.record(new Action(ActionKind.MOVE_LIQUID, "pipette-1", "funnel-1", StockBottle.DROP_ML,
        null, ""));
  }

  @Test
  void b4DrawingMoreEtherThanTheRinseNeedsIsFine() {
    Lab lab = atB4WithRules(flask());
    drawEther(lab, 0.5);                                          // only 2-3 drops go on
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b4ThreeDropsOnTheFunnelFinishTheRinse() {
    Vessel flask = flask();
    Lab lab = atB4WithRules(flask);
    drawEther(lab, 0.5);
    for (int i = 0; i < 3; i++) {
      dropOnFunnel(lab, flask);
    }
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void b4AFourthDropIsFlagged() {
    Vessel flask = flask();
    Lab lab = atB4WithRules(flask);
    drawEther(lab, 0.5);
    for (int i = 0; i < 4; i++) {
      dropOnFunnel(lab, flask);
    }
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("Too much ether dissolves your product: the most is 3 drops. "
        + "Undo and add fewer.", lab.message());
  }

  /** B4 at its real index (12) with every rule, after 12 steps that are already done. */
  private static Lab onB4WithRules() {
    List<LabStep> steps = new ArrayList<>();
    for (int i = 0; i < B4; i++) {
      steps.add(new CheckStep(i, "done " + i, "", "", List.of(), false, l -> true,
          a -> true));
    }
    steps.add(Lab3Definition.steps().get(B4));
    Lab lab = new Lab(steps, Lab3Definition.rules(), new Bench(),
        new UnknownSample('A', ApiType.ASPIRIN));
    while (lab.getCurrentIndex() < B4) {
      lab.advance();
    }
    Vessel ether = new Vessel("cylinder-2", ItemType.GRADUATED_CYLINDER, new Vec2(0, 0), 10, 25);
    ether.getMixture().add(Substances.ETHER, 5);
    lab.getBench().addItem(ether, new Vec2(0, 0));
    return lab;
  }

  @Test
  void b4IsStepTwelveForTheNewPipetteRule() {
    assertTrue(Lab3Definition.steps().get(B4).getTitle().startsWith("B4"));
  }

  @Test
  void b4ALeftOverPipetteIsFlagged() {
    Lab lab = onB4WithRules();
    PasteurPipette old = new PasteurPipette("pipette-1", new Vec2(0, 0));
    old.markUsed(7);                                              // moved the water in A8
    lab.getBench().addItem(old, new Vec2(0, 0));
    lab.record(new Action(ActionKind.MOVE_LIQUID, "cylinder-2", "pipette-1", 0.5, null, ""));
    assertEquals(StepStatus.MISTAKE, lab.status());
    assertEquals("Use a new, dry pipette.", lab.message());
  }

  @Test
  void b4ANewPipetteIsFine() {
    Lab lab = onB4WithRules();
    PasteurPipette fresh = new PasteurPipette("pipette-2", new Vec2(0, 0));
    fresh.markUsed(B4);                                           // what drawing the ether does
    lab.getBench().addItem(fresh, new Vec2(0, 0));
    lab.record(new Action(ActionKind.MOVE_LIQUID, "cylinder-2", "pipette-2", 0.5, null, ""));
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void drawingAndDroppingEtherBelongToB4() {
    LabStep b4 = Lab3Definition.steps().get(B4);
    assertTrue(b4.expects(new Action(ActionKind.ADD, "ether_bottle-1", "pipette-1", 1, null,
        "")));
    assertTrue(b4.expects(new Action(ActionKind.MOVE_LIQUID, "pipette-1", "funnel-1", 0.15,
        null, "")));
    assertFalse(b4.expects(new Action(ActionKind.MIX, "pipette-1", "test_tube-1", 5, null,
        "")));
  }

  // ----- B5: dry under vacuum and weigh the empty watch glass -----

  private static final int B5 = 13;

  /**
   * B5's bench: the solid on the funnel (on the clamped flask), the vacuum tap, the scale and
   * an empty watch glass.
   */
  private static Lab atB5() {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B5)), new Bench(),
        new UnknownSample('A', ApiType.ASPIRIN));
    for (String templateId : List.of("clamp_stand", "flask", "funnel", "vacuum_tap", "scale",
        "watch_glass")) {
      take(lab, templateId);
    }
    ClampStand stand = (ClampStand) lab.getBench().getItem("clamp_stand-1");
    FiltrationFlask flask = (FiltrationFlask) lab.getBench().getItem("flask-1");
    stand.clamp(flask);
    flask.placeFunnel("funnel-1");
    BuchnerFunnel funnel = (BuchnerFunnel) lab.getBench().getItem("funnel-1");
    funnel.addPaper();
    funnel.getMixture().add(Substances.ASPIRIN, 0.150);           // B3's solid
    return lab;
  }

  /** Vacuum on, then the wait button (the Wait use case). */
  private static void dryIt(Lab lab) {
    ((VacuumTap) lab.getBench().getItem("vacuum_tap-1")).setOn(true);
    lab.advanceTime(lab.currentStep().waitMinutes(lab));
  }

  /** The empty watch glass onto the scale (what MoveItem's drop does: place, then record). */
  private static void weighTheWatchGlass(Lab lab) {
    ((Scale) lab.getBench().getItem("scale-1")).place("watch_glass-1");
    lab.record(Action.move("watch_glass-1", "scale-1"));
  }

  @Test
  void b5IsDoneOnceDriedAndTheWatchGlassIsWeighed() {
    Lab lab = atB5();
    dryIt(lab);
    weighTheWatchGlass(lab);
    assertEquals(StepStatus.COMPLETE, lab.status());
    assertEquals(20.0, lab.getRecord().getWatchGlassMassG(), 1e-9);
  }

  @Test
  void b5PartsCanBeDoneInAnyOrder() {
    Lab lab = atB5();
    weighTheWatchGlass(lab);
    dryIt(lab);
    assertEquals(StepStatus.COMPLETE, lab.status());
  }

  @Test
  void b5IsDoneIfTheGlassLeavesTheScaleBeforeTheDryingEnds() {
    Lab lab = atB5();
    weighTheWatchGlass(lab);
    ((Scale) lab.getBench().getItem("scale-1")).remove();       // the glass comes off again
    lab.record(Action.move("watch_glass-1", null));
    dryIt(lab);
    assertEquals(StepStatus.COMPLETE, lab.status());
    assertEquals(20.0, lab.getRecord().getWatchGlassMassG(), 1e-9);
  }

  @Test
  void b5IsNotDoneWithoutDrying() {
    Lab lab = atB5();
    weighTheWatchGlass(lab);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b5IsNotDoneWithoutWeighingTheWatchGlass() {
    Lab lab = atB5();
    dryIt(lab);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b5WorksOnTheScaleThatWasTaredInA4() {
    Lab lab = atB5();
    Scale scale = (Scale) lab.getBench().getItem("scale-1");
    Vessel beaker = (Vessel) take(lab, "beaker");
    Vessel conical = (Vessel) take(lab, "conical_tube");
    beaker.hold(conical.getId());
    scale.place(beaker.getId());
    scale.tare(lab.getBench());                                  // A4: 36 g tared away
    scale.remove();                                              // the beaker comes off

    dryIt(lab);
    weighTheWatchGlass(lab);
    assertEquals(StepStatus.COMPLETE, lab.status());
    assertEquals(20.0, lab.getRecord().getWatchGlassMassG(), 1e-9);
  }

  @Test
  void theWaitOnlyShowsOnceTheVacuumIsOn() {
    Lab lab = atB5();
    assertEquals(0, lab.currentStep().waitMinutes(lab));
    ((VacuumTap) lab.getBench().getItem("vacuum_tap-1")).setOn(true);
    assertEquals(10, lab.currentStep().waitMinutes(lab));
  }

  // ----- B6: the solid onto the watch glass, then weighed -----

  private static final int B6 = 14;

  /** B5's bench with B5 done: the solid dried on the funnel and the empty glass weighed. */
  private static Lab atB6() {
    Lab lab = atB5();
    Lab b6 = new Lab(List.of(Lab3Definition.steps().get(B6)), lab.getBench(), lab.getUnknown());
    b6.getRecord().setWatchGlassMassG(20.0);
    return b6;
  }

  /** The spatula: all the solid off the funnel onto the glass (what TransferContents does). */
  private static void scrape(Lab lab) {
    Vessel glass = (Vessel) lab.getBench().getItem("watch_glass-1");
    glass.getMixture().pour(((Vessel) lab.getBench().getItem("funnel-1")).getMixture());
    lab.record(new Action(ActionKind.MOVE_LIQUID, "funnel-1", "watch_glass-1", 0.150, null, ""));
  }

  @Test
  void b6IsNotDoneWhenOnlyTheEmptyGlassIsWeighedAgain() {
    Lab lab = atB6();
    weighTheWatchGlass(lab);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b6IsNotDoneBeforeTheGlassIsWeighed() {
    Lab lab = atB6();
    scrape(lab);
    assertEquals(StepStatus.INCOMPLETE, lab.status());
  }

  @Test
  void b6IsDoneOnceTheSolidIsOnTheGlassAndWeighed() {
    Lab lab = atB6();
    scrape(lab);
    weighTheWatchGlass(lab);
    assertEquals(StepStatus.COMPLETE, lab.status());
    assertEquals(20.150, lab.getRecord().getFinalMassG(), 1e-9);
  }

  @Test
  void b6ScrapingOntoTheGlassOnTheScaleCounts() {
    Lab lab = atB6();
    weighTheWatchGlass(lab);                                     // the glass is already on it
    scrape(lab);
    assertEquals(StepStatus.COMPLETE, lab.status());
    assertEquals(20.150, lab.getRecord().getFinalMassG(), 1e-9);
  }

  @Test
  void b5KeepsTheEmptyGlassMassIfTheSolidIsScrapedOnBeforeNext() {
    Lab lab = atB5();
    dryIt(lab);
    weighTheWatchGlass(lab);                                     // B5 done, Next not pressed
    scrape(lab);                                                 // onto the glass on the scale
    assertEquals(20.0, lab.getRecord().getWatchGlassMassG(), 1e-9);
  }

  @Test
  void b6KeepsTheFinalMassOnceDone() {
    Lab lab = atB6();
    scrape(lab);
    weighTheWatchGlass(lab);
    Scale scale = (Scale) lab.getBench().getItem("scale-1");
    scale.remove();
    LabItem beaker = take(lab, "beaker");                        // 30 g, out of B6's range
    scale.place(beaker.getId());
    lab.record(Action.move(beaker.getId(), "scale-1"));
    assertEquals(20.150, lab.getRecord().getFinalMassG(), 1e-9);
  }

  @Test
  void scrapingTheSolidBelongsToB6() {
    LabStep b6 = Lab3Definition.steps().get(B6);
    assertTrue(b6.expects(new Action(ActionKind.MOVE_LIQUID, "funnel-1", "watch_glass-1",
        0.150, null, "")));
  }

  // ----- Topping up a cylinder (PR #64 review) -----

  private static final int B3 = 11;

  /** B3 with the real mistake rules, the water cylinder nearly empty after A5 and A9. */
  private static Lab atB3LowOnWater(Vessel water) {
    Lab lab = new Lab(List.of(Lab3Definition.steps().get(B3)), Lab3Definition.rules(),
        new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    water.setLabel("water");
    water.getMixture().add(Substances.WATER, 0.5);   // A3 5 mL - A5 2.5 mL - A9 2 mL
    water.makeCold();
    lab.getBench().addItem(water, new Vec2(0, 0));
    lab.getBench().addItem(new StockBottle("water_bottle-1", ItemType.SOLVENT_BOTTLE,
        new Vec2(0, 0), Substances.WATER), new Vec2(0, 0));
    lab.getBench().addItem(new StockBottle("ether_bottle-1", ItemType.SOLVENT_BOTTLE,
        new Vec2(0, 0), Substances.ETHER), new Vec2(0, 0));
    return lab;
  }

  @Test
  void b3LetsTheStudentTopUpTheWaterCylinderFromTheBottle() {
    Vessel water = new Vessel("cylinder-1", ItemType.GRADUATED_CYLINDER, new Vec2(0, 0), 10, 25);
    Lab lab = atB3LowOnWater(water);

    water.getMixture().add(Substances.WATER, 2);     // what TransferContents does
    lab.record(new Action(ActionKind.ADD, "water_bottle-1", "cylinder-1", 2, null, ""));

    assertEquals(StepStatus.INCOMPLETE, lab.status(), lab.message());
  }

  @Test
  void b3StillFlagsEtherPouredIntoTheWaterCylinder() {
    Vessel water = new Vessel("cylinder-1", ItemType.GRADUATED_CYLINDER, new Vec2(0, 0), 10, 25);
    Lab lab = atB3LowOnWater(water);

    water.getMixture().add(Substances.ETHER, 2);
    lab.record(new Action(ActionKind.ADD, "ether_bottle-1", "cylinder-1", 2, null, ""));

    assertEquals("Et2O goes in the cylinder labeled ether.", lab.message());
  }
}
