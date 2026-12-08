package view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JPanel;

/**
 * The bottom of the Lab Manual: Exit Module on the left and Continue on the right, with a small
 * link to go back a step. Continue is locked until the step is complete.
 */
class NavBar extends JPanel {

  private static final Color LINK_BLUE = new Color(0x1A47D6);
  private static final Color LOCKED_TEXT = new Color(0x9AA5A4);
  private static final Color LOCKED_FILL = new Color(0xE7ECEC);

  private final JButton prev = Theme.linkButton("← Previous step", Color.DARK_GRAY);
  private final JButton exit = Theme.linkButton("Exit Module", LINK_BLUE);
  private final JButton undo = Theme.linkButton("Undo", Color.DARK_GRAY);
  private final JButton skip = Theme.linkButton("Skip IR", Color.DARK_GRAY);
  private final JButton next = Theme.filledButton("Continue", Theme.GREEN, Theme.ON_GREEN);

  /**
   * Builds the bar.
   *
   * @param onPrev runs when Previous step is clicked
   * @param onNext runs when Continue is clicked
   * @param onExit runs when Exit Module is clicked
   */
  NavBar(Runnable onPrev, Runnable onNext, Runnable onExit) {
    super(new BorderLayout(0, 4));
    setOpaque(false);
    setBorder(BorderFactory.createEmptyBorder(6, 12, 12, 12));
    prev.addActionListener(event -> onPrev.run());
    next.addActionListener(event -> onNext.run());
    exit.addActionListener(event -> onExit.run());

    JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    top.setOpaque(false);
    top.add(prev);
    // Exit Module and Undo share a row; Continue gets the row under them so they never overlap.
    JPanel bottom = new JPanel(new BorderLayout(0, 8));
    bottom.setOpaque(false);
    JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    left.setOpaque(false);
    left.add(exit);
    left.add(Box.createHorizontalStrut(16));
    left.add(undo);
    left.add(Box.createHorizontalStrut(16));
    left.add(skip);
    JPanel nextRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    nextRow.setOpaque(false);
    nextRow.add(next);
    bottom.add(left, BorderLayout.NORTH);
    bottom.add(nextRow, BorderLayout.CENTER);
    add(top, BorderLayout.NORTH);
    add(bottom, BorderLayout.CENTER);
    showLocks(true, true, 0, 1);
  }

  /**
   * Enables or locks the buttons and says where Continue leads.
   *
   * @param prevLocked true if there is no step to go back to
   * @param nextLocked true if the step isn't complete yet
   * @param stepIndex the current step, from 0
   * @param stepCount how many steps there are
   */
  void showLocks(boolean prevLocked, boolean nextLocked, int stepIndex, int stepCount) {
    prev.setEnabled(!prevLocked);
    prev.setVisible(!prevLocked);
    skip.setVisible(stepIndex + 1 == stepCount);   // B8, the optional last step
    next.setEnabled(!nextLocked);
    next.setText(stepIndex + 1 < stepCount ? "Continue to Step " + (stepIndex + 2)
        : "Next Part →");
    next.setBackground(nextLocked ? LOCKED_FILL : Theme.GREEN);
    next.setForeground(nextLocked ? LOCKED_TEXT : Theme.ON_GREEN);
  }

  JButton getPrevButton() {
    return prev;
  }

  JButton getUndoButton() {
    return undo;
  }

  JButton getSkipButton() {
    return skip;
  }

  JButton getExitButton() {
    return exit;
  }

  JButton getNextButton() {
    return next;
  }
}
