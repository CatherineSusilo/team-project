package view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SwingTransferPromptsTest {

  @Test
  void counterShowsTheGoalWhenThereIsOne() {
    assertEquals("7 / 10", SwingTransferPrompts.counterText(7, 10));
    assertEquals("7", SwingTransferPrompts.counterText(7, 0));
  }
}
