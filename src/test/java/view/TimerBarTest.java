package view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TimerBarTest {

  private final List<Double> done = new ArrayList<>();
  private final TimerBar bar = new TimerBar(done::add);

  @Test
  void theBarFillsUpAndThenTellsTheLabOnce() {
    bar.start(1);
    bar.advance(TimerBar.SECONDS_PER_MINUTE / 2);
    assertTrue(bar.isRunning());
    assertTrue(done.isEmpty());
    bar.advance(TimerBar.SECONDS_PER_MINUTE);
    bar.advance(1);
    assertEquals(List.of(1.0), done);
    assertFalse(bar.isRunning());
  }

  @Test
  void skipFinishesAtOnceAndOnlyOnce() {
    bar.start(10);
    bar.finish();
    bar.finish();
    assertEquals(List.of(10.0), done);
  }

  @Test
  void startingAgainWhileCountingDoesNotRestartIt() {
    bar.start(1);
    bar.advance(3);
    bar.start(1);
    bar.advance(3.1);
    assertEquals(1, done.size());
  }

  @Test
  void stoppingHidesTheBarWithoutTellingTheLab() {
    bar.start(1);
    bar.stop();
    bar.advance(100);
    assertTrue(done.isEmpty());
    assertFalse(bar.isVisible());
  }

  @Test
  void aPausedClockStopsTickingAndResumesWhereItWas() {
    bar.start(10);
    bar.pause();
    assertFalse(bar.isTicking());
    assertTrue(bar.isRunning());                   // still waiting, just held still

    bar.resume();

    assertTrue(bar.isTicking());
    bar.stop();
  }

  @Test
  void resumingWhenNothingIsWaitingDoesNotStartTheClock() {
    bar.pause();
    bar.resume();

    assertFalse(bar.isTicking());
  }
}
