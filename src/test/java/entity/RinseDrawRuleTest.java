package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class RinseDrawRuleTest {

  private static final String TOO_MUCH =
      "You only need 2-3 drops. Undo and draw up about 0.5 mL of ether.";

  private final Lab lab = new Lab(
      List.of(new CheckStep(0, "B4", "Ether rinse", "Hint", List.of(), false, l -> false,
          a -> true)), new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
  private final PasteurPipette pipette = new PasteurPipette("pipette-1", new Vec2(0, 0));

  RinseDrawRuleTest() {
    lab.getBench().addItem(pipette, new Vec2(0, 0));
    lab.getBench().addItem(new Vessel("cylinder-2", ItemType.GRADUATED_CYLINDER, new Vec2(0, 0),
        10, 25), new Vec2(0, 0));
  }

  /** Draws ether from the cylinder into the pipette (what TransferContents does), then checks. */
  private String draw(double ml, int rinseStep) {
    pipette.getMixture().add(Substances.ETHER, ml);
    return new RinseDrawRule(rinseStep).check(lab,
        new Action(ActionKind.MOVE_LIQUID, "cylinder-2", "pipette-1", ml, null, ""));
  }

  @Test
  void drawingAFullPipetteOfEtherIsFlagged() {
    assertEquals(TOO_MUCH, draw(2.0, 0));
  }

  @Test
  void drawingHalfAMillilitreIsFine() {
    assertNull(draw(0.5, 0));
  }

  @Test
  void drawingExactlyTheMostIsFine() {
    assertNull(draw(RinseDrawRule.MOST_ML, 0));
  }

  @Test
  void otherStepsAreNotChecked() {
    assertNull(draw(2.0, 5));                       // e.g. A5 draws 2 mL at a time
  }

  @Test
  void droppingTheEtherOntoTheFunnelIsNotADraw() {
    lab.getBench().addItem(new BuchnerFunnel("funnel-1", new Vec2(0, 0), 50, 30),
        new Vec2(0, 0));                                   // a real funnel, so it's the target
    pipette.getMixture().add(Substances.ETHER, 2.0);
    Action drop = new Action(ActionKind.MOVE_LIQUID, "pipette-1", "funnel-1", 1, null, "");

    assertNull(new RinseDrawRule(0).check(lab, drop));      // AmountRule judges the drops
  }
}
