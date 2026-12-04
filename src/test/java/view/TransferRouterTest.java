package view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import adapter.viewmodel.ItemState;
import data.Lab3Definition;
import entity.LabStep;
import java.util.List;
import org.junit.jupiter.api.Test;

class TransferRouterTest {

  private static ItemState item(String type) {
    return new ItemState("x-1", type, "x", 0, 0);
  }

  private static ItemState filled(String type, List<String> phases, List<Double> volumes,
      boolean solid) {
    return new ItemState("x-1", type, "x", 0, 0, phases, volumes, solid, false, false, false,
        "", 7.0);
  }

  @Test
  void bottlesAndVialsRouteByWhatTheyHold() {
    assertEquals(TransferRouter.Kind.SOLVENT,
        TransferRouter.kindFor(item("SOLVENT_BOTTLE"), item("GRADUATED_CYLINDER")));
    assertEquals(TransferRouter.Kind.DROPS,
        TransferRouter.kindFor(item("DROPPER"), item("CONICAL_TUBE")));
    assertEquals(TransferRouter.Kind.GRAMS,
        TransferRouter.kindFor(item("VIAL"), item("CONICAL_TUBE")));
  }

  @Test
  void pipettesAndTubesRoute() {
    assertEquals(TransferRouter.Kind.PIPETTE,
        TransferRouter.kindFor(item("PIPETTE"), item("CONICAL_TUBE")));
    assertEquals(TransferRouter.Kind.NONE,
        TransferRouter.kindFor(item("PIPETTE"), item("PIPETTE")));
    assertEquals(TransferRouter.Kind.POUR,
        TransferRouter.kindFor(item("TEST_TUBE"), item("BUCHNER_FUNNEL")));
    assertEquals(TransferRouter.Kind.DRAW,
        TransferRouter.kindFor(item("CONICAL_TUBE"), item("PIPETTE")));
    assertEquals(TransferRouter.Kind.NONE,
        TransferRouter.kindFor(item("SCALE"), item("CONICAL_TUBE")));
    assertEquals(TransferRouter.Kind.NONE,
        TransferRouter.kindFor(item("DROPPER"), item("SCALE")));
  }

  @Test
  void goalsComeFromTheStepText() {
    assertEquals(10, TransferRouter.dropGoal("Add 10 drops of 3 M NaOH to the conical tube."));
    assertEquals(3, TransferRouter.dropGoal("Rinse with 2-3 drops of cold ether."));
    assertEquals(0, TransferRouter.dropGoal("Weigh the sample."));
    assertEquals(30, TransferRouter.pumpGoal("A7 Mix", "Mix about 30 times with the pipette"));
    assertEquals(15, TransferRouter.pumpGoal("A5 Solvents", "Mix with a pipette."));
  }

  @Test
  void coldAndCoveredShowInTheCaption() {
    ItemState cold = new ItemState("x-1", "CONICAL_TUBE", "x", 0, 0, List.of(), List.of(),
        false, false, true, true, "", 7.0);
    assertEquals("cold, covered", TransferRouter.contentsOf(cold));
  }

  @Test
  void contentsAreDescribedInWords() {
    ItemState tube = filled("CONICAL_TUBE", List.of("ORGANIC", "AQUEOUS"), List.of(4.0, 2.0),
        true);
    assertEquals(6.0, TransferRouter.volumeOf(tube), 1e-9);
    assertEquals("ether 4.0 mL, water 2.0 mL, solid", TransferRouter.contentsOf(tube));
    assertEquals("", TransferRouter.contentsOf(item("CONICAL_TUBE")));
    assertEquals(6.0, TransferRouter.defaultSolventMl(item("GRADUATED_CYLINDER")), 1e-9);
  }

  @Test
  void aDrawStartsSmallInAStepThatAddsDrops() {
    // B4: the rinse is 2-3 drops, so pressing OK mustn't draw a full pipette of ether
    assertEquals(0.5, TransferRouter.drawStart(
        "Rinse the solid with 2-3 drops of cold ether from a new pipette.", 2.0), 1e-9);
    assertEquals(0.3, TransferRouter.drawStart("Rinse with 2-3 drops.", 0.3), 1e-9);  // less left
  }

  @Test
  void aDrawStartsFullAnywhereElse() {
    assertEquals(2.0, TransferRouter.drawStart(
        "Add 4 mL ether and 2 mL water to the conical tube and mix with a pipette.", 2.0), 1e-9);
  }

  @Test
  void theStirGoalComesFromTheStepsText() {
    assertEquals(5,
        TransferRouter.stirGoal("Add 20 drops of HCl to the test tube and stir 5 times."));
    assertEquals(5, TransferRouter.stirGoal("then stir it 5 times with the stir rod."));
    assertEquals(0, TransferRouter.stirGoal("Mix about 30 times with the same pipette."));
    assertEquals(5, TransferRouter.stirGoal("Stir 5 times."));              // starts a sentence
    assertEquals(0, TransferRouter.stirGoal("Use the stir rod, then mix 30 times."));
  }

  @Test
  void theBenchCountsToTheStirsB1Checks() {
    // B1's text and its check share B1_STIRS, so the bench's "stirred 5 / 5" turns green just
    // as the step completes
    LabStep b1 = Lab3Definition.steps().stream()
        .filter(step -> step.getTitle().startsWith("B1")).findFirst().orElseThrow();
    assertEquals(Lab3Definition.B1_STIRS, TransferRouter.stirGoal(b1.getInstruction()));
    assertEquals(Lab3Definition.B1_STIRS, TransferRouter.stirGoal(b1.getHint()));
  }
}
