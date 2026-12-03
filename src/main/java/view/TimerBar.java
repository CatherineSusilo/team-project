package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.util.function.DoubleConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.Timer;

/**
 * The wait bar: when a step is waiting (layers settling, the solid drying), it fills up over a
 * few real seconds standing in for the lab minutes, and tells the lab the time has passed when it
 * is full. Skip does the same at once.
 */
final class TimerBar extends JPanel {

  /** How many real seconds one lab minute takes on screen. */
  static final double SECONDS_PER_MINUTE = 6;
  private static final int TICK_MS = 100;

  private final DoubleConsumer onDone;
  private final JProgressBar bar = new JProgressBar(0, 1000);
  private final JLabel caption = new JLabel();
  private final JButton skip = new JButton("Skip");
  private final Timer ticker = new Timer(TICK_MS, event -> advance(TICK_MS / 1000.0));
  private double minutes;
  private double elapsedSeconds;
  private boolean running;

  /**
   * Creates the bar, hidden until a step waits.
   *
   * @param onDone told how many lab minutes passed, once, when the bar is full or skipped
   */
  TimerBar(DoubleConsumer onDone) {
    super(new BorderLayout(8, 0));
    this.onDone = onDone;
    setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
    setBackground(new Color(0xFFF6DD));
    caption.setOpaque(false);
    bar.setStringPainted(false);
    skip.addActionListener(event -> finish());
    add(caption, BorderLayout.NORTH);
    add(bar, BorderLayout.CENTER);
    add(skip, BorderLayout.EAST);
    setVisible(false);
  }

  /**
   * Starts counting a wait, unless one is already counting.
   *
   * @param waitMinutes how many lab minutes the step waits for
   */
  void start(double waitMinutes) {
    if (running) {
      return;
    }
    running = true;
    minutes = waitMinutes;
    elapsedSeconds = 0;
    setVisible(true);
    refresh();
    ticker.start();
  }

  /** Hides the bar and stops counting without telling the lab anything. */
  void stop() {
    ticker.stop();
    running = false;
    setVisible(false);
  }

  boolean isRunning() {
    return running;
  }

  /**
   * Holds the clock still, e.g. while the drop counter is open: a wait finishing then would
   * save its own Undo point, and the counter's take-one-back would undo the wait, not a drop.
   */
  void pause() {
    ticker.stop();
  }

  /** Lets a paused clock carry on from where it was. */
  void resume() {
    if (running) {
      ticker.start();
    }
  }

  boolean isTicking() {
    return ticker.isRunning();
  }

  /**
   * Moves the clock on.
   *
   * @param seconds real seconds that went by
   */
  void advance(double seconds) {
    if (!running) {
      return;
    }
    elapsedSeconds += seconds;
    if (elapsedSeconds >= minutes * SECONDS_PER_MINUTE) {
      finish();
    } else {
      refresh();
    }
  }

  /** Skip: the wait is over now. */
  void finish() {
    if (!running) {
      return;
    }
    double waited = minutes;
    stop();
    onDone.accept(waited);
  }

  private void refresh() {
    double total = minutes * SECONDS_PER_MINUTE;
    bar.setValue((int) Math.min(1000, Math.round(1000 * elapsedSeconds / total)));
    int left = (int) Math.ceil(Math.max(0, minutes * 60 * (1 - elapsedSeconds / total)));
    caption.setText(String.format("Waiting... %d:%02d of lab time left", left / 60, left % 60));
  }
}
