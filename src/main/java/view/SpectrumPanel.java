package view;

import adapter.viewmodel.PeakState;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * The B8 IR spectrum: a transmittance curve with a dip at each peak, and under it a drop-down
 * for each peak to say which bond it shows. The curve draws itself left to right for a moment
 * after a scan, and the drop-downs wait until it has finished.
 */
class SpectrumPanel extends JPanel {

  private static final double MAX_WAVENUMBER = 4000;
  private static final double MIN_WAVENUMBER = 500;
  private static final double DIP_DEPTH = 60;
  private static final double DIP_WIDTH = 22;
  private static final String PLACEHOLDER = "Choose a bond...";
  private static final int SWEEP_MS = 30;
  private static final double SWEEP_STEP = 0.04;

  private final BiConsumer<Double, String> onLabel;
  private final Curve curve = new Curve();
  private final JPanel rows = new JPanel();
  private final List<JComboBox<String>> boxes = new ArrayList<>();
  private final Timer sweep;
  private List<PeakState> peaks = List.of();
  private double progress;

  /**
   * Builds the panel.
   *
   * @param onLabel runs with a peak's wavenumber and the label the student picked for it
   */
  SpectrumPanel(BiConsumer<Double, String> onLabel) {
    super(new BorderLayout(0, 8));
    this.onLabel = onLabel;
    setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
    setBackground(Color.WHITE);
    JLabel title = new JLabel("IR spectrum of your solid");
    title.setFont(Theme.bold(Theme.HEADER_SIZE));
    rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
    rows.setOpaque(false);
    add(title, BorderLayout.NORTH);
    add(curve, BorderLayout.CENTER);
    add(rows, BorderLayout.SOUTH);
    sweep = new Timer(SWEEP_MS, event -> advance());
  }

  /**
   * Shows the scan. Peaks appearing after none (a new scan) start the drawing animation.
   *
   * @param shown each peak with the label the student gave it so far
   * @param choices the labels the drop-downs offer
   */
  void showPeaks(List<PeakState> shown, List<String> choices) {
    boolean fresh = peaks.isEmpty() && !shown.isEmpty();
    peaks = List.copyOf(shown);
    if (peaks.isEmpty()) {
      sweep.stop();
      progress = 0;
    } else if (fresh) {
      progress = 0;
      sweep.start();
    }
    buildRows(choices);
    curve.repaint();
  }

  /** Whether the curve is still drawing itself. */
  boolean isScanning() {
    return sweep.isRunning();
  }

  /** Finishes the drawing at once. */
  void finishScan() {
    progress = 1;
    sweep.stop();
    for (JComboBox<String> box : boxes) {
      box.setEnabled(box.getSelectedIndex() == 0);
    }
    curve.repaint();
  }

  /** The drop-down of each peak, in the order they are listed. */
  List<JComboBox<String>> getBoxes() {
    return boxes;
  }

  private void advance() {
    progress += SWEEP_STEP;
    if (progress >= 1) {
      finishScan();
    } else {
      curve.repaint();
    }
  }

  private void buildRows(List<String> choices) {
    rows.removeAll();
    boxes.clear();
    for (PeakState peak : peaks) {
      JComboBox<String> box = new JComboBox<>();
      box.addItem(PLACEHOLDER);
      for (String choice : choices) {
        box.addItem(choice);
      }
      boolean labelled = !peak.getChosenLabel().isEmpty();
      if (labelled) {
        box.setSelectedItem(peak.getChosenLabel());
      }
      // a labelled peak is already right (a wrong label is never kept), so it is locked
      box.setEnabled(!labelled && !sweep.isRunning());
      double wavenumber = peak.getWavenumber();
      box.addActionListener(event -> {
        if (box.getSelectedIndex() > 0) {
          onLabel.accept(wavenumber, (String) box.getSelectedItem());
        }
      });
      JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
      row.setOpaque(false);
      row.add(new JLabel(String.format("%.0f cm⁻¹", wavenumber)));
      row.add(box);
      rows.add(row);
      boxes.add(box);
    }
    rows.revalidate();
    rows.repaint();
  }

  // %T at a wavenumber: a flat baseline with a dip at each peak.
  private double transmittance(double wavenumber) {
    double dips = 0;
    for (PeakState peak : peaks) {
      double away = (wavenumber - peak.getWavenumber()) / DIP_WIDTH;
      dips += DIP_DEPTH * Math.exp(-away * away / 2);
    }
    return Math.max(100 - dips, 2);
  }

  /** The chart: axes, the curve drawn so far and each peak's wavenumber under its dip. */
  private final class Curve extends JComponent {
    private static final int LEFT = 54;
    private static final int RIGHT = 20;
    private static final int TOP = 16;
    private static final int BOTTOM = 44;

    Curve() {
      setPreferredSize(new Dimension(520, 300));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics.create();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      int width = getWidth() - LEFT - RIGHT;
      int height = getHeight() - TOP - BOTTOM;
      g.setFont(Theme.SANS_REGULAR.deriveFont(Theme.BODY_SIZE_SMALL));
      g.setColor(Color.DARK_GRAY);
      g.drawRect(LEFT, TOP, width, height);
      for (double tick = MAX_WAVENUMBER; tick >= MIN_WAVENUMBER; tick -= 500) {
        int x = columnOf(tick, width);
        g.drawLine(x, TOP + height, x, TOP + height + 4);
        g.drawString(String.format("%.0f", tick), x - 12, TOP + height + 18);
      }
      g.drawString("Wavenumber (cm⁻¹)", LEFT + width / 2 - 56, getHeight() - 6);
      g.drawString("%T", 20, TOP + height / 2);
      drawCurve(g, width, height);
      g.dispose();
    }

    private void drawCurve(Graphics2D g, int width, int height) {
      if (peaks.isEmpty()) {
        return;
      }
      int reach = (int) (width * progress);
      Path2D line = new Path2D.Double();
      for (int dx = 0; dx <= reach; dx++) {
        double wavenumber = MAX_WAVENUMBER
            - (MAX_WAVENUMBER - MIN_WAVENUMBER) * dx / width;
        double y = TOP + height * (1 - transmittance(wavenumber) / 100);
        if (dx == 0) {
          line.moveTo(LEFT, y);
        } else {
          line.lineTo(LEFT + dx, y);
        }
      }
      g.setColor(Theme.GREEN);
      g.setStroke(new BasicStroke(2f));
      g.draw(line);
      g.setStroke(new BasicStroke(1f));
      g.setColor(Color.DARK_GRAY);
      for (PeakState peak : peaks) {
        int x = columnOf(peak.getWavenumber(), width);
        if (x - LEFT <= reach) {
          int bottom = (int) (TOP + height * (1 - transmittance(peak.getWavenumber()) / 100));
          g.rotate(-Math.PI / 2, x, bottom + 4);
          g.drawString(String.format("%.0f", peak.getWavenumber()), x - 28, bottom + 9);
          g.rotate(Math.PI / 2, x, bottom + 4);
        }
      }
    }

    private int columnOf(double wavenumber, int width) {
      return LEFT + (int) (width * (MAX_WAVENUMBER - wavenumber)
          / (MAX_WAVENUMBER - MIN_WAVENUMBER));
    }
  }
}
