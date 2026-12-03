package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import view.TransferPrompts.Mode;

class SwingTransferPromptsTest {

  @Test
  void counterShowsTheGoalWhenThereIsOne() {
    assertEquals("7 / 10", SwingTransferPrompts.counterText(7, 10));
    assertEquals("7", SwingTransferPrompts.counterText(7, 0));
  }

  @Test
  void drawingMoreThanAPipetteHoldsSaysSo() {
    assertEquals("A pipette only holds 2.0 mL.",
        SwingTransferPrompts.pipetteTooMuch(Mode.DRAW, 3, 0, 6));
    assertEquals("A pipette only holds 2.0 mL. It already has 1.5 mL in it.",
        SwingTransferPrompts.pipetteTooMuch(Mode.DRAW, 1, 1.5, 6));
  }

  @Test
  void drawingMoreThanTheContainerHasSaysSo() {
    assertEquals("There's only 0.5 mL to draw up.",
        SwingTransferPrompts.pipetteTooMuch(Mode.DRAW, 1.5, 0, 0.5));
  }

  @Test
  void emptyingMoreThanThePipetteHoldsSaysSo() {
    assertEquals("The pipette only has 1.0 mL in it.",
        SwingTransferPrompts.pipetteTooMuch(Mode.DISPENSE, 2, 1, 6));
  }

  @Test
  void anAmountThatFitsIsFine() {
    assertNull(SwingTransferPrompts.pipetteTooMuch(Mode.DRAW, 2, 0, 6));      // exactly full
    assertNull(SwingTransferPrompts.pipetteTooMuch(Mode.PUMP, 150, 0, 6));    // pumps
    assertNull(SwingTransferPrompts.overTheMost(2, 2, "mL"));
  }

  @Test
  void anyOtherAmountOverTheMostSaysWhatTheMostIs() {
    assertEquals("That's too much: the most here is 2.0 mL.",
        SwingTransferPrompts.overTheMost(3, 2, "mL"));
    assertEquals("That's too much: the most here is 0.300 g.",
        SwingTransferPrompts.overTheMost(0.5, 0.3, "g"));
  }

  @Test
  void theSpinnersRoundingIsNotTooMuch() {
    // 0.237 mL left shows as "0.24": pressing OK on that is fine
    assertNull(SwingTransferPrompts.pipetteTooMuch(Mode.DRAW, 0.24, 0, 0.237));
    assertNull(SwingTransferPrompts.overTheMost(0.24, 0.237, "mL"));
    assertNull(SwingTransferPrompts.overTheMost(0.2004, 0.2, "g"));
  }

  @Test
  void amountsAreShownTheWayTheSpinnerShowsThem() {
    assertEquals("There's only 0.24 mL to draw up.",
        SwingTransferPrompts.pipetteTooMuch(Mode.DRAW, 0.5, 0, 0.237));
    assertEquals("2.0", SwingTransferPrompts.shown(2, "mL"));
    assertEquals("0.150", SwingTransferPrompts.shown(0.15, "g"));
  }
}
