package entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class FilterPaperRuleTest {

  private static final String NO_PAPER =
      "There's no filter paper, so the solid went through. Undo and add the paper first.";

  private final Lab lab = new Lab(
      List.of(new CheckStep(0, "B3", "Filter", "Hint", List.of(), false, l -> false, a -> true)),
      new Bench(), new UnknownSample('A', ApiType.ASPIRIN));
  private final BuchnerFunnel funnel = new BuchnerFunnel("funnel-1", new Vec2(0, 0), 50, 30);

  FilterPaperRuleTest() {
    lab.getBench().addItem(funnel, new Vec2(1, 1));
    lab.getBench().addItem(new Vessel("test_tube-1", ItemType.TEST_TUBE, new Vec2(0, 0), 15, 8),
        new Vec2(1, 1));
    lab.getBench().addItem(new PasteurPipette("pipette-1", new Vec2(0, 0)), new Vec2(1, 1));
  }

  private String pour(String sourceId, String targetId) {
    return new FilterPaperRule().check(lab,
        new Action(ActionKind.MOVE_LIQUID, sourceId, targetId, 3, null, ""));
  }

  @Test
  void pouringOntoAFunnelWithNoPaperIsFlagged() {
    assertEquals(NO_PAPER, pour("test_tube-1", "funnel-1"));
  }

  @Test
  void pouringOntoAFunnelWithPaperIsFine() {
    funnel.addPaper();

    assertNull(pour("test_tube-1", "funnel-1"));
  }

  @Test
  void droppingFromAPipetteOntoAFunnelWithNoPaperIsFlagged() {
    assertEquals(NO_PAPER, pour("pipette-1", "funnel-1"));   // a B3 rinse or B4 ether
  }

  @Test
  void pouringSomewhereElseIsNotChecked() {
    assertNull(pour("pipette-1", "test_tube-1"));
  }

  @Test
  void addingThePaperIsNotAPour() {
    Action addPaper = new Action(ActionKind.USE, "funnel-1", null, 0, Operation.ADD_PAPER, "");

    assertNull(new FilterPaperRule().check(lab, addPaper));
  }
}
