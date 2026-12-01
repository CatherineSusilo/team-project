package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class NewPipetteRuleTest {

  private static final String MESSAGE = "Use a new, dry pipette.";

  // The rinse is step 2 in this three-step lab.
  private static final int RINSE = 2;

  private final Lab lab;
  private final PasteurPipette pipette = new PasteurPipette("pipette-1", new Vec2(0, 0));

  NewPipetteRuleTest() {
    List<LabStep> steps = new ArrayList<>();
    for (int i = 0; i < 3; i++) {
      steps.add(new CheckStep(i, "step " + i, "", "", List.of(), false, l -> true, a -> true));
    }
    lab = new Lab(steps, new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
    lab.getBench().addItem(pipette, new Vec2(1, 1));
    lab.getBench().addItem(new Vessel("cylinder-2", ItemType.GRADUATED_CYLINDER, new Vec2(0, 0),
        10, 25), new Vec2(1, 1));
    lab.getBench().addItem(new BuchnerFunnel("funnel-1", new Vec2(0, 0), 50, 30),
        new Vec2(1, 1));
  }

  private void goToStep(int index) {
    while (lab.getCurrentIndex() < index) {
      lab.advance();
    }
  }

  private String check(String sourceId, String targetId) {
    return new NewPipetteRule(RINSE).check(lab,
        new Action(ActionKind.MOVE_LIQUID, sourceId, targetId, 0.5, null, ""));
  }

  @Test
  void aNewPipetteIsFine() {
    goToStep(RINSE);
    pipette.markUsed(RINSE);                         // drawing the ether marks it used

    assertNull(check("cylinder-2", "pipette-1"));
  }

  @Test
  void drawingAgainWithTheRinsePipetteIsFine() {
    goToStep(RINSE);
    pipette.markUsed(RINSE);
    pipette.markUsed(RINSE);                         // ran out and drew more

    assertNull(check("cylinder-2", "pipette-1"));
    assertNull(check("pipette-1", "funnel-1"));
  }

  @Test
  void drawingIntoAPipetteFromAnEarlierStepIsFlagged() {
    pipette.markUsed(0);                             // e.g. moved the water layer in A8
    goToStep(RINSE);

    assertEquals(MESSAGE, check("cylinder-2", "pipette-1"));
  }

  @Test
  void droppingFromAPipetteFromAnEarlierStepIsFlagged() {
    pipette.markMixing("conical-1", 0);              // e.g. the A5 mixing pipette
    goToStep(RINSE);

    assertEquals(MESSAGE, check("pipette-1", "funnel-1"));
  }

  @Test
  void anOldPipetteIsOnlyCheckedInTheRinseStep() {
    pipette.markUsed(0);
    goToStep(1);

    assertNull(check("cylinder-2", "pipette-1"));    // reusing it elsewhere is fine
  }

  @Test
  void mixingIsNotChecked() {
    pipette.markUsed(0);
    goToStep(RINSE);
    Action mix = new Action(ActionKind.MIX, "pipette-1", "cylinder-2", 5, null, "");

    assertNull(new NewPipetteRule(RINSE).check(lab, mix));
  }
}
